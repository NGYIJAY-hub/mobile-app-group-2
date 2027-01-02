package com.example.umdisasteralert

import org.junit.Assert.*
import org.junit.Test

class StudentRegistrationTest {
    @Test fun normalizesStudentEmail() {
        assertTrue(StudentRegistration.accepts("  Demo.Name@SISWA.UM.EDU.MY "))
    }

    @Test fun rejectsInvalidOrOtherMailboxes() {
        listOf("student01@example.com", "user@um.edu.my", "user@siswa.um.edu.my.test",
            "user@@siswa.um.edu.my", "@siswa.um.edu.my", "a..b@siswa.um.edu.my",
            "user@siswa-old.um.edu.my", "a b@siswa.um.edu.my").forEach {
            assertFalse(StudentRegistration.accepts(it))
        }
    }

    @Test fun checksPasswordAndConfirmation() {
        val sample = "x".repeat(12)
        assertNotNull(StudentRegistration.passwordError("abc", "abc"))
        assertNotNull(StudentRegistration.passwordError(sample, sample + " "))
        assertNull(StudentRegistration.passwordError(sample, sample))
    }
}
