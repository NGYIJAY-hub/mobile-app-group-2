package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.data.local.ReportEntity
import com.example.umdisasteralert.data.remote.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object CloudReportRepository {

    // Submit a new incident report to Supabase

    suspend fun submitReport(
        report: ReportEntity,
        accessToken: String
    ): String {

        require(accessToken.isNotBlank()) {
            "Authentication is required"
        }

        require(report.category.isNotBlank()) {
            "Report category cannot be empty"
        }

        require(report.location.isNotBlank()) {
            "Report location cannot be empty"
        }

        require(report.description.isNotBlank()) {
            "Report description cannot be empty"
        }

        val reportId = UUID.fromString(
            report.id
        ).toString()

        val requestBody = JSONObject()
            .put("id", reportId)
            .put("category", report.category)
            .put("location", report.location.trim())
            .put("description", report.description.trim())

        SupabaseClient.post(
            endpoint = "/rest/v1/reports",
            jsonBody = requestBody.toString(),
            accessToken = accessToken
        )

        return reportId
    }

    // Retrieve reports belonging to the current user

    suspend fun getMyReports(
        session: AuthSession
    ): List<CloudReport> {

        require(session.accessToken.isNotBlank()) {
            "Authentication is required"
        }

        val userId = UUID.fromString(
            session.userId
        ).toString()

        val response = SupabaseClient.get(

            endpoint = "/rest/v1/reports" +
                    "?select=id,user_id,category,location," +
                    "description,status,created_at,updated_at" +
                    "&user_id=eq.$userId" +
                    "&order=created_at.desc",

            accessToken = session.accessToken
        )

        return parseReports(response)
    }

    // Retrieve reports for administrator review

    suspend fun getAllReports(
        session: AuthSession
    ): List<CloudReport> {

        require(session.isAdmin) {
            "Administrator access required"
        }

        require(session.accessToken.isNotBlank()) {
            "Authentication is required"
        }

        val response = SupabaseClient.get(

            endpoint = "/rest/v1/reports" +
                    "?select=id,user_id,category,location," +
                    "description,status,created_at,updated_at" +
                    "&order=created_at.desc",

            accessToken = session.accessToken
        )

        return parseReports(response)
    }

    // Retrieve an individual report

    suspend fun getReportById(
        reportId: String,
        accessToken: String
    ): CloudReport? {

        require(accessToken.isNotBlank()) {
            "Authentication is required"
        }

        val validId = UUID.fromString(
            reportId
        ).toString()

        val response = SupabaseClient.get(

            endpoint = "/rest/v1/reports" +
                    "?select=id,user_id,category,location," +
                    "description,status,created_at,updated_at" +
                    "&id=eq.$validId" +
                    "&limit=1",

            accessToken = accessToken
        )

        return parseReports(response).firstOrNull()
    }

    // Convert Supabase JSON response into Kotlin objects

    private fun parseReports(
        response: String
    ): List<CloudReport> {

        val jsonArray = JSONArray(response)

        val reports = mutableListOf<CloudReport>()

        for (index in 0 until jsonArray.length()) {

            val item = jsonArray.getJSONObject(index)

            val report = CloudReport(

                id = item.getString("id"),

                userId = item.getString("user_id"),

                category = item.getString("category"),

                location = item.getString("location"),

                description = item.getString("description"),

                status = item.getString("status"),

                createdAt = item.getString("created_at"),

                updatedAt = if (item.isNull("updated_at")) {
                    null
                } else {
                    item.getString("updated_at")
                }
            )

            reports.add(report)
        }

        return reports
    }
}

// Represents an incident report stored in Supabase

data class CloudReport(

    val id: String,

    val userId: String,

    val category: String,

    val location: String,

    val description: String,

    val status: String,

    val createdAt: String,

    val updatedAt: String?
)