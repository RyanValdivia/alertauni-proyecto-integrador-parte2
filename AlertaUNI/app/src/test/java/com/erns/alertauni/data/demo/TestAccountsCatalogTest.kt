package com.erns.alertauni.data.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestAccountsCatalogTest {

    @Test
    fun `mandatory accounts match exact required emails and roles`() {
        assertEquals("esuarezlo@unsa.edu.pe", TestAccountsCatalog.mandatoryProfessor.email)
        assertEquals("PROFESSOR", TestAccountsCatalog.mandatoryProfessor.userType)
        assertEquals("esuarezlo@gmail.com", TestAccountsCatalog.mandatoryStudent.email)
        assertEquals("STUDENT", TestAccountsCatalog.mandatoryStudent.userType)
        assertEquals(2, TestAccountsCatalog.mandatoryAccounts.size)
    }

    @Test
    fun `defaultForRole returns mandatory account for each role`() {
        assertEquals("esuarezlo@unsa.edu.pe", TestAccountsCatalog.defaultForRole("PROFESSOR").email)
        assertEquals("esuarezlo@gmail.com", TestAccountsCatalog.defaultForRole("STUDENT").email)
    }

    @Test
    fun `all test accounts have unique emails and DemoStore includes team and mandatory students`() {
        val emails = TestAccountsCatalog.allAccounts.map { it.email.lowercase() }
        assertEquals(emails.size, emails.toSet().size)
        assertEquals(
            setOf(
                "rvaldiviase@unsa.edu.pe",
                "jajra@unsa.edu.pe",
                "dhuacanij@unsa.edu.pe",
                "shanccom@unsa.edu.pe"
            ),
            TestAccountsCatalog.additionalAccounts.map { it.email }.toSet()
        )

        val store = DemoStore()
        assertTrue(store.students.any { it.email == "esuarezlo@gmail.com" })
        assertTrue(store.students.any { it.email == "rvaldiviase@unsa.edu.pe" })
        assertTrue(store.students.any { it.email == "jajra@unsa.edu.pe" })
        assertTrue(store.students.any { it.email == "dhuacanij@unsa.edu.pe" })
        assertTrue(store.students.any { it.email == "shanccom@unsa.edu.pe" })
        assertTrue(store.posts.any { it.isPrivate && it.receiverPrivate == "Ernesto Suárez" })
    }
}
