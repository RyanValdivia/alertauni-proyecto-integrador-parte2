package com.unsa.idnp.incorporacion

import com.unsa.idnp.incorporacion.domain.EnrollmentCodeGenerator
import com.unsa.idnp.incorporacion.domain.EnrollmentQrPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnrollmentCodeGeneratorTest {
    private val secret = "12345678901234567890".toByteArray()
    private val t0 = 1_699_999_990_000L // 10 s dentro de un paso de 30 s

    @Test fun `codigo tiene 6 caracteres del alfabeto sin ambiguos`() {
        val code = EnrollmentCodeGenerator.codeAt(secret, t0)
        assertEquals(6, code.length)
        assertTrue(code.all { it in EnrollmentCodeGenerator.ALPHABET })
        assertTrue(code.none { it in "01IO" })
    }

    @Test fun `vector compartido con el servidor Python`() {
        // Mismo valor que server/test_server.py: ambos lados deben generar el mismo código.
        assertEquals("UEAFJW", EnrollmentCodeGenerator.codeAt(secret, t0))
    }

    @Test fun `mismo paso mismo codigo, otro paso otro codigo`() {
        val a = EnrollmentCodeGenerator.codeAt(secret, t0)
        assertEquals(a, EnrollmentCodeGenerator.codeAt(secret, t0 + 15_000))
        assertNotEquals(a, EnrollmentCodeGenerator.codeAt(secret, t0 + 30_000))
    }

    @Test fun `otro secreto otro codigo`() {
        assertNotEquals(
            EnrollmentCodeGenerator.codeAt(secret, t0),
            EnrollmentCodeGenerator.codeAt("abcdefghijklmnopqrst".toByteArray(), t0)
        )
    }

    @Test fun `acepta paso actual y vecinos pero no mas lejos`() {
        val code = EnrollmentCodeGenerator.codeAt(secret, t0)
        assertTrue(EnrollmentCodeGenerator.isValid(secret, code, t0))
        assertTrue(EnrollmentCodeGenerator.isValid(secret, code, t0 + 30_000))
        assertFalse(EnrollmentCodeGenerator.isValid(secret, code, t0 + 60_000))
        assertTrue(EnrollmentCodeGenerator.wasRecentlyValid(secret, code, t0 + 90_000))
    }

    @Test fun `cuenta regresiva`() {
        assertEquals(20, EnrollmentCodeGenerator.secondsUntilNext(t0))
        assertEquals(1, EnrollmentCodeGenerator.secondsUntilNext(t0 + 19_000))
    }

    @Test fun `normaliza lo tecleado`() {
        assertEquals("K7M4QX", EnrollmentCodeGenerator.normalize(" k7m-4qx "))
        assertEquals("K7M-4QX", EnrollmentCodeGenerator.format("K7M4QX"))
    }

    @Test fun `payload de QR ida y vuelta`() {
        val p = EnrollmentQrPayload("ab12cd34", "K7M4QX")
        assertEquals("unsa-curso://enroll?s=ab12cd34&c=K7M4QX", p.encode())
        assertEquals(p, EnrollmentQrPayload.parse(p.encode()))
    }

    @Test fun `payload ajeno o mal formado se rechaza`() {
        assertNull(EnrollmentQrPayload.parse("https://example.com"))
        assertNull(EnrollmentQrPayload.parse("unsa-curso://enroll?s=ab12cd34"))
        assertNull(EnrollmentQrPayload.parse("unsa-curso://enroll?s=ab12cd34&c=XX"))
    }
}
