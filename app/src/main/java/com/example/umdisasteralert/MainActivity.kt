package com.example.umdisasteralert

import android.content.Intent
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import com.example.umdisasteralert.navigation.AppNavigation
import com.example.umdisasteralert.utils.DisasterAlertManager
import com.example.umdisasteralert.viewmodel.EnvironmentViewModel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val environment: EnvironmentViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContentView(R.layout.activity_main)

        // Display the original faculty mark in reverse white over the navy bar.
        // Its white paper background becomes transparent without changing the artwork file.
        findViewById<ImageView>(R.id.headerFacultyLogo).colorFilter = ColorMatrixColorFilter(
            floatArrayOf(
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, 0f, 0f, 255f,
                0f, 0f, -3.2f, 0f, 816f
            )
        )
        val statusBar = findViewById<View>(R.id.status_bar_scrim)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            if (statusBar.layoutParams.height != systemBars.top) {
                statusBar.updateLayoutParams { height = systemBars.top }
            }
            v.setPadding(systemBars.left, 0, systemBars.right, maxOf(systemBars.bottom, keyboard.bottom))
            WindowInsetsCompat.CONSUMED
        }
        AppNavigation.connect(this)

        DisasterAlertManager.createNotificationChannel(this)
        checkIntentForDisasterPopup(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                environment.state.collect { state ->
                    DisasterAlertManager.checkAndTriggerAlerts(this@MainActivity, state.hydrology.data)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        checkIntentForDisasterPopup(intent)
    }

    private fun checkIntentForDisasterPopup(intent: Intent?) {
        if (intent == null || !intent.getBooleanExtra("disaster_popup", false)) return
        val type = intent.getStringExtra("disaster_type") ?: getString(R.string.nav_alerts)
        val location = intent.getStringExtra("disaster_location") ?: getString(R.string.app_name)
        val details = intent.getStringExtra("disaster_details") ?: ""

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
        val navController = navHost?.navController

        window.decorView.post {
            DisasterAlertManager.showEmergencyDialog(this, type, location, details, navController)
        }
    }
}
