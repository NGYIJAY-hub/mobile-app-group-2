package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.data.remote.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

object ReportPhotoRepository {

    // Generate a unique storage path for each report

    private fun createStoragePath(
        userId: String,
        reportId: String
    ): String {

        val validUserId = UUID.fromString(userId)

        val validReportId = UUID.fromString(reportId)

        return "$validUserId/$validReportId/evidence.jpg"
    }

    // Upload an evidence photo and register it in Supabase

    suspend fun uploadReportPhoto(
        reportId: String,
        photo: ByteArray,
        session: AuthSession
    ): String {

        require(session.accessToken.isNotBlank()) {
            "Authentication is required"
        }

        require(photo.isNotEmpty()) {
            "Evidence photo cannot be empty"
        }

        val validReportId = UUID.fromString(
            reportId
        ).toString()

        // Retrieve the associated report

        val report = checkNotNull(
            CloudReportRepository.getReportById(
                validReportId,
                session.accessToken
            )
        ) {
            "Report could not be found"
        }

        // Verify report ownership

        require(report.userId == session.userId) {
            "You can only upload photos to your own reports"
        }

        // Only pending reports can receive evidence

        require(report.status == "PENDING") {
            "Evidence can only be uploaded to pending reports"
        }

        val storagePath = createStoragePath(
            session.userId,
            validReportId
        )

        // Check whether a photo is already registered

        val existingPath = getPhotoPath(
            validReportId,
            session
        )

        if (existingPath != null) {

            check(existingPath == storagePath) {
                "Unexpected evidence storage path"
            }

            val existingPhoto = SupabaseClient.downloadPhoto(
                existingPath,
                session.accessToken
            )

            check(existingPhoto.contentEquals(photo)) {
                "A different evidence photo already exists"
            }

            return existingPath
        }

        // Upload the JPEG to private storage

        try {

            SupabaseClient.uploadPhoto(
                storagePath = storagePath,
                photo = photo,
                accessToken = session.accessToken
            )

        } catch (uploadError: IOException) {

            // Recover if an earlier upload succeeded
            // but its database registration failed

            val existingPhoto = try {

                SupabaseClient.downloadPhoto(
                    storagePath,
                    session.accessToken
                )

            } catch (downloadError: IOException) {

                throw uploadError
            }

            if (!existingPhoto.contentEquals(photo)) {
                throw uploadError
            }
        }

        // Register the uploaded photo in report_photos

        val requestBody = JSONObject()
            .put("report_id", validReportId)
            .put("storage_path", storagePath)

        try {

            SupabaseClient.post(
                endpoint = "/rest/v1/report_photos",
                jsonBody = requestBody.toString(),
                accessToken = session.accessToken
            )

        } catch (registrationError: IOException) {

            // Check whether registration already succeeded

            val registeredPath = getPhotoPath(
                validReportId,
                session
            )

            if (registeredPath != storagePath) {
                throw registrationError
            }
        }

        return storagePath
    }

    // Retrieve the registered photo storage path

    suspend fun getPhotoPath(
        reportId: String,
        session: AuthSession
    ): String? {

        require(session.accessToken.isNotBlank()) {
            "Authentication is required"
        }

        val validReportId = UUID.fromString(
            reportId
        ).toString()

        val response = SupabaseClient.get(

            endpoint = "/rest/v1/report_photos" +
                    "?select=storage_path" +
                    "&report_id=eq.$validReportId" +
                    "&limit=1",

            accessToken = session.accessToken
        )

        val photos = JSONArray(response)

        if (photos.length() == 0) {
            return null
        }

        return photos
            .getJSONObject(0)
            .getString("storage_path")
    }

    // Retrieve an evidence photo for an authorised user

    suspend fun downloadReportPhoto(
        reportId: String,
        session: AuthSession
    ): ByteArray? {

        require(session.accessToken.isNotBlank()) {
            "Authentication is required"
        }

        val report = CloudReportRepository.getReportById(
            reportId,
            session.accessToken
        ) ?: return null

        require(
            session.isAdmin ||
                    report.userId == session.userId
        ) {
            "You cannot access this report photo"
        }

        val storagePath = getPhotoPath(
            reportId,
            session
        ) ?: return null

        val expectedPath = createStoragePath(
            report.userId,
            report.id
        )

        check(storagePath == expectedPath) {
            "Photo does not match the associated report"
        }

        return SupabaseClient.downloadPhoto(
            storagePath = storagePath,
            accessToken = session.accessToken
        )
    }

    // Check whether a report has registered evidence

    suspend fun hasReportPhoto(
        reportId: String,
        session: AuthSession
    ): Boolean {

        return getPhotoPath(
            reportId,
            session
        ) != null
    }
}