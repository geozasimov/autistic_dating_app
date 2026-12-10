package com.example.nasvoeyvolne

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RemoteProfile(
    val id: String, val name: String, val age: Int, val interests: String,
    val communication: String, val firstMeeting: String,
    val replyPace: String = "", val sensoryPreferences: String = "",
    val likedByMe: Boolean = false, val matched: Boolean = false
)

private fun JSONObject.toProfile() = RemoteProfile(
    getString("id"), getString("name"), getInt("age"), getString("interests"),
    getString("communication"), getString("firstMeeting"),
    optString("replyPace"), optString("sensoryPreferences"),
    optBoolean("likedByMe"), optBoolean("matched")
)

class ApiClient(private val baseUrl: String, private val code: String) {
    init { require(baseUrl.startsWith("https://") || baseUrl.startsWith("http://")) { "Адрес должен начинаться с https:// или http://" } }

    private fun call(method: String, path: String, data: JSONObject? = null): JSONObject {
        val connection = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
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
    fun updateMe(me: RemoteProfile): RemoteProfile = call("PUT", "/api/me", JSONObject()
        .put("name", me.name).put("age", me.age).put("interests", me.interests)
        .put("communication", me.communication).put("firstMeeting", me.firstMeeting)
        .put("replyPace", me.replyPace).put("sensoryPreferences", me.sensoryPreferences)
    ).getJSONObject("me").toProfile()
}
