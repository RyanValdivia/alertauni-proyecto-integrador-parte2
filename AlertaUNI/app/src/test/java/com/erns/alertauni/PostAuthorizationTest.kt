package com.erns.alertauni

import com.erns.alertauni.common.PostAuthorization
import com.erns.alertauni.common.PostOrdering
import com.erns.alertauni.common.UserSessionContext
import com.erns.alertauni.data.model.PostEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostAuthorizationTest {

    private fun post(
        id: Int,
        isPrivate: Boolean,
        receiverPrivate: String = "",
        courseCode: String = "1703133",
        date: String = "30/09/2026"
    ) = PostEntity(
        id = id,
        authorName = "Dra. Rosa Quispe",
        authorType = 1,
        courseCode = courseCode,
        courseName = "IDNP",
        title = "Anuncio $id",
        content = "Contenido $id",
        allowComments = true,
        countComments = 0,
        isPrivate = isPrivate,
        date = date,
        receiverPrivate = receiverPrivate
    )

    @Test
    fun unauthenticatedUser_cannotViewAnyPosts() {
        val unauthenticated = UserSessionContext()
        val publicPost = post(1, isPrivate = false)
        val privatePost = post(2, isPrivate = true, receiverPrivate = "Ana Torres")

        assertFalse(PostAuthorization.canViewPost(publicPost, unauthenticated))
        assertFalse(PostAuthorization.canViewPost(privatePost, unauthenticated))
    }

    @Test
    fun student_seesOnlyPublicPostsAndOwnPrivatePosts() {
        val anaSession = UserSessionContext(
            userId = "s1",
            email = "ana@unsa.edu.pe",
            fullName = "Ana Torres",
            userType = "STUDENT"
        )

        val posts = listOf(
            post(1, isPrivate = false, date = "28/09/2026"),
            post(2, isPrivate = true, receiverPrivate = "Ana Torres", date = "30/09/2026"),
            post(3, isPrivate = true, receiverPrivate = "Carlos Ríos", date = "30/09/2026"),
            post(4, isPrivate = true, receiverPrivate = "s1", date = "29/09/2026")
        )

        val authorizedSorted = PostOrdering.sortNewestFirst(
            PostAuthorization.filterAuthorizedPosts(posts, anaSession)
        )

        assertEquals(listOf(2, 4, 1), authorizedSorted.map { it.id })
    }

    @Test
    fun student_cannotViewPrivatePostEvenFromRealtimeEvent() {
        val carlosSession = UserSessionContext(
            userId = "s2",
            email = "carlos@unsa.edu.pe",
            fullName = "Carlos Ríos",
            userType = "STUDENT"
        )

        val privateForAna = post(10, isPrivate = true, receiverPrivate = "Ana Torres")
        val privateForCarlos = post(11, isPrivate = true, receiverPrivate = "Carlos Ríos")

        assertFalse(PostAuthorization.canViewPost(privateForAna, carlosSession, authorId = "prof-1"))
        assertTrue(PostAuthorization.canViewPost(privateForCarlos, carlosSession, authorId = "prof-1"))
    }

    @Test
    fun professor_inRealtimeSeesOwnPrivatePost_andNotAnotherProfessorsPrivatePost() {
        val profSession = UserSessionContext(
            userId = "prof-1",
            email = "rosa@unsa.edu.pe",
            fullName = "Rosa Quispe",
            userType = "PROFESSOR"
        )

        val ownPrivate = post(20, isPrivate = true, receiverPrivate = "s1")
        val otherProfPrivate = post(21, isPrivate = true, receiverPrivate = "s2")

        assertTrue(PostAuthorization.canViewPost(ownPrivate, profSession, authorId = "prof-1"))
        assertFalse(PostAuthorization.canViewPost(otherProfPrivate, profSession, authorId = "prof-2"))
    }

    @Test
    fun allowedCourseCodes_restrictsVisibilityToEnrolledCourses() {
        val studentSession = UserSessionContext(
            userId = "s1",
            email = "ana@unsa.edu.pe",
            fullName = "Ana Torres",
            userType = "STUDENT",
            allowedCourseCodes = setOf("1703133")
        )

        val enrolledPost = post(30, isPrivate = false, courseCode = "1703133")
        val otherCoursePost = post(31, isPrivate = false, courseCode = "1703140")

        assertTrue(PostAuthorization.canViewPost(enrolledPost, studentSession))
        assertFalse(PostAuthorization.canViewPost(otherCoursePost, studentSession))
    }
}
