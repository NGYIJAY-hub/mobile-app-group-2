package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.CurrentSession
import com.example.umdisasteralert.data.remote.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class CampusAnnouncement(
    val id: String, val title: String, val content: String,
    val priority: String, val published: Boolean, val expiry: String?
)

internal object AnnouncementRepository {
    private const val base = "/rest/v1/announcements"

    private fun token(session: AuthSession, admin: Boolean): String {
        check(CurrentSession.session === session && (!admin || session.isAdmin))
        return session.accessToken
    }

    private fun read(row: JSONObject) = CampusAnnouncement(
        row.getString("id"), row.getString("title"), row.getString("content"),
        row.getString("priority"), row.getBoolean("is_published"),
        if (row.isNull("expires_at")) null else row.getString("expires_at")
    )

    suspend fun list(session: AuthSession, managing: Boolean): List<CampusAnnouncement> {
        val filter = if (managing) "" else "&is_published=eq.true&or=(expires_at.is.null,expires_at.gt.now)"
        val path = "$base?select=id,title,content,priority,is_published,expires_at" +
            "&order=created_at.desc,id.desc$filter"
        val rows = JSONArray(SupabaseClient.get(path, token(session, managing)))
        return List(rows.length()) { read(rows.getJSONObject(it)) }
    }

    private fun item(id: String) = "$base?id=eq." + UUID.fromString(id)

    suspend fun save(session: AuthSession, entry: CampusAnnouncement, creating: Boolean) {
        val key = token(session, true)
        val body = JSONObject().put("title", entry.title).put("content", entry.content)
            .put("priority", entry.priority).put("is_published", entry.published)
            .put("expires_at", entry.expiry ?: JSONObject.NULL)
        if (creating) {
            SupabaseClient.post(base, body.toString(), key)
        } else {
            val rows = JSONArray(SupabaseClient.patch(item(entry.id), body.toString(), key))
            check(rows.length() == 1 && rows.getJSONObject(0).getString("id") == entry.id)
        }
    }

    suspend fun delete(session: AuthSession, id: String) {
        val path = item(id)
        SupabaseClient.delete(path, token(session, true))
        check(JSONArray(SupabaseClient.get("$path&select=id", token(session, true))).length() == 0)
    }
}
