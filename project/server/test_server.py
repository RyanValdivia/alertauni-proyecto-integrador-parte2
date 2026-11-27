import base64
import unittest

from server import ApiError, EnrollmentService, STEP_SECONDS, code_for_step, normalize, step_at

T0 = 1_699_999_990_000  # 10 s dentro de un paso de 30 s


class Clock:
    def __init__(self):
        self.t = T0

    def __call__(self):
        return self.t


class ServerTest(unittest.TestCase):
    def setUp(self):
        self.clock = Clock()
        self.svc = EnrollmentService(self.clock)

    def code(self, session, back=0):
        return code_for_step(base64.b64decode(session["secret"]), step_at(self.clock.t) - back)

    def err(self, fn, *a):
        with self.assertRaises(ApiError) as cm:
            fn(*a)
        return cm.exception.code

    def join(self, student, session_id, code):
        """Los dos pasos del flujo: validar y luego inscribir con el ticket."""
        v = self.svc.validate(student, session_id, code)
        return self.svc.enroll(student, v["ticket"])

    def test_vector_compartido_con_kotlin(self):
        # Mismo vector que EnrollmentCodeGeneratorTest: si cambia uno, debe cambiar el otro.
        self.assertEqual("UEAFJW", code_for_step(b"12345678901234567890", step_at(T0)))

    def test_flujo_feliz_por_qr_y_por_teclado(self):
        s = self.svc.open_session("c-idnp")
        self.assertEqual("c-idnp", self.join("a", s["sessionId"], self.code(s))["id"])
        self.assertEqual("c-idnp", self.join("b", None, self.code(s).lower())["id"])
        self.assertEqual(2, self.svc.count(s["sessionId"]))
        self.assertEqual(["c-idnp"], [c["id"] for c in self.svc.student_courses("a")])

    def test_validar_no_inscribe(self):
        s = self.svc.open_session("c-idnp")
        v = self.svc.validate("a", None, self.code(s))
        self.assertEqual("c-idnp", v["course"]["id"])
        self.assertEqual([], self.svc.student_courses("a"))
        self.assertEqual(0, self.svc.count(s["sessionId"]))

    def test_ticket_sobrevive_a_la_rotacion_del_codigo(self):
        s = self.svc.open_session("c-idnp")
        v = self.svc.validate("a", None, self.code(s))
        self.clock.t += 90_000  # el código ya no sirve, el ticket sí
        self.assertEqual("c-idnp", self.svc.enroll("a", v["ticket"])["id"])

    def test_ticket_vence_y_es_de_un_solo_uso_y_de_su_dueno(self):
        s = self.svc.open_session("c-idnp")
        v = self.svc.validate("a", None, self.code(s))
        self.assertEqual("INVALID_CODE", self.err(self.svc.enroll, "otro", v["ticket"]))
        self.clock.t += 121_000
        self.assertEqual("TICKET_EXPIRED", self.err(self.svc.enroll, "a", v["ticket"]))

    def test_cerrar_antes_de_confirmar(self):
        s = self.svc.open_session("c-idnp")
        v = self.svc.validate("a", None, self.code(s))
        self.svc.close_session(s["sessionId"])
        self.assertEqual("SESSION_CLOSED", self.err(self.svc.enroll, "a", v["ticket"]))

    def test_ya_inscrito_devuelve_el_curso(self):
        s = self.svc.open_session("c-bd")
        self.join("a", None, self.code(s))
        with self.assertRaises(ApiError) as cm:
            self.svc.validate("a", None, self.code(s))
        self.assertEqual("ALREADY_ENROLLED", cm.exception.code)
        self.assertEqual("c-bd", cm.exception.extra["course"]["id"])
        self.assertEqual(1, self.svc.count(s["sessionId"]))

    def test_invalido_y_expirado(self):
        s = self.svc.open_session("c-idnp")
        self.assertEqual("INVALID_CODE", self.err(self.svc.validate, "a", None, "AB"))
        self.assertEqual("INVALID_CODE", self.err(self.svc.validate, "a", "no-existe", self.code(s)))
        old = self.code(s)
        self.clock.t += 3 * STEP_SECONDS * 1000
        self.assertEqual("CODE_EXPIRED", self.err(self.svc.validate, "a", None, old))
        self.clock.t += 20 * STEP_SECONDS * 1000
        self.assertEqual("INVALID_CODE", self.err(self.svc.validate, "a", None, old))

    def test_sesion_cerrada_vencida_y_reemplazada(self):
        a = self.svc.open_session("c-so")
        b = self.svc.open_session("c-so")  # cierra la anterior
        self.assertEqual("SESSION_CLOSED", self.err(self.svc.validate, "x", a["sessionId"], self.code(a)))
        self.svc.close_session(b["sessionId"])
        self.assertEqual("SESSION_CLOSED", self.err(self.svc.validate, "x", b["sessionId"], self.code(b)))
        c = self.svc.open_session("c-idnp")
        self.clock.t = c["expiresAt"] + 1
        self.assertEqual("SESSION_EXPIRED", self.err(self.svc.validate, "x", c["sessionId"], self.code(c)))

    def test_bloqueo_por_intentos(self):
        s = self.svc.open_session("c-idnp")
        bad = "AAAAAA" if self.code(s) != "AAAAAA" else "BBBBBB"
        for _ in range(5):
            self.assertEqual("INVALID_CODE", self.err(self.svc.validate, "a", None, bad))
        self.assertEqual("TOO_MANY_ATTEMPTS", self.err(self.svc.validate, "a", None, self.code(s)))
        self.clock.t += 31_000
        self.assertEqual("c-idnp", self.join("a", None, self.code(s))["id"])

    def test_normalize(self):
        self.assertEqual("K7M4QX", normalize(" k7m-4qx "))


if __name__ == "__main__":
    unittest.main()
