package com.example.umdisasteralert

import java.util.Locale

internal object StudentRegistration {
    fun normalize(value: String) = value.trim().lowercase(Locale.ROOT)

    fun accepts(value: String): Boolean {
        val email = normalize(value)
        val local = email.substringBefore('@')
        return email.substringAfter('@', "") == "siswa.um.edu.my" &&
            local.length in 1..64 && local.first() != '.' && local.last() != '.' &&
            ".." !in local && local.matches(Regex("[a-z0-9._+-]+"))
    }

    fun passwordError(password: String, repeat: String): String? = when {
        password.length < 10 || password.isBlank() -> "Use at least 10 characters."
        password != repeat -> "Passwords do not match."
        else -> null
    }
}
