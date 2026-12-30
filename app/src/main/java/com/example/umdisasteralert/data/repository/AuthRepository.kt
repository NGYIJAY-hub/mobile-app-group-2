package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.data.remote.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AuthSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val role: String
) {
    val isAdmin: Boolean
        get() = role == "admin"
}

object AuthRepository {

    // Login using email and password

    suspend fun login(
        email: String,
        password: String
    ): AuthSession {

        require(email.isNotBlank()) {
            "Email cannot be empty"
        }

        require(password.isNotEmpty()) {
            "Password cannot be empty"
        }

        val requestBody = JSONObject()
            .put("email", email.trim())
            .put("password", password)

        val response = SupabaseClient.post(
            endpoint = "/auth/v1/token?grant_type=password",
            jsonBody = requestBody.toString()
        )

        val result = JSONObject(response)

        val user = result.getJSONObject("user")

        val userId = user.getString("id")
        val userEmail = user.getString("email")

        val accessToken =
            result.getString("access_token")

        val refreshToken =
            result.getString("refresh_token")

        val expiresIn =
            result.getLong("expires_in")

        val role = getUserRole(
            userId,
            accessToken
        )

        return AuthSession(
            userId = userId,
            email = userEmail,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresIn = expiresIn,
            role = role
        )
    }

    // Retrieve account role from database

    private suspend fun getUserRole(
        userId: String,
        accessToken: String
    ): String {

        val validId = UUID.fromString(userId)

        val response = SupabaseClient.get(
            endpoint = "/rest/v1/user_roles" +
                    "?select=role&user_id=eq.$validId",
            accessToken = accessToken
        )

        val roles = JSONArray(response)

        check(roles.length() == 1) {
            "User role could not be retrieved"
        }

        val role = roles
            .getJSONObject(0)
            .getString("role")

        check(role == "user" || role == "admin") {
            "Invalid account role"
        }

        return role
    }

    // Renew an existing authentication session

    suspend fun refreshSession(
        refreshToken: String,
        onTokenRefreshed: suspend (String) -> Unit = {}
    ): AuthSession {

        require(refreshToken.isNotBlank()) {
            "Refresh token cannot be empty"
        }

        val requestBody = JSONObject()
            .put("refresh_token", refreshToken)

        val response = SupabaseClient.post(
            endpoint = "/auth/v1/token?grant_type=refresh_token",
            jsonBody = requestBody.toString()
        )

        val result = JSONObject(response)

        val user = result.getJSONObject("user")

        val userId = user.getString("id")

        val email = user.getString("email")

        val newAccessToken =
            result.getString("access_token")

        val newRefreshToken =
            result.getString("refresh_token")
            onTokenRefreshed(newRefreshToken)

        val expiresIn =
            result.getLong("expires_in")

        val role = getUserRole(
            userId,
            newAccessToken
        )

        return AuthSession(
            userId = userId,
            email = email,
            accessToken = newAccessToken,
            refreshToken = newRefreshToken,
            expiresIn = expiresIn,
            role = role
        )
    }
    // Logout from the current session

    suspend fun logout(accessToken: String) {

        SupabaseClient.post(
            endpoint = "/auth/v1/logout?scope=local",
            jsonBody = "{}",
            accessToken = accessToken
        )
    }
}

