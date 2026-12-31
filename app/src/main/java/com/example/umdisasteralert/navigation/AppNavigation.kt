package com.example.umdisasteralert.navigation

import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.graphics.drawable.DrawerArrowDrawable
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.umdisasteralert.CurrentSession
import com.example.umdisasteralert.R
import com.google.android.material.bottomnavigation.BottomNavigationView

object AppNavigation {

    fun connect(activity: AppCompatActivity) {

        val navHost = activity.supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment)
                as NavHostFragment

        val navController = navHost.navController

        val toolbar = activity.findViewById<Toolbar>(
            R.id.toolbar
        )

        val bottomNavigation =
            activity.findViewById<BottomNavigationView>(
                R.id.bottom_navigation
            )

        val upArrow = DrawerArrowDrawable(activity).apply {

            progress = 1f

            color = ContextCompat.getColor(
                activity,
                R.color.gold
            )
        }

        toolbar.setNavigationContentDescription(
            androidx.appcompat.R.string.abc_action_bar_up_description
        )

        toolbar.setNavigationOnClickListener {
            navController.navigateUp()
        }

        bottomNavigation.setupWithNavController(navController)

        // Restrict administrator menu access

        toolbar.setOnMenuItemClickListener { item ->

            if (item.itemId == R.id.openAdmin) {

                if (CurrentSession.isAdmin) {

                    navController.navigate(
                        R.id.adminFragment
                    )

                } else {

                    Toast.makeText(
                        activity,
                        "Administrator access required.",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                true

            } else {

                false
            }
        }

        // Update navigation according to the user's role

        navController.addOnDestinationChangedListener {
                controller, destination, arguments ->

            val isAdminScreen =
                destination.id == R.id.adminFragment

            val isLocationPicker =
                destination.id == R.id.mapFragment &&
                        arguments?.getBoolean(
                            "pickReportLocation"
                        ) == true

            // Prevent unauthorised admin navigation

            if (isAdminScreen && !CurrentSession.isAdmin) {

                Toast.makeText(
                    activity,
                    "Access denied.",
                    Toast.LENGTH_SHORT
                ).show()

                if (!controller.popBackStack()) {
                    activity.finish()
                }

            } else {

                toolbar.subtitle = destination.label

                val showUp =
                    isAdminScreen || isLocationPicker

                toolbar.navigationIcon =
                    if (showUp) upArrow else null

                bottomNavigation.isVisible = !showUp

                // Only administrators can see the admin menu

                toolbar.menu.findItem(
                    R.id.openAdmin
                )?.isVisible =
                    CurrentSession.isAdmin && !showUp
            }
        }
    }
}