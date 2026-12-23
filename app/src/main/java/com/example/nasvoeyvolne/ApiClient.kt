package com.example.nasvoeyvolne

import org.json.JSONObject
import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL

data class RemoteProfile(
    val id: String, val name: String, val age: Int, val interests: String,
    val communication: String, val firstMeeting: String,
    val replyPace: String = "", val sensoryPreferences: String = "",
    val likedByMe: Boolean = false, val matched: Boolean = false, val purpose: String = "",
    val passport: Map<String, String> = emptyMap(), val showPassport: Boolean = false,
    val topic: String = "", val story: String = "", val battery: String = "", val paused: Boolean = false
)

data class ChatMessage(
    val id: Long, val senderId: String, val recipientId: String,
    val text: String, val createdAt: String, val read: Boolean, val hasPhoto: Boolean = false
)

data class ChatPreview(val profile: RemoteProfile, val lastMessage: ChatMessage?, val unreadCount: Int)

private fun JSONObject.toMessage() = ChatMessage(
    getLong("id"), getString("senderId"), getString("recipientId"),
    getString("text"), getString("createdAt"), getBoolean("read"), optBoolean("hasPhoto")
)

private fun JSONObject.toProfile() = RemoteProfile(
    getString("id"), getString("name"), getInt("age"), getString("interests"),
    getString("communication"), getString("firstMeeting"),
    optString("replyPace"), optString("sensoryPreferences"),
    optBoolean("likedByMe"), optBoolean("matched"), optString("purpose"),
    optJSONObject("passport")?.let { obj -> obj.keys().asSequence().associateWith { obj.getString(it) } } ?: emptyMap(),
    optBoolean("showPassport"), optString("topic"), optString("story"), optString("battery"), optBoolean("paused")
)

class ApiClient(private val baseUrl: String, private val code: String) {
    init { require(baseUrl.startsWith("https://") || baseUrl.startsWith("http://")) { "Адрес должен начинаться с https:// или http://" } }

    private fun call(method: String, path: String, data: JSONObject? = null): JSONObject {
        val connection = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        val sendingPhoto = method == "POST" && (path == "/api/me/photo" ||
            (path.startsWith("/api/chats/") && data?.has("photo") == true))
        connection.connectTimeout = if (sendingPhoto) 20_000 else 8_000
        connection.readTimeout = if (sendingPhoto) 60_000 else 8_000
        connection.setRequestProperty("Accept", "application/json")
        if (path != "/api/session") connection.setRequestProperty("Authorization", "Bearer $code")
        if (data != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
        }
        try {
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val result = JSONObject(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            if (connection.responseCode !in 200..299) throw IllegalStateException(result.optString("error", "Ошибка сервера"))
            return result
        } finally { connection.disconnect() }
    }

    fun login(): RemoteProfile = call("POST", "/api/session", JSONObject().put("code", code)).getJSONObject("me").toProfile()
    fun profiles(): List<RemoteProfile> {
        val items = call("GET", "/api/profiles").getJSONArray("profiles")
        return (0 until items.length()).map { items.getJSONObject(it).toProfile() }
    }
    fun like(id: String, enabled: Boolean): RemoteProfile =
        call(if (enabled) "POST" else "DELETE", "/api/likes/$id").getJSONObject("profile").toProfile()
    fun chats(): List<ChatPreview> {
        val items = call("GET", "/api/chats").getJSONArray("chats")
        return (0 until items.length()).map {
            val item = items.getJSONObject(it)
            ChatPreview(item.getJSONObject("profile").toProfile(),
                item.optJSONObject("lastMessage")?.toMessage(), item.getInt("unreadCount"))
        }
    }
    fun messages(peerId: String, before: Long? = null): List<ChatMessage> {
        val items = call("GET", "/api/chats/$peerId" + (before?.let { "?before=$it" } ?: "")).getJSONArray("messages")
        return (0 until items.length()).map { items.getJSONObject(it).toMessage() }
    }
    fun sendMessage(peerId: String, text: String): ChatMessage =
        call("POST", "/api/chats/$peerId", JSONObject().put("text", text))
            .getJSONObject("message").toMessage()
    fun sendPhoto(peerId: String, jpeg: ByteArray): ChatMessage =
        call("POST", "/api/chats/$peerId", JSONObject().put("photo", Base64.encodeToString(jpeg, Base64.NO_WRAP)))
            .getJSONObject("message").toMessage()
    fun markRead(peerId: String, ids: List<Long>, share: Boolean) {
        call("POST", "/api/chats/$peerId/read", JSONObject().put("share", share).put("ids", org.json.JSONArray(ids)))
    }
    fun updateDetails(data: JSONObject) = call("PUT", "/api/me/details", data).getJSONObject("me").toProfile()
    fun deleteAccount() { call("DELETE", "/api/me") }
    fun block(id: String, value: Boolean) { call(if (value) "POST" else "DELETE", "/api/blocks/$id") }
    fun blocks(): Map<String, String> {
        val names = call("GET", "/api/blocks").getJSONObject("names")
        return names.keys().asSequence().associateWith { names.getString(it) }
    }
    fun deletePhoto() { call("DELETE", "/api/me/photo") }
    fun uploadPhoto(jpeg: ByteArray) {
        call("POST", "/api/me/photo", JSONObject().put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)))
    }
    fun photo(id: String) = download("/api/photos/$id")
    fun attachment(id: Long) = download("/api/attachments/$id")
    private fun download(path: String): ByteArray? {
        val connection = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Authorization", "Bearer $code")
        try {
            if (connection.responseCode == 404) return null
            if (connection.responseCode !in 200..299) throw IllegalStateException("Не удалось загрузить фото")
            return connection.inputStream.use { it.readBytes() }
        } finally { connection.disconnect() }
    }
    fun updateMe(me: RemoteProfile): RemoteProfile = call("PUT", "/api/me", JSONObject()
        .put("purpose", me.purpose).put("name", me.name).put("age", me.age).put("interests", me.interests)
        .put("communication", me.communication).put("firstMeeting", me.firstMeeting)
        .put("replyPace", me.replyPace).put("sensoryPreferences", me.sensoryPreferences)
    ).getJSONObject("me").toProfile()
}
