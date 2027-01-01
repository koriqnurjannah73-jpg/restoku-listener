package id.restoku.listener

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ListenerPreferences {
    const val DEFAULT_ENDPOINT =
        "http://192.168.8.3:8080/api/webhook-notif"

    private const val PREFS_NAME = "restoku_listener"
    private const val KEY_ENDPOINT = "endpoint"
    private const val LEGACY_DEFAULT_ENDPOINT =
        "http://192.168.1.10:8080/api/webhook-notif"
    private const val KEY_TOKEN = "token"
    private const val KEY_STATUS = "last_status"
    private const val KEY_QUEUE = "pending_notifications"
    private const val MAX_QUEUED_NOTIFICATIONS = 200
    private val queueLock = Any()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun endpoint(context: Context): String {
        val preferences = prefs(context)
        val savedEndpoint = preferences.getString(KEY_ENDPOINT, null)
        if (savedEndpoint == LEGACY_DEFAULT_ENDPOINT) {
            preferences.edit().putString(KEY_ENDPOINT, DEFAULT_ENDPOINT).apply()
            return DEFAULT_ENDPOINT
        }
        return savedEndpoint ?: DEFAULT_ENDPOINT
    }

    fun token(context: Context): String =
        prefs(context).getString(KEY_TOKEN, "") ?: ""

    fun saveSettings(context: Context, endpoint: String, token: String) {
        prefs(context).edit()
            .putString(KEY_ENDPOINT, endpoint)
            .putString(KEY_TOKEN, token)
            .apply()
    }

    fun lastStatus(context: Context): String =
        prefs(context).getString(KEY_STATUS, "Belum ada notifikasi terkirim.") ?: ""

    fun setStatus(context: Context, status: String) {
        prefs(context).edit().putString(KEY_STATUS, status.take(240)).apply()
    }

    fun enqueue(context: Context, payload: JSONObject): Boolean = synchronized(queueLock) {
        val preferences = prefs(context)
        val queue = JSONArray(preferences.getString(KEY_QUEUE, "[]"))
        val notificationId = payload.getString("notif_id")

        for (index in 0 until queue.length()) {
            if (queue.getJSONObject(index).optString("notif_id") == notificationId) {
                return@synchronized true
            }
        }
        if (queue.length() >= MAX_QUEUED_NOTIFICATIONS) {
            return@synchronized false
        }

        queue.put(payload)
        check(preferences.edit().putString(KEY_QUEUE, queue.toString()).commit()) {
            "Notifikasi belum dapat disimpan ke antrean lokal."
        }
        true
    }

    fun pending(context: Context): List<JSONObject> = synchronized(queueLock) {
        val queue = JSONArray(prefs(context).getString(KEY_QUEUE, "[]"))
        (0 until queue.length()).map { JSONObject(queue.getJSONObject(it).toString()) }
    }

    fun remove(context: Context, notificationId: String) = synchronized(queueLock) {
        val preferences = prefs(context)
        val queue = JSONArray(preferences.getString(KEY_QUEUE, "[]"))
        val remaining = JSONArray()
        for (index in 0 until queue.length()) {
            val item = queue.getJSONObject(index)
            if (item.optString("notif_id") != notificationId) {
                remaining.put(item)
            }
        }
        check(preferences.edit().putString(KEY_QUEUE, remaining.toString()).commit()) {
            "Notifikasi sudah terkirim tetapi antrean lokal gagal diperbarui."
        }
    }
}
