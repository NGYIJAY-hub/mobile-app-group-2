package com.example.umdisasteralert

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.umdisasteralert.data.local.ReportDatabase
import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.reports.ReportPhoto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LocalReportingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun roomReopensWithPhotoAndPreservesTheFirstReviewDecision() {
        val name = "reports-test-${UUID.randomUUID()}.db"
        val image = File.createTempFile("report-test", ".png", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(1600, 1000, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.BLUE)
            image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val photo = ReportPhoto.read(context.contentResolver, Uri.fromFile(image))
            val preview = BitmapFactory.decodeByteArray(photo, 0, photo.size)
            assertTrue(maxOf(preview.width, preview.height) <= 960)
            preview.recycle()

            val now = System.currentTimeMillis()
            val report = ReportEntity("one-report", "FLOODING", "DTC", "Water near entrance",
                photo, "PENDING", now, null)
            withTestDatabase(name) { db ->
                val dao = db.reports()
                assertTrue(dao.insert(report) > 0)
                assertEquals(-1L, dao.insert(report))
                assertEquals(1, dao.updateStatus(report.id, "PENDING", "VERIFIED", now + 1))
                assertEquals(0, dao.updateStatus(report.id, "PENDING", "REJECTED", now + 2))
            }
            withTestDatabase(name) { db ->
                val dao = db.reports()
                assertEquals("VERIFIED", dao.listReports().single().status)
                val saved = checkNotNull(dao.findReport(report.id))
                assertArrayEquals(photo, saved.photo)
                assertEquals(now + 1, checkNotNull(saved.reviewedAt))
                assertEquals(1, dao.updateStatus(report.id, "VERIFIED", "RESOLVED", now + 3))
                assertEquals("RESOLVED", dao.listReports().single().status)
            }
        } finally {
            context.deleteDatabase(name)
            image.delete()
        }
    }

    private fun withTestDatabase(name: String, test: (ReportDatabase) -> Unit) {
        val database = Room.databaseBuilder(context, ReportDatabase::class.java, name).build()
        try {
            test(database)
        } finally {
            database.close()
        }
    }

    @Test
    fun reportsCanPickACampusLocationSubmitAndSeeAnAdminDecision() {
        val marker = "Local test ${UUID.randomUUID()}"
        val database = ReportDatabase.getInstance(context)
        val dao = database.reports()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity -> activity.findViewById<View>(R.id.reportFragment).performClick() }
                awaitView(scenario, R.id.chooseReportLocationButton)
                scenario.onActivity { activity ->
                    activity.findViewById<EditText>(R.id.reportDescription).setText("Water near the entrance")
                    activity.findViewById<View>(R.id.chooseReportLocationButton).performClick()
                }
                awaitView(scenario, R.id.zoneDtc)
                scenario.onActivity { activity ->
                    activity.findViewById<View>(R.id.zoneDtc).performClick()
                    activity.findViewById<View>(R.id.mapUseReportLocation).performClick()
                }
                awaitView(scenario, R.id.reportLocation)
                scenario.onActivity { activity ->
                    val location = activity.findViewById<EditText>(R.id.reportLocation)
                    assertEquals(context.getString(R.string.zone_dtc), location.text.toString())
                    assertEquals("Water near the entrance", activity.findViewById<EditText>(R.id.reportDescription).text.toString())
                    location.setText(marker)
                    activity.findViewById<Spinner>(R.id.reportCategory).setSelection(1)
                    activity.findViewById<View>(R.id.reviewReportButton).performClick()
                }
                onView(withText(R.string.report_submit)).inRoot(isDialog()).perform(click())
                awaitCondition { dao.listReports().any { it.location == marker && it.status == "PENDING" } }
                scenario.onActivity { activity ->
                    val toolbar = activity.findViewById<Toolbar>(R.id.toolbar)
                    assertTrue(toolbar.menu.performIdentifierAction(R.id.openAdmin, 0))
                }
                val title = context.getString(R.string.report_list_title,
                    context.getString(R.string.report_category_flooding), marker)
                awaitReportRow(scenario, title)
                onView(withText(title)).perform(scrollTo(), click())
                onView(withText(R.string.admin_verify)).inRoot(isDialog()).perform(click())
                onView(withText(R.string.dialog_confirm)).inRoot(isDialog()).perform(click())
                awaitCondition { dao.listReports().any { it.location == marker && it.status == "VERIFIED" } }

                scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
                awaitReportRow(scenario, title, context.getString(R.string.status_verified))
            }
        } finally {
            database.openHelper.writableDatabase.delete("reports", "location = ?", arrayOf(marker))
        }
    }

    private fun awaitView(scenario: ActivityScenario<MainActivity>, id: Int) = awaitCondition {
        var present = false
        scenario.onActivity { present = it.findViewById<View>(id) != null }
        present
    }

    private fun awaitReportRow(scenario: ActivityScenario<MainActivity>, title: String, status: String = "") =
        awaitCondition {
            var present = false
            scenario.onActivity { activity ->
                val matches = arrayListOf<View>()
                activity.findViewById<View>(R.id.localReportsList)
                    ?.findViewsWithText(matches, title, View.FIND_VIEWS_WITH_TEXT)
                present = matches.any { item ->
                    item is TextView && item.text.toString() == title &&
                        (item.parent as View).findViewById<TextView>(R.id.localReportStatus).text.startsWith(status)
                }
            }
            present
        }

    private fun awaitCondition(isReady: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (!isReady()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Reporting workflow did not finish in time" }
            SystemClock.sleep(100)
        }
    }
}
