package com.example.umdisasteralert

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.umdisasteralert.data.remote.SupabaseException
import com.example.umdisasteralert.data.repository.AuthSession
import com.example.umdisasteralert.data.repository.SessionRepository
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

class LoginActivity : AppCompatActivity() {

    private lateinit var sessionRepository: SessionRepository

    private lateinit var emailLayout: TextInputLayout
    private lateinit var passwordLayout: TextInputLayout
    private lateinit var emailInput: TextInputEditText
    private lateinit var passwordInput: TextInputEditText
    private lateinit var loginButton: MaterialButton
    private lateinit var loginProgress: ProgressBar
    private lateinit var loginError: TextView

    private var isLoading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_login)

        sessionRepository = SessionRepository(applicationContext)

        initialiseViews()
        setupListeners()
        restoreSavedSession()
    }

    // Connect Kotlin to the XML components

    private fun initialiseViews() {

        emailLayout = findViewById(R.id.emailLayout)
        passwordLayout = findViewById(R.id.passwordLayout)

        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)

        loginButton = findViewById(R.id.loginButton)
        loginProgress = findViewById(R.id.loginProgress)
        loginError = findViewById(R.id.loginError)

        passwordInput.isSaveEnabled = false
    }

    // Handle button and keyboard actions

    private fun setupListeners() {

        findViewById<View>(R.id.createStudentAccount).setOnClickListener {
            if (!isLoading) startActivity(Intent(this, RegistrationActivity::class.java))
        }

        loginButton.setOnClickListener {
            performLogin()
        }

        passwordInput.setOnEditorActionListener { _, actionId, _ ->

            if (actionId == EditorInfo.IME_ACTION_DONE) {
                performLogin()
                true
            } else {
                false
            }
        }
    }

    // Restore a previously saved session

    private fun restoreSavedSession() {

        setLoading(true)

        lifecycleScope.launch {

            try {

                val session = sessionRepository.restoreSession()

                if (session != null) {
                    openDashboard(session)
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: SupabaseException) {

                showError(
                    "Unable to restore your session. Please sign in again."
                )

            } catch (e: IOException) {

                showError(
                    "Unable to connect. Please check your internet connection."
                )

            } catch (e: Exception) {

                showError(
                    "Could not restore your session. Please sign in again."
                )

            } finally {

                setLoading(false)
            }
        }
    }

    // Validate credentials and authenticate

    private fun performLogin() {

        if (isLoading) return

        clearErrors()

        val email = emailInput.text
            ?.toString()
            ?.trim()
            .orEmpty()

        val password = passwordInput.text
            ?.toString()
            .orEmpty()

        if (email.isBlank()) {

            emailLayout.error = "Please enter your email"
            emailInput.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            emailLayout.error = "Please enter a valid email"
            emailInput.requestFocus()
            return
        }

        if (password.isEmpty()) {

            passwordLayout.error = "Please enter your password"
            passwordInput.requestFocus()
            return
        }

        setLoading(true)

        lifecycleScope.launch {

            try {

                val session = sessionRepository.login(
                    email,
                    password
                )

                passwordInput.text?.clear()

                openDashboard(session)

            } catch (e: CancellationException) {
                throw e

            } catch (e: SupabaseException) {

                when (e.statusCode) {

                    400, 401 -> {
                        showError("Invalid email or password.")
                    }

                    403 -> {
                        showError("Access denied.")
                    }

                    429 -> {
                        showError(
                            "Too many attempts. Please try again later."
                        )
                    }

                    else -> {
                        showError(
                            "Login failed. Please try again."
                        )
                    }
                }

            } catch (e: IOException) {

                showError(
                    "Please check your internet connection."
                )

            } catch (e: Exception) {

                showError(
                    "Unable to sign in. Please try again."
                )

            } finally {

                setLoading(false)
            }
        }
    }

    // Display or hide loading indicator

    private fun setLoading(loading: Boolean) {

        isLoading = loading

        emailInput.isEnabled = !loading
        passwordInput.isEnabled = !loading
        findViewById<View>(R.id.createStudentAccount).isEnabled = !loading
        loginButton.isEnabled = !loading

        loginProgress.visibility =
            if (loading) View.VISIBLE else View.GONE
    }

    // Display authentication errors

    private fun showError(message: String) {

        loginError.text = message
        loginError.visibility = View.VISIBLE
    }

    // Remove previous errors

    private fun clearErrors() {

        emailLayout.error = null
        passwordLayout.error = null

        loginError.text = ""
        loginError.visibility = View.GONE
    }

    // Open the existing application dashboard

    private fun openDashboard(session: AuthSession) {

        if (isFinishing || isDestroyed) return

        CurrentSession.session = session

        val intent = Intent(
            this,
            MainActivity::class.java
        )

        startActivity(intent)
        finish()
    }
}

// Holds the authenticated session in memory

object CurrentSession {

    var session: AuthSession? = null
        internal set

    val isAdmin: Boolean
        get() = session?.isAdmin == true

    fun clear() {
        session = null
    }
}