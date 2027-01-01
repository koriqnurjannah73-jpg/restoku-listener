package id.restoku.listener

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

class RestoKuNotificationListener : NotificationListenerService() {
    private val executor = ScheduledThreadPoolExecutor(1)
    private var retryTaskScheduled = false

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (retryTaskScheduled) return
        retryTaskScheduled = true
        executor.scheduleWithFixedDelay(
            {
                try {
                    drainQueue()
                } catch (exception: JSONException) {
                    ListenerPreferences.setStatus(this, "Data antrean lokal rusak: ${exception.message}")
                } catch (exception: IllegalStateException) {
                    ListenerPreferences.setStatus(this, exception.message ?: "Antrean lokal gagal diperbarui.")
                }
            },
            0,
            30,
            TimeUnit.SECONDS,
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = listOf(
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
        ).filterNot { it.isNullOrBlank() }.distinct().joinToString(" ")

        if (!NotificationPayload.shouldForward(sbn.packageName, title, text)) return

        val payload = NotificationPayload.create(
            packageName = sbn.packageName,
            title = title,
            text = text,
            timestamp = sbn.postTime,
            notificationKey = sbn.key,
        )
        executor.execute {
            try {
                if (!ListenerPreferences.enqueue(this, payload)) {
                    ListenerPreferences.setStatus(this, "Antrean offline penuh; notifikasi baru tidak dapat disimpan.")
                    return@execute
                }
                drainQueue()
            } catch (exception: JSONException) {
                ListenerPreferences.setStatus(this, "Notifikasi gagal disimpan: ${exception.message}")
            } catch (exception: IllegalStateException) {
                ListenerPreferences.setStatus(this, exception.message ?: "Notifikasi gagal disimpan.")
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun drainQueue() {
        val endpoint = ListenerPreferences.endpoint(this)
        val token = ListenerPreferences.token(this)
        for (payload in ListenerPreferences.pending(this)) {
            val notificationId = payload.getString("notif_id")
            val result = try {
                RestoKuHttp.post(endpoint, token, payload)
            } catch (exception: IOException) {
                ListenerPreferences.setStatus(this, "Offline; notifikasi disimpan untuk dicoba lagi.")
                return
            } catch (exception: IllegalArgumentException) {
                ListenerPreferences.setStatus(this, "Pengaturan endpoint tidak valid: ${exception.message}")
                return
            }

            if (result.statusCode !in 200..299) {
                ListenerPreferences.setStatus(
                    this,
                    "Server merespons ${result.statusCode}; notifikasi akan dicoba lagi.",
                )
                return
            }

            val response = try {
                JSONObject(result.responseBody)
            } catch (exception: JSONException) {
                ListenerPreferences.setStatus(this, "Respons server bukan JSON; notifikasi akan dicoba lagi.")
                return
            }
            ListenerPreferences.remove(this, notificationId)

            val amount = if (payload.isNull("amount")) null else payload.optInt("amount")
            val serverReason = response.optString("reason").ifBlank {
                response.optString("error")
            }
            val status = if (response.optBoolean("ok")) {
                val amountText = amount?.let { "Rp${"%,d".format(it).replace(',', '.')}" } ?: "nominal tidak terbaca"
                "Terkirim: $amountText"
            } else {
                "Terkirim; server: ${serverReason.ifBlank { "tidak ada pesanan cocok" }}"
            }
            ListenerPreferences.setStatus(this, status)
        }
    }
}
