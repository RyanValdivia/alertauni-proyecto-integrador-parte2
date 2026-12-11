package com.erns.alertauni.screen.course

import com.erns.alertauni.data.model.StudentEnrollment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseFilterTest {

    private val sampleCourses = listOf(
        StudentEnrollment(
            course_catalog_id = "cat-1",
            courseId = "c1",
            courseCode = "1703133",
            courseName = "Introducción al Desarrollo de Nuevas Plataformas",
            semester = "2026-B",
            courseType = "Teoría",
            groupType = "A",
            firstname = "Rosa",
            surname = "Quispe",
            email = "rquispe@unsa.edu.pe"
        ),
        StudentEnrollment(
            course_catalog_id = "cat-2",
            courseId = "c2",
            courseCode = "1703121",
            courseName = "Ingeniería de Software",
            semester = "2026-B",
            courseType = "Laboratorio",
            groupType = "B",
            firstname = "Luis",
            surname = "Mamani",
            email = "lmamani@unsa.edu.pe"
        ),
        StudentEnrollment(
            course_catalog_id = "cat-3",
            courseId = "c3",
            courseCode = "1703140",
            courseName = "Base de Datos II",
            semester = "2026-A",
            courseType = "Teoría",
            groupType = "A",
            firstname = "Ernesto",
            surname = "Suárez",
            email = "esuarezlo@unsa.edu.pe"
        )
    )

    @Test
    fun `empty query and null type returns all courses sorted by name`() {
        val result = filterEnrollments(sampleCourses, "", null)
        assertEquals(listOf("cat-3", "cat-2", "cat-1"), result.map { it.course_catalog_id })
    }

    @Test
    fun `query matches course name ignoring accents and case`() {
        val result = filterEnrollments(sampleCourses, "ingenieria", null)
        assertEquals(1, result.size)
        assertEquals("1703121", result.first().courseCode)
    }

    @Test
    fun `query matches teacher surname ignoring accents`() {
        val result = filterEnrollments(sampleCourses, "suarez", null)
        assertEquals(1, result.size)
        assertEquals("1703140", result.first().courseCode)
    }

    @Test
    fun `query matches course code`() {
        val result = filterEnrollments(sampleCourses, "1703133", null)
        assertEquals(1, result.size)
        assertEquals("cat-1", result.first().course_catalog_id)
    }

    @Test
    fun `courseType filter combines with query`() {
        val onlyTheory = filterEnrollments(sampleCourses, "", "Teoría")
        assertEquals(2, onlyTheory.size)

        val theoryWithQuery = filterEnrollments(sampleCourses, "plataformas", "Teoría")
        assertEquals(1, theoryWithQuery.size)
        assertEquals("cat-1", theoryWithQuery.first().course_catalog_id)

        val labWithNonMatchingQuery = filterEnrollments(sampleCourses, "plataformas", "Laboratorio")
        assertTrue(labWithNonMatchingQuery.isEmpty())
    }
}
