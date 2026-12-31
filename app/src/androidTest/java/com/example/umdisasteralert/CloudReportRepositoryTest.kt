package com.example.umdisasteralert

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.data.repository.AuthRepository
import com.example.umdisasteralert.data.repository.CloudReportRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.graphics.Bitmap
import android.graphics.Color
import com.example.umdisasteralert.data.repository.ReportPhotoRepository
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class CloudReportRepositoryTest {

    // Request test account password through emulator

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
                    .setTitle("AwasUM Cloud Report Test")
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

    // Complete cloud reporting integration test

    @Test
    fun testCloudReporting() = runBlocking {

        // Step 1: Generate a unique test report ID

        val reportId = UUID.randomUUID().toString()

        val studentEmail = "student01@example.com"

        val adminEmail = "admin01@example.com"

        // Step 2: Login as student

        val studentSession = AuthRepository.login(
            studentEmail,
            requestPassword(studentEmail)
        )

        try {

            assertEquals("user", studentSession.role)

            assertFalse(studentSession.isAdmin)

            println("Student login successful")

            // Step 3: Create a test report

            val report = ReportEntity(
                reportId,
                "OTHER",
                "TEST - Cloud reporting",
                "TEST ONLY - Cloud reporting ($reportId). No actual incident.",
                null,
                "PENDING",
                System.currentTimeMillis(),
                null
            )

            // Step 4: Submit report to Supabase

            val submittedId =
                CloudReportRepository.submitReport(
                    report,
                    studentSession.accessToken
                )

            assertEquals(reportId, submittedId)

            println("Report submission successful")

            // Step 5: Retrieve report from Supabase

            val retrievedReport = checkNotNull(
                CloudReportRepository.getReportById(
                    reportId,
                    studentSession.accessToken
                )
            ) {
                "Submitted report could not be retrieved"
            }

            // Step 6: Verify report information

            assertEquals(
                reportId,
                retrievedReport.id
            )

            assertEquals(
                studentSession.userId,
                retrievedReport.userId
            )

            assertEquals(
                report.category,
                retrievedReport.category
            )

            assertEquals(
                report.location,
                retrievedReport.location
            )

            assertEquals(
                report.description,
                retrievedReport.description
            )

            assertEquals(
                "PENDING",
                retrievedReport.status
            )

            assertTrue(
                retrievedReport.createdAt.isNotBlank()
            )

            println("Report details verified")

            // Step 7: Verify student's report history

            val studentReports =
                CloudReportRepository.getMyReports(
                    studentSession
                )

            assertTrue(
                "Submitted report missing from student history",
                studentReports.any { it.id == reportId }
            )

            assertTrue(
                "Student history contains another user's report",
                studentReports.all {
                    it.userId == studentSession.userId
                }
            )

            println("Student report history verified")

        } finally {

            AuthRepository.logout(
                studentSession.accessToken
            )
        }

        // Step 8: Login as administrator

        val adminSession = AuthRepository.login(
            adminEmail,
            requestPassword(adminEmail)
        )

        try {

            assertEquals(
                "admin",
                adminSession.role
            )

            assertTrue(adminSession.isAdmin)

            println("Administrator login successful")

            // Step 9: Retrieve reports as administrator

            val adminReports =
                CloudReportRepository.getAllReports(
                    adminSession
                )

            val submittedReport = checkNotNull(
                adminReports.find {
                    it.id == reportId
                }
            ) {
                "Administrator cannot retrieve student report"
            }

            // Step 10: Verify report ownership and status

            assertEquals(
                studentSession.userId,
                submittedReport.userId
            )

            assertEquals(
                "PENDING",
                submittedReport.status
            )

            assertEquals(
                "OTHER",
                submittedReport.category
            )

            println("Administrator report retrieval successful")

            println("Cloud reporting integration test passed")

        } finally {

            AuthRepository.logout(
                adminSession.accessToken
            )
        }

        Unit
    }
    // Test evidence photo upload and retrieval

    @Test
    fun testReportPhotoUpload() = runBlocking {

        // Generate a sample JPEG image

        val bitmap = Bitmap.createBitmap(
            300,
            300,
            Bitmap.Config.ARGB_8888
        )

        bitmap.eraseColor(
            Color.rgb(30, 60, 120)
        )

        val photo = ByteArrayOutputStream().use { output ->

            check(
                bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    85,
                    output
                )
            ) {
                "JPEG generation failed"
            }

            output.toByteArray()
        }

        bitmap.recycle()

        assertTrue(photo.isNotEmpty())

        assertTrue(photo.size <= 1024 * 1024)

        println("Sample JPEG generated successfully")

        // Login as student

        val studentEmail = "student01@example.com"

        val studentSession = AuthRepository.login(
            studentEmail,
            requestPassword(studentEmail)
        )

        val reportId = UUID.randomUUID().toString()

        try {
            assertEquals("user", studentSession.role)
            assertFalse(studentSession.isAdmin)

            // Each photo run owns a new report, independent of previous runs.
            val report = ReportEntity(
                reportId,
                "OTHER",
                "TEST - Photo upload",
                "TEST ONLY - Evidence upload ($reportId). No actual incident.",
                null,
                "PENDING",
                System.currentTimeMillis(),
                null
            )
            val submittedId = CloudReportRepository.submitReport(
                report,
                studentSession.accessToken
            )
            assertEquals(reportId, submittedId)
            val testReport = checkNotNull(
                CloudReportRepository.getReportById(reportId, studentSession.accessToken)
            ) { "New photo test report could not be retrieved" }
            assertEquals(reportId, testReport.id)
            assertEquals(studentSession.userId, testReport.userId)
            assertEquals(report.category, testReport.category)
            assertEquals(report.location, testReport.location)
            assertEquals(report.description, testReport.description)
            assertEquals("PENDING", testReport.status)
            assertFalse(ReportPhotoRepository.hasReportPhoto(reportId, studentSession))

            // Upload evidence photo

            val storagePath =
                ReportPhotoRepository.uploadReportPhoto(
                    reportId = reportId,
                    photo = photo,
                    session = studentSession
                )

            assertEquals(
                "${studentSession.userId}/$reportId/evidence.jpg",
                storagePath
            )

            println("Evidence photo uploaded successfully")

            // Verify photo database registration

            val hasPhoto =
                ReportPhotoRepository.hasReportPhoto(
                    reportId,
                    studentSession
                )

            assertTrue(hasPhoto)

            // Verify registered storage path

            val registeredPath =
                ReportPhotoRepository.getPhotoPath(
                    reportId,
                    studentSession
                )

            assertEquals(
                storagePath,
                registeredPath
            )

            println("Photo registration verified")

            // Download evidence as student

            val studentPhoto = checkNotNull(
                ReportPhotoRepository.downloadReportPhoto(
                    reportId,
                    studentSession
                )
            ) {
                "Student could not retrieve evidence"
            }

            // Compare original and downloaded image

            assertTrue(
                "Student photo does not match original",
                photo.contentEquals(studentPhoto)
            )

            println("Student photo retrieval successful")

        } finally {

            AuthRepository.logout(
                studentSession.accessToken
            )
        }

        // Login as administrator

        val adminEmail = "admin01@example.com"

        val adminSession = AuthRepository.login(
            adminEmail,
            requestPassword(adminEmail)
        )

        try {

            assertTrue(adminSession.isAdmin)

            // Download evidence as administrator

            val adminPhoto = checkNotNull(
                ReportPhotoRepository.downloadReportPhoto(
                    reportId,
                    adminSession
                )
            ) {
                "Administrator could not retrieve evidence"
            }

            assertTrue(
                "Administrator photo does not match original",
                photo.contentEquals(adminPhoto)
            )

            println("Administrator photo retrieval successful")

            println("Evidence photo integration test passed!")

        } finally {

            AuthRepository.logout(
                adminSession.accessToken
            )
        }

        Unit
    }
}