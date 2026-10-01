import unittest

from server import (ApiError, EnrollmentService, STEP_SECONDS, code_for_step, normalize, step_at)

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

    def code(self, session):
        import base64
        return code_for_step(base64.b64decode(session["secret"]), step_at(self.clock.t))

    def err(self, fn, *a):
        with self.assertRaises(ApiError) as cm:
            fn(*a)
        return cm.exception.code

    def test_vector_compartido_con_kotlin(self):
        # Mismo vector que EnrollmentCodeGeneratorTest: si cambia uno, debe cambiar el otro.
        self.assertEqual("UEAFJW", code_for_step(b"12345678901234567890", step_at(T0)))

    def test_flujo_feliz_por_qr_y_por_teclado(self):
        s = self.svc.open_session("c-idnp")
        self.assertEqual("c-idnp", self.svc.redeem("a", s["sessionId"], self.code(s))["id"])
        self.assertEqual("c-idnp", self.svc.redeem("b", None, self.code(s).lower())["id"])
        self.assertEqual(2, self.svc.count(s["sessionId"]))
        self.assertEqual(["c-idnp"], [c["id"] for c in self.svc.student_courses("a")])

    def test_ya_inscrito(self):
        s = self.svc.open_session("c-bd")
        self.svc.redeem("a", None, self.code(s))
        self.assertEqual("ALREADY_ENROLLED", self.err(self.svc.redeem, "a", None, self.code(s)))
        self.assertEqual(1, self.svc.count(s["sessionId"]))

    def test_invalido_y_expirado(self):
        s = self.svc.open_session("c-idnp")
        self.assertEqual("INVALID_CODE", self.err(self.svc.redeem, "a", None, "AB"))
        self.assertEqual("INVALID_CODE", self.err(self.svc.redeem, "a", "no-existe", self.code(s)))
        old = self.code(s)
        self.clock.t += 3 * STEP_SECONDS * 1000
        self.assertEqual("CODE_EXPIRED", self.err(self.svc.redeem, "a", None, old))
        self.clock.t += 20 * STEP_SECONDS * 1000
        self.assertEqual("INVALID_CODE", self.err(self.svc.redeem, "a", None, old))

    def test_sesion_cerrada_vencida_y_reemplazada(self):
        a = self.svc.open_session("c-so")
        b = self.svc.open_session("c-so")  # cierra la anterior
        self.assertEqual("SESSION_CLOSED", self.err(self.svc.redeem, "x", a["sessionId"], self.code(a)))
        self.svc.close_session(b["sessionId"])
        self.assertEqual("SESSION_CLOSED", self.err(self.svc.redeem, "x", b["sessionId"], self.code(b)))
        c = self.svc.open_session("c-idnp")
        self.clock.t = c["expiresAt"] + 1
        self.assertEqual("SESSION_EXPIRED", self.err(self.svc.redeem, "x", c["sessionId"], self.code(c)))

    def test_bloqueo_por_intentos(self):
        s = self.svc.open_session("c-idnp")
        bad = "AAAAAA" if self.code(s) != "AAAAAA" else "BBBBBB"
        for _ in range(5):
            self.assertEqual("INVALID_CODE", self.err(self.svc.redeem, "a", None, bad))
        self.assertEqual("TOO_MANY_ATTEMPTS", self.err(self.svc.redeem, "a", None, self.code(s)))
        self.clock.t += 31_000
        self.assertEqual("c-idnp", self.svc.redeem("a", None, self.code(s))["id"])

    def test_normalize(self):
        self.assertEqual("K7M4QX", normalize(" k7m-4qx "))


if __name__ == "__main__":
    unittest.main()
