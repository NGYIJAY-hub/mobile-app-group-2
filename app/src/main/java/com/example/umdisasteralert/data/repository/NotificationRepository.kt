package com.example.umdisasteralert.data.repository

import com.example.umdisasteralert.data.remote.SupabaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class InboxNotice(
    val id: String, val title: String, val message: String,
    val createdAt: String, val read: Boolean
)

object NotificationRepository {
    private fun scope(session: AuthSession): String {
        require(session.accessToken.isNotBlank())
        return "/rest/v1/notifications?user_id=eq." + UUID.fromString(session.userId)
    }

    suspend fun history(session: AuthSession): List<InboxNotice> = withContext(Dispatchers.IO) {
        val base = scope(session) +
            "&select=id,title,message,created_at,is_read&order=created_at.desc,id.desc"
        val items = linkedMapOf<String, InboxNotice>()
        var offset = 0
        do {
            val page = JSONArray(SupabaseClient.get(
                "$base&limit=100&offset=$offset", session.accessToken
            ))
            val count = page.length()
            for (i in 0 until count) {
                val row = page.getJSONObject(i)
                val id = row.getString("id")
                items[id] = InboxNotice(id, row.getString("title"), row.getString("message"),
                    row.getString("created_at"), row.getBoolean("is_read"))
            }
            offset += count
        } while (count == 100)
        items.values.toList()
    }

    suspend fun markRead(session: AuthSession, id: String) {
        val endpoint = scope(session) + "&id=eq." + UUID.fromString(id) + "&select=id,is_read"
        val result = JSONArray(SupabaseClient.patch(endpoint,
            JSONObject().put("is_read", true).toString(), session.accessToken))
        check(result.length() == 1 && result.getJSONObject(0).getString("id") == id &&
            result.getJSONObject(0).getBoolean("is_read")) { "Read status was not confirmed" }
    }
}
