package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.CurrentSession
import com.example.umdisasteralert.data.remote.SupabaseClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class CampusGuide(
    val id: String, val title: String, val content: String,
    val category: String, val published: Boolean, val source: String?
)

internal object SafetyGuideRepository {
    private const val base = "/rest/v1/safety_guides"

    private fun token(session: AuthSession, admin: Boolean): String {
        check(CurrentSession.session === session && (!admin || session.isAdmin))
        return session.accessToken
    }

    private fun read(row: JSONObject) = CampusGuide(
        row.getString("id"), row.getString("title"), row.getString("content"),
        row.getString("category"), row.getBoolean("is_published"),
        if (row.isNull("source_url")) null else row.getString("source_url")
    )

    suspend fun list(session: AuthSession, managing: Boolean): List<CampusGuide> {
        val filter = if (managing) "" else "&is_published=eq.true"
        val path = "$base?select=id,title,content,category,is_published,source_url" +
            "&order=updated_at.desc,id.desc$filter"
        val rows = JSONArray(SupabaseClient.get(path, token(session, managing)))
        return List(rows.length()) { read(rows.getJSONObject(it)) }.filter { managing || it.published }
    }

    private fun item(id: String) = "$base?id=eq." + UUID.fromString(id)

    suspend fun save(session: AuthSession, entry: CampusGuide, creating: Boolean) {
        val key = token(session, true)
        val body = JSONObject().put("title", entry.title).put("content", entry.content)
            .put("category", entry.category).put("is_published", entry.published)
            .put("source_url", entry.source ?: JSONObject.NULL)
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
