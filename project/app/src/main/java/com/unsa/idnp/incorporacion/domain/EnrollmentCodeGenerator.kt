package com.unsa.idnp.incorporacion.domain

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Código de inscripción rotativo basado en TOTP (RFC 6238).
 *
 * El mismo código alimenta al QR y al código alfanumérico de respaldo: ambos
 * rotan juntos cada [STEP_SECONDS]. Es Kotlin puro (sin Android) para poder
 * portarlo 1:1 a la Edge Function y probarlo con tests JVM.
 */
object EnrollmentCodeGenerator {
    const val STEP_SECONDS = 30L
    const val CODE_LENGTH = 6

    /** Sin I, O, 0, 1 para evitar confusiones al teclear. 32 símbolos = 5 bits cada uno. */
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun stepAt(epochMillis: Long): Long = epochMillis / 1000 / STEP_SECONDS

    fun codeAt(secret: ByteArray, epochMillis: Long): String = codeForStep(secret, stepAt(epochMillis))

    fun codeForStep(secret: ByteArray, step: Long): String {
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(secret, "HmacSHA1")) }
        val hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array())
        // Dynamic truncation (RFC 4226 §5.3)
        val offset = hash.last().toInt() and 0x0F
        val bin = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        return buildString {
            for (i in CODE_LENGTH - 1 downTo 0) append(ALPHABET[(bin shr (5 * i)) and 0x1F])
        }
    }

    /** Segundos hasta que el código vigente cambie (1..STEP_SECONDS). */
    fun secondsUntilNext(epochMillis: Long): Int =
        (STEP_SECONDS - (epochMillis / 1000) % STEP_SECONDS).toInt()

    /** Fracción restante del paso actual, 1f = recién generado, 0f = a punto de rotar. */
    fun remainingFraction(epochMillis: Long): Float {
        val intoStep = epochMillis % (STEP_SECONDS * 1000)
        return 1f - intoStep / (STEP_SECONDS * 1000f)
    }

    /** Pasos válidos para [epochMillis]: actual ± [skewSteps] (latencia / desfase de reloj). */
    fun acceptedSteps(epochMillis: Long, skewSteps: Int = 1): LongRange {
        val s = stepAt(epochMillis)
        return (s - skewSteps)..(s + skewSteps)
    }

    fun isValid(secret: ByteArray, code: String, epochMillis: Long, skewSteps: Int = 1): Boolean =
        acceptedSteps(epochMillis, skewSteps).any { codeForStep(secret, it) == code }

    /** true si el código fue válido hace poco (pasos [fromBack]..[toBack] atrás): "expiró". */
    fun wasRecentlyValid(
        secret: ByteArray, code: String, epochMillis: Long, fromBack: Int = 2, toBack: Int = 10
    ): Boolean {
        val s = stepAt(epochMillis)
        return (fromBack..toBack).any { codeForStep(secret, s - it) == code }
    }

    /** Normaliza lo que teclea el alumno: mayúsculas y sin espacios/guiones. */
    fun normalize(raw: String): String =
        raw.uppercase().filter { it in ALPHABET }

    /** "K7M4QX" -> "K7M-4QX" para mostrar. */
    fun format(code: String): String =
        if (code.length == CODE_LENGTH) code.substring(0, 3) + "-" + code.substring(3) else code
}
