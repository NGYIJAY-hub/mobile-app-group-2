package com.example.umdisasteralert.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionManager(context: Context) {

    companion object {

        private const val KEY_ALIAS = "AwasUMSessionKey"

        private const val KEYSTORE = "AndroidKeyStore"

        private const val TRANSFORMATION =
            "AES/GCM/NoPadding"

        private const val IV_LENGTH = 12

        private val mutex = Mutex()
    }

    private val sessionFile = AtomicFile(
        File(
            context.applicationContext.noBackupFilesDir,
            "awasum_session.enc"
        )
    )

    // Retrieve or generate encryption key

    private fun getSecretKey(): SecretKey {

        val keyStore = KeyStore.getInstance(KEYSTORE)

        keyStore.load(null)

        val existingKey =
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey

        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE
        )

        val keySpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(
                KeyProperties.BLOCK_MODE_GCM
            )
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setKeySize(256)
            .build()

        keyGenerator.init(keySpec)

        return keyGenerator.generateKey()
    }

    // Save an encrypted refresh token

    suspend fun saveRefreshToken(
        refreshToken: String
    ) = withContext(Dispatchers.IO) {

        mutex.withLock {

            require(refreshToken.isNotBlank()) {
                "Refresh token cannot be empty"
            }

            val cipher = Cipher.getInstance(
                TRANSFORMATION
            )

            cipher.init(
                Cipher.ENCRYPT_MODE,
                getSecretKey()
            )

            val iv = cipher.iv

            check(iv.size == IV_LENGTH)

            val encryptedToken = cipher.doFinal(
                refreshToken.toByteArray(Charsets.UTF_8)
            )

            val output = sessionFile.startWrite()

            try {
                output.write(iv)
                output.write(encryptedToken)
                sessionFile.finishWrite(output)

            } catch (e: Exception) {
                sessionFile.failWrite(output)
                throw e
            }
        }
    }

    // Retrieve and decrypt the saved token

    suspend fun getRefreshToken(): String? =
        withContext(Dispatchers.IO) {

            mutex.withLock {

                val data = try {
                    sessionFile.readFully()

                } catch (e: FileNotFoundException) {
                    return@withLock null
                }

                check(data.size >= IV_LENGTH + 16) {
                    "Invalid session data"
                }

                val iv = data.copyOfRange(
                    0,
                    IV_LENGTH
                )

                val encryptedToken = data.copyOfRange(
                    IV_LENGTH,
                    data.size
                )

                val cipher = Cipher.getInstance(
                    TRANSFORMATION
                )

                cipher.init(
                    Cipher.DECRYPT_MODE,
                    getSecretKey(),
                    GCMParameterSpec(128, iv)
                )

                val decryptedToken =
                    cipher.doFinal(encryptedToken)

                String(decryptedToken, Charsets.UTF_8)
            }
        }

    // Remove saved session when logging out

    suspend fun clearSession() =
        withContext(Dispatchers.IO) {

            mutex.withLock {
                sessionFile.delete()
            }
        }
}