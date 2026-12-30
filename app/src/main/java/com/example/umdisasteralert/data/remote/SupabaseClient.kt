package com.example.umdisasteralert.data.remote

import com.example.umdisasteralert.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

object SupabaseClient {

    private val baseUrl =
        BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    private val apiKey =
        BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    private val jsonType =
        "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    // Create an authenticated or public request

    private fun createRequest(
        endpoint: String,
        accessToken: String? = null
    ): Request.Builder {

        require(baseUrl.startsWith("https://")) {
            "Invalid Supabase URL"
        }

        require(apiKey.startsWith("sb_publishable_")) {
            "Invalid Supabase publishable key"
        }

        require(endpoint.startsWith("/") &&
                !endpoint.startsWith("//")) {
            "Invalid endpoint"
        }

        val request = Request.Builder()
            .url("$baseUrl$endpoint")
            .header("apikey", apiKey)
            .header("Accept", "application/json")

        if (!accessToken.isNullOrBlank()) {
            request.header(
                "Authorization",
                "Bearer $accessToken"
            )
        }

        return request
    }

    // Execute network requests safely

    private suspend fun execute(
        request: Request
    ): String = withContext(Dispatchers.IO) {

        client.newCall(request).execute().use { response ->

            val responseBody =
                response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw SupabaseException(response.code)
            }

            responseBody
        }
    }

    // Retrieve data

    suspend fun get(
        endpoint: String,
        accessToken: String? = null
    ): String {

        val request = createRequest(endpoint, accessToken)
            .get()
            .build()

        return execute(request)
    }

    // Insert data or perform authentication

    suspend fun post(
        endpoint: String,
        jsonBody: String,
        accessToken: String? = null
    ): String {

        val request = createRequest(endpoint, accessToken)
            .post(jsonBody.toRequestBody(jsonType))
            .build()

        return execute(request)
    }

    // Update existing data

    suspend fun patch(
        endpoint: String,
        jsonBody: String,
        accessToken: String
    ): String {

        val request = createRequest(endpoint, accessToken)
            .patch(jsonBody.toRequestBody(jsonType))
            .header("Prefer", "return=representation")
            .build()

        return execute(request)
    }

    // Delete existing data

    suspend fun delete(
        endpoint: String,
        accessToken: String
    ): String {

        val request = createRequest(endpoint, accessToken)
            .delete()
            .build()

        return execute(request)
    }
    // Maximum permitted evidence photo size (1 MB)

    private const val MAX_PHOTO_SIZE = 1024 * 1024

    // Validate the evidence photo storage path

    private fun validatePhotoPath(storagePath: String) {

        val parts = storagePath.split("/")

        require(parts.size == 3) {
            "Invalid photo storage path"
        }

        val userId = java.util.UUID.fromString(parts[0])
        val reportId = java.util.UUID.fromString(parts[1])

        require(
            storagePath == "$userId/$reportId/evidence.jpg"
        ) {
            "Invalid evidence photo path"
        }
    }

    // Upload a JPEG photo to Supabase Storage

    suspend fun uploadPhoto(
        storagePath: String,
        photo: ByteArray,
        accessToken: String
    ): String {

        require(accessToken.isNotBlank()) {
            "Authentication is required"
        }

        validatePhotoPath(storagePath)

        require(photo.isNotEmpty()) {
            "Photo cannot be empty"
        }

        require(photo.size <= MAX_PHOTO_SIZE) {
            "Photo exceeds the 1 MB size limit"
        }

        // Check JPEG file signature

        require(
            photo.size >= 3 &&
                    photo[0] == 0xFF.toByte() &&
                    photo[1] == 0xD8.toByte() &&
                    photo[2] == 0xFF.toByte()
        ) {
            "Only JPEG photos are supported"
        }

        val imageType = "image/jpeg".toMediaType()

        val request = createRequest(
            endpoint = "/storage/v1/object/report-photos/$storagePath",
            accessToken = accessToken
        )
            .header("x-upsert", "false")
            .post(photo.toRequestBody(imageType))
            .build()

        execute(request)

        return storagePath
    }

    // Download a photo from private Supabase Storage

    suspend fun downloadPhoto(
        storagePath: String,
        accessToken: String
    ): ByteArray = withContext(Dispatchers.IO) {

        require(accessToken.isNotBlank()) {
            "Authentication is required"
        }

        validatePhotoPath(storagePath)

        val request = createRequest(
            endpoint = "/storage/v1/object/authenticated/" +
                    "report-photos/$storagePath",
            accessToken = accessToken
        )
            .header("Accept", "image/jpeg")
            .get()
            .build()

        client.newCall(request).execute().use { response ->

            if (!response.isSuccessful) {
                throw SupabaseException(response.code)
            }

            val body = response.body
                ?: throw IOException("Photo response is empty")

            if (body.contentLength() > MAX_PHOTO_SIZE) {
                throw IOException("Photo exceeds size limit")
            }

            val source = body.source()

            if (source.request(MAX_PHOTO_SIZE.toLong() + 1)) {
                throw IOException("Photo exceeds size limit")
            }

            val photo = source.readByteArray()

            if (
                photo.size < 3 ||
                photo[0] != 0xFF.toByte() ||
                photo[1] != 0xD8.toByte() ||
                photo[2] != 0xFF.toByte()
            ) {
                throw IOException("Invalid JPEG photo")
            }

            photo
        }
    }
    // Test Supabase connectivity

    suspend fun testConnection(): Boolean {

        val response = get("/auth/v1/settings")

        return org.json.JSONObject(response)
            .has("external")
    }
}

class SupabaseException(
    val statusCode: Int
) : IOException("Supabase request failed (HTTP $statusCode)")