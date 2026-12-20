package com.example.umdisasteralert.navigation

import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupWithNavController
import com.example.umdisasteralert.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView

object AppNavigation {
    fun connect(activity: AppCompatActivity) {
        val navHost = activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment)
            as NavHostFragment
        val navController = navHost.navController
        val toolbar = activity.findViewById<MaterialToolbar>(R.id.toolbar)
        val bottomNavigation = activity.findViewById<BottomNavigationView>(R.id.bottom_navigation)

        val configuration = AppBarConfiguration(
            setOf(
                R.id.dashboardFragment,
                R.id.alertsFragment,
                R.id.mapFragment,
                R.id.reportFragment,
                R.id.safetyFragment
            )
        )
        toolbar.setupWithNavController(navController, configuration)
        bottomNavigation.setupWithNavController(navController)

        // The admin destination previews the management UI while role verification is pending.
        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.openAdmin) {
                navController.navigate(R.id.adminFragment)
                true
            } else {
                false
            }
        }
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isAdmin = destination.id == R.id.adminFragment
            toolbar.setTitle(R.string.app_name)
            toolbar.subtitle = destination.label
            bottomNavigation.isVisible = !isAdmin
            toolbar.menu.findItem(R.id.openAdmin).isVisible = !isAdmin
        }
    }
}
