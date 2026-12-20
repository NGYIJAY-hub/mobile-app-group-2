package com.example.umdisasteralert

import android.content.Context
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.CompoundButton
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputEditText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiPreviewTest {
    @Test
    fun selectedCampusZonePrefillsReportAndKeywordSuggestionCanBeReviewed() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.mapFragment).performClick()
            }
            onView(withText(R.string.map_heading)).check(matches(isDisplayed()))
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.zoneDtc).performClick()
                activity.findViewById<View>(R.id.filterFlood).performClick()
                assertEquals(activity.getString(R.string.zone_dtc),
                    activity.findViewById<TextView>(R.id.selectedZone).text.toString())
                assertEquals(activity.getString(R.string.filter_flood),
                    activity.findViewById<TextView>(R.id.selectedHazards).text.toString())
                activity.findViewById<View>(R.id.mapReportButton).performClick()
            }
            onView(withText(R.string.reports_heading)).check(matches(isDisplayed()))
            onView(withId(R.id.reportLocation)).check(matches(withText(R.string.zone_dtc)))

            scenario.onActivity { activity ->
                activity.findViewById<TextInputEditText>(R.id.reportDescription)
                    .setText("Flooding near the road")
                activity.findViewById<View>(R.id.suggestCategoryButton).performClick()
                assertEquals(activity.getString(R.string.report_category_flooding),
                    activity.findViewById<AutoCompleteTextView>(R.id.reportCategory).text.toString())
                activity.findViewById<View>(R.id.reviewReportButton).performClick()
            }
            onView(withText(R.string.report_preview_title))
                .inRoot(isDialog())
                .check(matches(isDisplayed()))
        }
    }

    @Test
    fun alertPreferencesSaveLocallyAndAdminActionsRequireAccess() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.alertsFragment).performClick()
            }
            onView(withText(R.string.alerts_heading)).check(matches(isDisplayed()))
            scenario.onActivity { activity ->
                val switch = activity.findViewById<CompoundButton>(R.id.prefFlood)
                val original = switch.isChecked
                val preferences = activity.getSharedPreferences("alert_preferences", Context.MODE_PRIVATE)
                switch.performClick()
                try {
                    assertEquals(!original, preferences.getBoolean("flooding", original))
                } finally {
                    switch.performClick()
                }
                val toolbar = activity.findViewById<MaterialToolbar>(R.id.toolbar)
                assertTrue(toolbar.menu.performIdentifierAction(R.id.openAdmin, 0))
            }
            onView(withText(R.string.admin_heading)).check(matches(isDisplayed()))
            scenario.onActivity { activity ->
                assertFalse(activity.findViewById<View>(R.id.adminVerify).isEnabled)
                assertFalse(activity.findViewById<View>(R.id.adminReject).isEnabled)
                assertFalse(activity.findViewById<View>(R.id.adminAnnouncement).isEnabled)
            }
        }
    }
}
