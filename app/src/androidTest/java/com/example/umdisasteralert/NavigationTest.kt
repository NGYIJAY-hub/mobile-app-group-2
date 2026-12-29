package com.example.umdisasteralert

import android.view.View
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @Test
    fun opensAllSixModulesAndReturnsFromAdmin() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withText(R.string.dashboard_heading)).check(matches(isDisplayed()))
            onView(withId(R.id.headerLogos)).check(matches(isDisplayed()))
            scenario.onActivity { activity ->
                assertTrue(activity.findViewById<View>(R.id.dashboardRainfall).height > 0)
                assertTrue(activity.findViewById<View>(R.id.dashboardAqi).height > 0)
            }
            openModule(scenario, R.id.alertsFragment, R.string.alerts_heading)
            openModule(scenario, R.id.mapFragment, R.string.map_heading)
            openModule(scenario, R.id.reportFragment, R.string.reports_heading)
            openModule(scenario, R.id.safetyFragment, R.string.safety_heading)

            scenario.onActivity { activity ->
                val toolbar = activity.findViewById<Toolbar>(R.id.toolbar)
                assertTrue(toolbar.menu.performIdentifierAction(R.id.openAdmin, 0))
            }
            onView(withText(R.string.admin_heading)).check(matches(isDisplayed()))

            onView(withContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description))
                .perform(click())
            onView(withText(R.string.safety_heading)).check(matches(isDisplayed()))
            openModule(scenario, R.id.dashboardFragment, R.string.dashboard_heading)

            scenario.recreate()
            onView(withText(R.string.dashboard_heading)).check(matches(isDisplayed()))
        }
    }

    private fun openModule(scenario: ActivityScenario<MainActivity>, destination: Int, heading: Int) {
        // Invoke the navigation item's click listener on the main thread.
        // This avoids relying on the emulator's synthetic touch-event timing.
        scenario.onActivity { activity ->
            assertTrue(activity.findViewById<View>(destination).performClick())
        }
        onView(withText(heading)).check(matches(isDisplayed()))
    }
}
