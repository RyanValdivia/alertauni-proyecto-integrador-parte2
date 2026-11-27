#!/usr/bin/env python3
"""
Servidor del prototipo de incorporación a un curso (UniPass).

Python estándar, sin dependencias ni cuentas: `python server.py [puerto]`.
Guarda las ventanas de inscripción con su secreto TOTP, valida los códigos
(QR o tecleados) e inscribe a los estudiantes. Docente y estudiante pueden estar
en dispositivos distintos mientras alcancen este servidor (misma red).

La inscripción va en dos pasos, como en el diseño (validar -> confirmar curso -> unirse):
  1. /validate comprueba el código y devuelve el curso + un ticket de vida corta.
  2. /enroll inscribe con ese ticket, aunque el código ya haya rotado mientras el
     estudiante revisaba los datos del curso.

API (JSON):
  GET  /health
  GET  /courses/teacher
  GET  /courses/student?studentId=ID
  POST /sessions                {courseId}                       -> sesión + secreto
  POST /sessions/{id}/close
  GET  /sessions/{id}/count                                      -> {count}
  POST /validate                {studentId, sessionId?, code}    -> {ticket, course}
  POST /enroll                  {studentId, ticket}              -> {course}
Errores: {"error": "<CODIGO>"} con INVALID_CODE, CODE_EXPIRED, TICKET_EXPIRED (400),
SESSION_CLOSED, SESSION_EXPIRED (410), ALREADY_ENROLLED (409, incluye "course"),
TOO_MANY_ATTEMPTS (429, incluye "retryAfter").

Variable de entorno LATENCY_MS: retardo artificial en /validate y /enroll (para capturas).
"""
import base64
import hashlib
import hmac
import json
import os
import secrets
import socket
import struct
import sys
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

# ── Código rotativo (idéntico a EnrollmentCodeGenerator.kt) ─────────────────
STEP_SECONDS = 30
CODE_LENGTH = 6
ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"  # sin 0/1/I/O
SKEW_STEPS = 1
SESSION_MILLIS = 15 * 60 * 1000
TICKET_MILLIS = 2 * 60 * 1000
MAX_BAD_ATTEMPTS = 5
LOCKOUT_SECONDS = 30


def code_for_step(secret: bytes, step: int) -> str:
    digest = hmac.new(secret, struct.pack(">q", step), hashlib.sha1).digest()
    off = digest[-1] & 0x0F
    bin_ = ((digest[off] & 0x7F) << 24) | (digest[off + 1] << 16) | (digest[off + 2] << 8) | digest[off + 3]
    return "".join(ALPHABET[(bin_ >> (5 * i)) & 0x1F] for i in range(CODE_LENGTH - 1, -1, -1))


def step_at(epoch_ms: int) -> int:
    return epoch_ms // 1000 // STEP_SECONDS


def normalize(raw: str) -> str:
    return "".join(c for c in (raw or "").upper() if c in ALPHABET)


class ApiError(Exception):
    def __init__(self, status: int, code: str, **extra):
        super().__init__(code)
        self.status, self.code, self.extra = status, code, extra


COURSES = [
    {"id": "c-idnp", "code": "1703133", "name": "Introducción al desarrollo de nuevas plataformas",
     "type": "Teoría", "group": "E", "teacher": "Mg. Ernesto Suárez",
     "semester": "2026-B", "room": "Pabellón B • Laboratorio 302"},
    {"id": "c-bd", "code": "1702121", "name": "Base de datos",
     "type": "Teoría", "group": "A", "teacher": "Ing. Roberto Ortiz",
     "semester": "2026-B", "room": "Pabellón A • Aula 204"},
    {"id": "c-so", "code": "1703105", "name": "Sistemas operativos",
     "type": "Laboratorio", "group": "B", "teacher": "Dra. Valery Gómez",
     "semester": "2026-B", "room": "Aula Magna B-12"},
]


class EnrollmentService:
    """Lógica de negocio sin HTTP, con reloj inyectable para poder probarla."""

    def __init__(self, now_ms=lambda: int(time.time() * 1000)):
        self.now_ms = now_ms
        self.lock = threading.RLock()
        self.sessions = {}      # id -> dict
        self.enrollments = {}   # studentId -> [courseId]
        self.bad = {}           # studentId -> {"count": n, "until": ms}
        self.tickets = {}       # ticket -> {"studentId", "sessionId", "expiresAt"}

    def course(self, course_id):
        for c in COURSES:
            if c["id"] == course_id:
                return c
        raise ApiError(404, "COURSE_NOT_FOUND")

    def student_courses(self, student_id):
        with self.lock:
            return [self.course(cid) for cid in self.enrollments.get(student_id, [])]

    def open_session(self, course_id):
        course = self.course(course_id)
        with self.lock:
            for s in self.sessions.values():  # una sola ventana abierta por curso
                if s["course"]["id"] == course_id:
                    s["closed"] = True
            t = self.now_ms()
            s = {"id": uuid.uuid4().hex[:8], "course": course, "secret": secrets.token_bytes(20),
                 "openedAt": t, "expiresAt": t + SESSION_MILLIS, "closed": False, "enrolled": 0}
            self.sessions[s["id"]] = s
            return {"sessionId": s["id"], "course": course,
                    "secret": base64.b64encode(s["secret"]).decode(),
                    "openedAt": t, "expiresAt": s["expiresAt"], "serverTime": t}

    def close_session(self, session_id):
        with self.lock:
            s = self.sessions.get(session_id)
            if s is None:
                raise ApiError(404, "SESSION_NOT_FOUND")
            s["closed"] = True

    def count(self, session_id):
        with self.lock:
            s = self.sessions.get(session_id)
            if s is None:
                raise ApiError(404, "SESSION_NOT_FOUND")
            return s["enrolled"]

    def _match_session(self, session_id, code):
        if len(code) != CODE_LENGTH:
            raise ApiError(400, "INVALID_CODE")
        t = self.now_ms()
        if session_id is not None:
            if session_id not in self.sessions:
                raise ApiError(400, "INVALID_CODE")
            candidates = [self.sessions[session_id]]
        else:
            candidates = list(self.sessions.values())
        cur = step_at(t)
        match = next((s for s in candidates
                      if any(code_for_step(s["secret"], st) == code
                             for st in range(cur - SKEW_STEPS, cur + SKEW_STEPS + 1))), None)
        if match is None:
            stale = any(code_for_step(s["secret"], cur - back) == code
                        for s in candidates for back in range(2, 11))
            raise ApiError(400, "CODE_EXPIRED" if stale else "INVALID_CODE")
        if match["closed"]:
            raise ApiError(410, "SESSION_CLOSED")
        if t >= match["expiresAt"]:
            raise ApiError(410, "SESSION_EXPIRED")
        return match

    def validate(self, student_id, session_id, raw_code):
        """Paso 1: comprueba el código sin inscribir. Devuelve {ticket, course}."""
        if not student_id:
            raise ApiError(400, "INVALID_REQUEST")
        code = normalize(raw_code)
        with self.lock:
            t = self.now_ms()
            rec = self.bad.setdefault(student_id, {"count": 0, "until": 0})
            if t < rec["until"]:
                raise ApiError(429, "TOO_MANY_ATTEMPTS", retryAfter=(rec["until"] - t + 999) // 1000)
            try:
                s = self._match_session(session_id, code)
            except ApiError as e:
                if e.code in ("INVALID_CODE", "CODE_EXPIRED"):
                    rec["count"] += 1
                    if rec["count"] >= MAX_BAD_ATTEMPTS:
                        rec.update(count=0, until=t + LOCKOUT_SECONDS * 1000)
                raise
            rec["count"] = 0
            if s["course"]["id"] in self.enrollments.get(student_id, []):
                raise ApiError(409, "ALREADY_ENROLLED", course=s["course"])
            ticket = secrets.token_urlsafe(12)
            self.tickets[ticket] = {"studentId": student_id, "sessionId": s["id"], "expiresAt": t + TICKET_MILLIS}
            return {"ticket": ticket, "course": s["course"]}

    def enroll(self, student_id, ticket):
        """Paso 2: inscribe con el ticket del paso 1."""
        with self.lock:
            t = self.now_ms()
            tk = self.tickets.get(ticket)
            if tk is None or tk["studentId"] != student_id:
                raise ApiError(400, "INVALID_CODE")
            if t >= tk["expiresAt"]:
                del self.tickets[ticket]
                raise ApiError(400, "TICKET_EXPIRED")
            s = self.sessions[tk["sessionId"]]
            if s["closed"]:
                raise ApiError(410, "SESSION_CLOSED")
            if t >= s["expiresAt"]:
                raise ApiError(410, "SESSION_EXPIRED")
            mine = self.enrollments.setdefault(student_id, [])
            del self.tickets[ticket]
            if s["course"]["id"] in mine:
                raise ApiError(409, "ALREADY_ENROLLED", course=s["course"])
            mine.append(s["course"]["id"])
            s["enrolled"] += 1
            return s["course"]


# ── HTTP ────────────────────────────────────────────────────────────────────
service = EnrollmentService()
LATENCY_MS = int(os.environ.get("LATENCY_MS", "0"))


class Handler(BaseHTTPRequestHandler):
    def _send(self, status, body):
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def _body(self):
        n = int(self.headers.get("Content-Length") or 0)
        return json.loads(self.rfile.read(n) or b"{}") if n else {}

    def _route(self, method):
        url = urlparse(self.path)
        parts = [p for p in url.path.split("/") if p]
        q = parse_qs(url.query)
        if method == "GET" and parts == ["health"]:
            return {"ok": True}
        if method == "GET" and parts == ["courses", "teacher"]:
            return COURSES
        if method == "GET" and parts == ["courses", "student"]:
            return service.student_courses((q.get("studentId") or [""])[0])
        if method == "POST" and parts == ["sessions"]:
            return service.open_session(self._body().get("courseId"))
        if method == "POST" and len(parts) == 3 and parts[0] == "sessions" and parts[2] == "close":
            service.close_session(parts[1])
            return {"ok": True}
        if method == "GET" and len(parts) == 3 and parts[0] == "sessions" and parts[2] == "count":
            return {"count": service.count(parts[1])}
        if method == "POST" and parts == ["validate"]:
            time.sleep(LATENCY_MS / 1000)
            b = self._body()
            return service.validate(b.get("studentId"), b.get("sessionId"), b.get("code"))
        if method == "POST" and parts == ["enroll"]:
            time.sleep(LATENCY_MS / 1000)
            b = self._body()
            return {"course": service.enroll(b.get("studentId"), b.get("ticket"))}
        raise ApiError(404, "NOT_FOUND")

    def _handle(self, method):
        try:
            self._send(200, self._route(method))
        except ApiError as e:
            self._send(e.status, {"error": e.code, **e.extra})
        except (ValueError, TypeError):
            self._send(400, {"error": "INVALID_REQUEST"})

    def do_GET(self):
        self._handle("GET")

    def do_POST(self):
        self._handle("POST")

    def log_message(self, fmt, *args):
        sys.stderr.write("[%s] %s\n" % (time.strftime("%H:%M:%S"), fmt % args))


def lan_addresses():
    ips = set()
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ips.add(info[4][0])
    except OSError:
        pass
    return sorted(ip for ip in ips if not ip.startswith("127."))


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8080
    print(f"Servidor de incorporación en el puerto {port}")
    print("  Emulador Android:  http://10.0.2.2:%d" % port)
    for ip in lan_addresses():
        print("  Celular (misma red): http://%s:%d" % (ip, port))
    ThreadingHTTPServer(("0.0.0.0", port), Handler).serve_forever()
