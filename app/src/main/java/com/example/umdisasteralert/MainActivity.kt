package com.example.umdisasteralert

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import com.example.umdisasteralert.data.repository.SessionRepository
import com.example.umdisasteralert.navigation.AppNavigation
import com.example.umdisasteralert.utils.DisasterAlertManager
import com.example.umdisasteralert.viewmodel.EnvironmentViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val environment: EnvironmentViewModel by viewModels()

    private lateinit var sessionRepository: SessionRepository

    private var isLoggingOut = false

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        // Prevent dashboard access without a session

        if (CurrentSession.session == null) {

            savePendingAlert(intent)
            redirectToLogin()
            return
        }

        sessionRepository = SessionRepository(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContentView(R.layout.activity_main)

        findViewById<ImageView>(
            R.id.headerFacultyLogo
        ).colorFilter = ColorMatrixColorFilter(
            floatArrayOf(
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, -3.2f, 0f, 816f
            )
        )

        val statusBar = findViewById<View>(
            R.id.status_bar_scrim
        )

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { v, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )

            val keyboard = insets.getInsets(
                WindowInsetsCompat.Type.ime()
            )

            if (statusBar.layoutParams.height != systemBars.top) {

                statusBar.updateLayoutParams {
                    height = systemBars.top
                }
            }

            v.setPadding(
                systemBars.left,
                0,
                systemBars.right,
                maxOf(systemBars.bottom, keyboard.bottom)
            )

            WindowInsetsCompat.CONSUMED
        }

        // Existing application navigation

        AppNavigation.connect(this)

        // Add logout option

        setupLogoutMenu()

        // Existing disaster notification functionality

        DisasterAlertManager.createNotificationChannel(this)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        val alertIntent = pendingAlert ?: intent
        pendingAlert = null

        checkIntentForDisasterPopup(alertIntent)

        lifecycleScope.launch {

            repeatOnLifecycle(Lifecycle.State.STARTED) {

                environment.state.collect { state ->

                    DisasterAlertManager.checkAndTriggerAlerts(
                        this@MainActivity,
                        state.hydrology.data
                    )
                }
            }
        }
    }

    // Verify session when returning to the dashboard

    override fun onResume() {

        super.onResume()

        if (!isFinishing &&
            CurrentSession.session == null &&
            !isLoggingOut
        ) {
            redirectToLogin()
        }
    }

    // Add logout to the three-dot menu

    private fun setupLogoutMenu() {

        val toolbar = findViewById<Toolbar>(R.id.toolbar)

        toolbar.menu.add(
            Menu.NONE,
            Menu.NONE,
            Menu.NONE,
            "Log out"
        ).setOnMenuItemClickListener {

            showLogoutConfirmation()
            true
        }
    }

    // Ask user before logging out

    private fun showLogoutConfirmation() {

        if (isLoggingOut) return

        AlertDialog.Builder(this)
            .setTitle("Log out")
            .setMessage(
                "Are you sure you want to log out of AwasUM?"
            )
            .setPositiveButton("Log out") { _, _ ->
                performLogout()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // Logout from Supabase and clear the saved session

    private fun performLogout() {

        if (isLoggingOut) return

        val session = CurrentSession.session

        if (session == null) {
            redirectToLogin()
            return
        }

        isLoggingOut = true

        lifecycleScope.launch {

            try {

                sessionRepository.logout(
                    session.accessToken
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Toast.makeText(
                    this@MainActivity,
                    "Could not confirm logout with the server.",
                    Toast.LENGTH_LONG
                ).show()
            }

            CurrentSession.clear()

            redirectToLogin()
        }
    }

    // Return to login and remove dashboard from history

    private fun redirectToLogin() {

        val loginIntent = Intent(
            this,
            LoginActivity::class.java
        ).apply {

            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        startActivity(loginIntent)
        finish()
    }

    // Handle incoming disaster notifications

    override fun onNewIntent(intent: Intent) {

        super.onNewIntent(intent)

        setIntent(intent)

        if (CurrentSession.session == null) {

            savePendingAlert(intent)
            redirectToLogin()
            return
        }

        checkIntentForDisasterPopup(intent)
    }

    private fun savePendingAlert(intent: Intent?) {

        if (intent?.getBooleanExtra(
                "disaster_popup",
                false
            ) == true
        ) {
            pendingAlert = Intent(intent)
        }
    }

    // Display emergency alert dialog

    private fun checkIntentForDisasterPopup(intent: Intent?) {

        if (intent == null ||
            !intent.getBooleanExtra("disaster_popup", false)
        ) return

        val type = intent.getStringExtra("disaster_type")
            ?: getString(R.string.nav_alerts)

        val location = intent.getStringExtra("disaster_location")
            ?: getString(R.string.app_name)

        val details = intent.getStringExtra("disaster_details")
            ?: ""

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment)
                as? NavHostFragment

        val navController = navHost?.navController

        window.decorView.post {

            if (!isFinishing && !isDestroyed) {

                DisasterAlertManager.showEmergencyDialog(
                    this,
                    type,
                    location,
                    details,
                    navController
                )
            }
        }
    }

    companion object {

        private var pendingAlert: Intent? = null
    }
}
