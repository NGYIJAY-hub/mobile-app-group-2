package com.example.umdisasteralert

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.umdisasteralert.data.local.SessionManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SessionManagerTest {

    private lateinit var sessionManager: SessionManager
    private lateinit var testDirectory: File
    private lateinit var testContext: Context

    @Before
    fun setup() {

        val context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        testDirectory = File(
            context.cacheDir,
            "session_test_${UUID.randomUUID()}"
        )

        check(testDirectory.mkdirs())

        testContext = object : ContextWrapper(context) {

            override fun getApplicationContext(): Context {
                return this
            }

            override fun getNoBackupFilesDir(): File {
                return testDirectory
            }
        }

        sessionManager = SessionManager(testContext)
    }

    // Test 1: Save and retrieve token

    @Test
    fun testSaveAndRetrieveToken() = runBlocking {

        val token = UUID.randomUUID().toString()

        sessionManager.saveRefreshToken(token)

        val savedToken =
            sessionManager.getRefreshToken()

        assertEquals(token, savedToken)
    }

    // Test 2: Check encrypted file storage

    @Test
    fun testEncryptedStorage() = runBlocking {

        val token = UUID.randomUUID().toString()

        sessionManager.saveRefreshToken(token)

        val file = File(
            testDirectory,
            "awasum_session.enc"
        )

        assertTrue(file.exists())

        val storedData = file.readBytes()

        assertTrue(storedData.isNotEmpty())

        assertFalse(
            String(storedData, Charsets.ISO_8859_1)
                .contains(token)
        )
    }

    // Test 3: Replace an existing token

    @Test
    fun testReplaceToken() = runBlocking {

        val firstToken = UUID.randomUUID().toString()
        val secondToken = UUID.randomUUID().toString()

        sessionManager.saveRefreshToken(firstToken)

        sessionManager.saveRefreshToken(secondToken)

        assertEquals(
            secondToken,
            sessionManager.getRefreshToken()
        )
    }

    // Test 4: Clear session

    @Test
    fun testClearSession() = runBlocking {

        val token = UUID.randomUUID().toString()

        sessionManager.saveRefreshToken(token)

        sessionManager.clearSession()

        assertNull(sessionManager.getRefreshToken())
    }

    // Test 5: Retrieve token using a new instance

    @Test
    fun testSessionPersistence() = runBlocking {

        val token = UUID.randomUUID().toString()

        sessionManager.saveRefreshToken(token)

        val newSessionManager =
            SessionManager(testContext)

        assertEquals(
            token,
            newSessionManager.getRefreshToken()
        )
    }

    @After
    fun cleanup() {
        testDirectory.deleteRecursively()
    }
}