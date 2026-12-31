package com.example.umdisasteralert

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.umdisasteralert.data.remote.SupabaseClient
import com.example.umdisasteralert.data.remote.SupabaseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

class RegistrationActivity : AppCompatActivity() {
    private var busy = false
    private fun field(id: Int) = findViewById<EditText>(id)
    private fun label(id: Int) = findViewById<TextView>(id)
    private fun status(text: String) { label(R.id.regStatus).text = text }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registration)
        field(R.id.regEmail).setText(savedInstanceState?.getString("address"))
        field(R.id.regName).setText(savedInstanceState?.getString("name"))
        label(R.id.regBack).setOnClickListener { finish() }
        label(R.id.regSubmit).setOnClickListener { if (!busy) submit() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("address", field(R.id.regEmail).text.toString())
        outState.putString("name", field(R.id.regName).text.toString())
    }

    private fun submit() {
        val email = StudentRegistration.normalize(field(R.id.regEmail).text.toString())
        if (!StudentRegistration.accepts(email)) return status("Enter your @siswa.um.edu.my address.")
        val body = JSONObject().put("email", email)
        val name = field(R.id.regName).text.toString().trim()
        val faculty = findViewById<Spinner>(R.id.regFaculty)
        if (name.length !in 1..100) return status("Enter your full name (up to 100 characters).")
        if (faculty.selectedItemPosition <= 0) return status("Choose your faculty or centre.")
        val password = field(R.id.regPassword).text.toString()
        StudentRegistration.passwordError(password, field(R.id.regConfirm).text.toString())
            ?.let { return status(it) }
        body.put("password", password).put("data", JSONObject()
            .put("full_name", name).put("faculty", faculty.selectedItem.toString()))
        val controls = listOf(R.id.regSubmit, R.id.regEmail, R.id.regName,
            R.id.regFaculty, R.id.regPassword, R.id.regConfirm)
        busy = true
        controls.forEach { findViewById<View>(it).isEnabled = false }
        status("Creating account…")
        lifecycleScope.launch {
            try {
                val result = JSONObject(SupabaseClient.post("/auth/v1/signup", body.toString()))
                if (result.optString("access_token").isNotBlank() &&
                    result.optJSONObject("user")?.optString("email").equals(email, true)) {
                    Toast.makeText(this@RegistrationActivity,
                        "Account created. Sign in with your AwasUM password.", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    status("Sign-up did not return a session. Ask the team to check the demo settings.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SupabaseException) {
                status(when {
                    e.statusCode == 429 -> "Too many requests. Wait before trying again."
                    e.statusCode >= 500 -> "Service unavailable. Contact the project administrator."
                    else -> "Unable to create account. Check your details or sign in if you already have an account."
                })
            } catch (e: Exception) {
                status("Could not confirm the result. Check your connection before retrying.")
            } finally {
                busy = false
                controls.forEach { findViewById<View>(it).isEnabled = true }
            }
        }
    }
}
