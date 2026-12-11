package com.erns.alertauni

import com.erns.alertauni.data.model.ClassCodeRequest
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.CommentResponse
import com.erns.alertauni.data.model.CourseEnrollResponse
import com.erns.alertauni.data.model.NotificationItem
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.PostIdRequest
import com.erns.alertauni.data.model.PostPrivateRequest
import com.erns.alertauni.data.model.PostPrivateResponse
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.data.model.SupabaseListResponse
import com.erns.alertauni.data.model.SupabaseSimpleResponse
import com.erns.alertauni.data.model.UserProfile
import com.erns.alertauni.data.model.UserProfileResponse
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato app <-> backend: decodifica con los modelos reales de la app respuestas REALES guardadas de las
 * Edge Functions (src/test/resources/backend). Si el servidor cambia un campo, estas pruebas lo detectan.
 */
class BackendContractTest {
    // Misma configuracion que usa supabase-kt por defecto: ignora claves desconocidas.
    private val json = Json { ignoreUnknownKeys = true }

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource("backend/$name.json")!!.readText()

    @Test fun posts() {
        val posts = json.decodeFromString<SupabaseListResponse<PostEntity>>(fixture("posts")).data
        assertTrue(posts.isNotEmpty())
        val privado = posts.first { it.isPrivate }
        assertEquals("QA Estudiante", privado.receiverPrivate)
        assertEquals("QA-TEST", privado.courseCode)
        assertEquals(1, privado.authorType)
        assertTrue(posts.map { it.priority }.all { it in setOf("high", "medium", "low") })
        assertTrue(posts.all { it.date.matches(Regex("""\d{2}/\d{2}/\d{4} \d{2}:\d{2}""")) })
    }

    @Test fun comments() {
        val c = json.decodeFromString<SupabaseListResponse<CommentResponse>>(fixture("comments")).data
        assertTrue(c.isNotEmpty())
        assertTrue(c.all { it.email.isNotBlank() && it.author_name.isNotBlank() })
    }

    @Test fun courseCatalog() {
        val c = json.decodeFromString<SupabaseListResponse<CatalogCourseEntity>>(fixture("course_catalog")).data
        assertEquals("QA-TEST", c.single().courseCode)
        assertTrue(c.single().id.toIntOrNull() != null) // string con un entero: lo que envia la app de vuelta
    }

    @Test fun studentEnrollment() {
        val e = json.decodeFromString<SupabaseListResponse<StudentEnrollment>>(fixture("student_enrollment")).data.single()
        assertEquals("QA-TEST", e.courseCode)
        assertEquals("Docente", e.surname)
        assertEquals("2026-B", e.semester)
    }

    @Test fun findCourse() {
        val e = json.decodeFromString<SupabaseSimpleResponse<StudentEnrollment>>(fixture("find_course")).data
        assertEquals("QA-TEST", e.courseCode)
    }

    @Test fun courseStudent() {
        val s = json.decodeFromString<SupabaseListResponse<StudentEntity>>(fixture("course_student")).data
        assertEquals(2, s.size)
        assertTrue(s.all { it.student_id.toIntOrNull() != null })
    }

    @Test fun notifications() {
        val n = json.decodeFromString<SupabaseListResponse<NotificationItem>>(fixture("notifications")).data
        assertTrue(n.isNotEmpty())
        assertTrue(n.all { it.postId != null && it.message.length <= 110 && !it.read })
    }

    @Test fun publishResponses() {
        val pub = json.decodeFromString<SupabaseSimpleResponse<PostAddResponse>>(fixture("post_add_response")).data
        assertTrue(pub.post_id > 0)
        val priv = json.decodeFromString<SupabaseSimpleResponse<PostPrivateResponse>>(fixture("post_private_add_response")).data
        assertTrue(priv.published.isNotBlank())
        val enroll = json.decodeFromString<SupabaseSimpleResponse<CourseEnrollResponse>>(fixture("course_enroll")).data
        assertTrue(enroll.created.isNotBlank())
    }

    @Test fun profiles() {
        val p = json.decodeFromString<SupabaseSimpleResponse<UserProfile>>(fixture("check_profile")).data
        assertEquals("PROFESSOR", p.user_type)
        val u = json.decodeFromString<SupabaseSimpleResponse<UserProfileResponse>>(fixture("update_profile")).data
        assertEquals(1, u.userType)
    }

    @Test fun requestsSentToTheServer() {
        val req = json.encodeToString(PostRequest("3", "t", "c", false, true, "high", client_id = "abc"))
        assertTrue(req.contains("\"client_id\":\"abc\"") && req.contains("\"course_catalog_id\":\"3\""))
        val priv = json.encodeToString(PostPrivateRequest("3", "t", "c", "9", true, "low", "xyz"))
        assertTrue(priv.contains("\"receiver_private\":\"9\"") && priv.contains("\"client_id\":\"xyz\""))
        assertEquals("{\"post_id\":7}", json.encodeToString(PostIdRequest(7)))
        assertEquals("{\"class_code\":\"AB12\"}", json.encodeToString(ClassCodeRequest("AB12")))
        assertFalse(req.contains("null"))
    }
}
