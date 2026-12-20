package com.example.umdisasteralert

import android.os.Bundle
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.view.View
import android.widget.ImageView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import com.example.umdisasteralert.navigation.AppNavigation

class MainActivity : AppCompatActivity() {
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
    }
}
