package com.example.umdisasteralert.data.repository

import android.content.Context
import com.example.umdisasteralert.data.local.SessionManager
import com.example.umdisasteralert.data.remote.SupabaseException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SessionRepository(context: Context) {

    private val sessionManager = SessionManager(context)

    companion object {
        private val sessionMutex = Mutex()
    }

    // Login and securely save the session

    suspend fun login(
        email: String,
        password: String
    ): AuthSession = sessionMutex.withLock {

        val session = AuthRepository.login(
            email,
            password
        )

        sessionManager.saveRefreshToken(
            session.refreshToken
        )

        session
    }

    // Restore a previously saved session

    suspend fun restoreSession(): AuthSession? =
        sessionMutex.withLock {

            val savedToken =
                sessionManager.getRefreshToken()
                    ?: return@withLock null

            var tokenReplaced = false

            try {

                AuthRepository.refreshSession(
                    refreshToken = savedToken,
                    onTokenRefreshed = { newToken ->

                        sessionManager.saveRefreshToken(
                            newToken
                        )

                        tokenReplaced = true
                    }
                )

            } catch (e: SupabaseException) {

                if (!tokenReplaced &&
                    e.statusCode == 400
                ) {
                    sessionManager.clearSession()
                    null
                } else {
                    throw e
                }
            }
        }

    // Check whether a saved token exists

    suspend fun hasSavedSession(): Boolean =
        sessionMutex.withLock {

            !sessionManager
                .getRefreshToken()
                .isNullOrBlank()
        }

    // Logout and clear local session

    suspend fun logout(
        accessToken: String
    ) = sessionMutex.withLock {

        try {

            AuthRepository.logout(accessToken)

        } finally {

            sessionManager.clearSession()
        }
    }
}