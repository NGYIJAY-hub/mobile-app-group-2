package com.example.umdisasteralert.navigation

import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.graphics.drawable.DrawerArrowDrawable
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.umdisasteralert.R
import com.google.android.material.bottomnavigation.BottomNavigationView

object AppNavigation {
    fun connect(activity: AppCompatActivity) {
        val navHost = activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment)
            as NavHostFragment
        val navController = navHost.navController
        val toolbar = activity.findViewById<Toolbar>(R.id.toolbar)
        val bottomNavigation = activity.findViewById<BottomNavigationView>(R.id.bottom_navigation)

        val upArrow = DrawerArrowDrawable(activity).apply {
            progress = 1f
            color = ContextCompat.getColor(activity, R.color.gold)
        }
        toolbar.setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description)
        toolbar.setNavigationOnClickListener { navController.navigateUp() }
        bottomNavigation.setupWithNavController(navController)

        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.openAdmin) {
                navController.navigate(R.id.adminFragment)
                true
            } else {
                false
            }
        }
        navController.addOnDestinationChangedListener { _, destination, arguments ->
            val isAdmin = destination.id == R.id.adminFragment
            val isLocationPicker = destination.id == R.id.mapFragment &&
                arguments?.getBoolean("pickReportLocation") == true
            toolbar.subtitle = destination.label
            val showUp = isAdmin || isLocationPicker
            toolbar.navigationIcon = if (showUp) upArrow else null
            bottomNavigation.isVisible = !showUp
            toolbar.menu.findItem(R.id.openAdmin).isVisible = !showUp
        }
    }
}
