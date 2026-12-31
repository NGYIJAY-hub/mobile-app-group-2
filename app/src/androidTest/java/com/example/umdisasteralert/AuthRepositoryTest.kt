package com.example.umdisasteralert

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.umdisasteralert.data.remote.SupabaseException
import com.example.umdisasteralert.data.repository.AuthRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.example.umdisasteralert.data.repository.SessionRepository
import org.junit.Assert.assertNull
import java.io.File

@RunWith(AndroidJUnit4::class)
class AuthRepositoryTest {

    // Request password through the emulator

    private fun requestPassword(email: String): String {

        val latch = CountDownLatch(1)
        var password: String? = null

        val scenario =
            ActivityScenario.launch(TestPasswordActivity::class.java)

        try {
            scenario.onActivity { activity ->

                val input = EditText(activity)

                input.hint = "Enter test account password"

                input.inputType =
                    InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_VARIATION_PASSWORD

                input.isSaveEnabled = false

                AlertDialog.Builder(activity)
                    .setTitle("AwasUM Login Test")
                    .setMessage(email)
                    .setView(input)
                    .setCancelable(false)
                    .setPositiveButton("Login") { _, _ ->
                        password = input.text.toString()
                        input.text.clear()
                        latch.countDown()
                    }
                    .setNegativeButton("Cancel") { _, _ ->
                        latch.countDown()
                    }
                    .show()
            }

            check(latch.await(120, TimeUnit.SECONDS)) {
                "Password entry timed out"
            }

            return requireNotNull(password) {
                "Login test cancelled"
            }

        } finally {
            scenario.close()
        }
    }

    // Test 1: Student login

    @Test
    fun testStudentLogin() = runBlocking {

        val email = "student01@example.com"
        val password = requestPassword(email)

        val session = AuthRepository.login(
            email,
            password
        )

        try {
            assertEquals(email, session.email)
            assertEquals("user", session.role)
            assertFalse(session.isAdmin)
            assertTrue(session.accessToken.isNotBlank())
            assertTrue(session.refreshToken.isNotBlank())

        } finally {
            AuthRepository.logout(session.accessToken)
        }
    }

    // Test 2: Administrator login

    @Test
    fun testAdminLogin() = runBlocking {

        val email = "admin01@example.com"
        val password = requestPassword(email)

        val session = AuthRepository.login(
            email,
            password
        )

        try {
            assertEquals(email, session.email)
            assertEquals("admin", session.role)
            assertTrue(session.isAdmin)
            assertTrue(session.accessToken.isNotBlank())
            assertTrue(session.refreshToken.isNotBlank())

        } finally {
            AuthRepository.logout(session.accessToken)
        }
    }

    // Test 3: Incorrect password rejection

    @Test
    fun testIncorrectPassword() = runBlocking {

        try {
            val session = AuthRepository.login(
                "student01@example.com",
                UUID.randomUUID().toString()
            )

            AuthRepository.logout(session.accessToken)
            fail("Incorrect password was accepted")

        } catch (e: SupabaseException) {

            assertEquals(400, e.statusCode)
        }
        // Test 4: Session token refreshing
    }

    @Test
    fun testSessionRefresh() = runBlocking {

        val email = "student01@example.com"
        val password = requestPassword(email)

        val originalSession = AuthRepository.login(
            email,
            password
        )

        var activeSession = originalSession

        try {
            val refreshedSession =
                AuthRepository.refreshSession(
                    originalSession.refreshToken
                )

            activeSession = refreshedSession

            assertEquals(
                originalSession.userId,
                refreshedSession.userId
            )

            assertEquals(
                originalSession.email,
                refreshedSession.email
            )

            assertEquals(
                "user",
                refreshedSession.role
            )

            assertTrue(
                refreshedSession.accessToken.isNotBlank()
            )

            assertTrue(
                refreshedSession.refreshToken.isNotBlank()
            )

            assertTrue(
                refreshedSession.expiresIn > 0
            )

            assertFalse(refreshedSession.isAdmin)

            println("Session refresh successful!")

        } finally {
            AuthRepository.logout(
                activeSession.accessToken
            )
        }
    }
    // Test 5: Automatic session restoration

    @Test
    fun testAutomaticSessionRestore() = runBlocking {

        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        val testDirectory = File(
            context.cacheDir,
            "restore_test_${UUID.randomUUID()}"
        )

        check(testDirectory.mkdirs())

        val testContext = object : ContextWrapper(context) {

            override fun getApplicationContext(): Context {
                return this
            }

            override fun getNoBackupFilesDir(): File {
                return testDirectory
            }
        }

        val repository = SessionRepository(testContext)

        val email = "student01@example.com"

        try {

            // Confirm there is no existing session

            assertFalse(repository.hasSavedSession())

            // Login using password

            val password = requestPassword(email)

            val originalSession = repository.login(
                email,
                password
            )

            var activeSession = originalSession

            try {

                // Confirm session was saved

                assertTrue(repository.hasSavedSession())

                // Create a fresh repository instance

                val reopenedRepository =
                    SessionRepository(testContext)

                // Restore without entering password again

                val restoredSession =
                    reopenedRepository.restoreSession()

                checkNotNull(restoredSession) {
                    "Session restoration failed"
                }

                activeSession = restoredSession

                // Verify user identity

                assertEquals(
                    originalSession.userId,
                    restoredSession.userId
                )

                assertEquals(
                    email,
                    restoredSession.email
                )

                assertEquals(
                    "user",
                    restoredSession.role
                )

                assertFalse(restoredSession.isAdmin)

                assertTrue(
                    restoredSession.accessToken.isNotBlank()
                )

                assertTrue(
                    reopenedRepository.hasSavedSession()
                )

            } finally {

                // Logout and remove saved session

                repository.logout(
                    activeSession.accessToken
                )
            }

            // Verify logout

            assertFalse(repository.hasSavedSession())

            assertNull(repository.restoreSession())

            println("Session restoration successful!")
            println("Logout and session removal successful!")

        } finally {

            testDirectory.deleteRecursively()
        }

        Unit
    }
}