package com.unsa.idnp.incorporacion.data

import android.util.Base64
import com.unsa.idnp.incorporacion.data.model.Course
import com.unsa.idnp.incorporacion.data.model.EnrollmentException
import com.unsa.idnp.incorporacion.data.model.EnrollmentFailure
import com.unsa.idnp.incorporacion.data.model.EnrollmentSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Habla con `server/server.py` por HTTP+JSON (sin librerías externas). El servidor guarda
 * las ventanas y valida los códigos, así docente y estudiante pueden estar en dispositivos distintos.
 */
class RemoteEnrollmentRepository(private val settings: ServerSettings) : EnrollmentRepository {

    private class HttpError(val status: Int, val body: JSONObject) : IOException("HTTP $status")

    private suspend fun request(method: String, path: String, body: JSONObject? = null): String =
        withContext(Dispatchers.IO) {
            val conn = URL(settings.baseUrl + path).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = TIMEOUT_MS
                conn.readTimeout = TIMEOUT_MS
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw HttpError(status, runCatching { JSONObject(text) }.getOrDefault(JSONObject()))
                }
                text
            } finally {
                conn.disconnect()
            }
        }

    override suspend fun ping(): Boolean = try {
        request("GET", "/health"); true
    } catch (e: Exception) {
        false
    }

    override suspend fun getTeacherCourses(): Result<List<Course>> = runCatching {
        parseCourses(JSONArray(request("GET", "/courses/teacher")))
    }

    override suspend fun getStudentCourses(): Result<List<Course>> = runCatching {
        val id = URLEncoder.encode(settings.studentId, "UTF-8")
        parseCourses(JSONArray(request("GET", "/courses/student?studentId=$id")))
    }

    override suspend fun openSession(course: Course): Result<EnrollmentSession> = runCatching {
        val j = JSONObject(request("POST", "/sessions", JSONObject().put("courseId", course.id)))
        EnrollmentSession(
            sessionId = j.getString("sessionId"),
            course = parseCourse(j.getJSONObject("course")),
            secret = Base64.decode(j.getString("secret"), Base64.DEFAULT),
            openedAtMillis = j.getLong("openedAt"),
            expiresAtMillis = j.getLong("expiresAt"),
            serverTimeMillis = j.getLong("serverTime")
        )
    }

    override suspend fun closeSession(sessionId: String): Result<Unit> = runCatching {
        request("POST", "/sessions/$sessionId/close", JSONObject())
        Unit
    }

    /** El docente consulta el contador cada pocos segundos. */
    override fun observeEnrolledCount(sessionId: String): Flow<Int> = flow {
        while (true) {
            runCatching { JSONObject(request("GET", "/sessions/$sessionId/count")).getInt("count") }
                .onSuccess { emit(it) }
            delay(POLL_MS)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun redeem(sessionId: String?, code: String): Result<Course> {
        val body = JSONObject().put("studentId", settings.studentId).put("code", code)
        if (sessionId != null) body.put("sessionId", sessionId)
        return try {
            val j = JSONObject(request("POST", "/redeem", body))
            Result.success(parseCourse(j.getJSONObject("course")))
        } catch (e: HttpError) {
            Result.failure(EnrollmentException(failureOf(e)))
        } catch (e: Exception) {
            Result.failure(EnrollmentException(EnrollmentFailure.Unexpected(e.message.orEmpty())))
        }
    }

    private fun failureOf(e: HttpError): EnrollmentFailure = when (e.body.optString("error")) {
        "INVALID_CODE" -> EnrollmentFailure.InvalidCode
        "CODE_EXPIRED" -> EnrollmentFailure.CodeExpired
        "SESSION_CLOSED" -> EnrollmentFailure.SessionClosed
        "SESSION_EXPIRED" -> EnrollmentFailure.SessionExpired
        "ALREADY_ENROLLED" -> EnrollmentFailure.AlreadyEnrolled
        "TOO_MANY_ATTEMPTS" -> EnrollmentFailure.TooManyAttempts(e.body.optInt("retryAfter", 30))
        else -> EnrollmentFailure.Unexpected("HTTP ${e.status}")
    }

    private fun parseCourses(a: JSONArray) = List(a.length()) { parseCourse(a.getJSONObject(it)) }

    private fun parseCourse(o: JSONObject) = Course(
        id = o.getString("id"), code = o.getString("code"), name = o.getString("name"),
        type = o.getString("type"), group = o.getString("group"), teacher = o.getString("teacher")
    )

    private companion object {
        const val TIMEOUT_MS = 5000
        const val POLL_MS = 2000L
    }
}
