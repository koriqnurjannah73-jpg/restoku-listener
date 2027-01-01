package id.restoku.listener

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.MalformedURLException
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var endpointInput: EditText
    private lateinit var tokenInput: EditText
    private lateinit var accessStatus: TextView
    private lateinit var logStatus: TextView
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private val refreshStatus = object : Runnable {
        override fun run() {
            accessStatus.text = if (hasNotificationAccess()) {
                getString(R.string.notification_access_enabled)
            } else {
                getString(R.string.notification_access_disabled)
            }
            logStatus.text = ListenerPreferences.lastStatus(this@MainActivity)
            handler.postDelayed(this, 2_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        endpointInput = findViewById(R.id.endpoint_input)
        tokenInput = findViewById(R.id.token_input)
        accessStatus = findViewById(R.id.access_status)
        logStatus = findViewById(R.id.log_status)

        endpointInput.setText(ListenerPreferences.endpoint(this))
        tokenInput.setText(ListenerPreferences.token(this))
        tokenInput.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

        findViewById<Button>(R.id.save_button).setOnClickListener { saveSettings() }
        findViewById<Button>(R.id.permission_button).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.test_button).setOnClickListener { testConnection() }
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(refreshStatus)
        handler.post(refreshStatus)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshStatus)
        super.onPause()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun saveSettings() {
        val endpoint = endpointInput.text.toString().trim()
        try {
            validateEndpoint(endpoint)
        } catch (exception: IllegalArgumentException) {
            logStatus.text = exception.message
            return
        }
        ListenerPreferences.saveSettings(this, endpoint, tokenInput.text.toString().trim())
        ListenerPreferences.setStatus(this, "Pengaturan tersimpan.")
        logStatus.text = ListenerPreferences.lastStatus(this)
    }

    private fun testConnection() {
        val endpoint = endpointInput.text.toString().trim()
        val token = tokenInput.text.toString().trim()
        try {
            validateEndpoint(endpoint)
        } catch (exception: IllegalArgumentException) {
            logStatus.text = exception.message
            return
        }

        findViewById<Button>(R.id.test_button).isEnabled = false
        logStatus.text = getString(R.string.testing_connection)
        val testPayload = JSONObject()
            .put("test", true)
            .put("source", packageName)
            .put("timestamp", System.currentTimeMillis())

        executor.execute {
            val message = try {
                val response = RestoKuHttp.post(endpoint, token, testPayload)
                if (response.statusCode !in 200..299) {
                    "Tes gagal: HTTP ${response.statusCode}."
                } else {
                    val body = JSONObject(response.responseBody)
                    if (body.optBoolean("ok") && body.optBoolean("test")) {
                        "Koneksi berhasil. Tes ini tidak mengubah status pesanan."
                    } else {
                        "Server menerima permintaan tes tetapi responsnya tidak dikenali."
                    }
                }
            } catch (exception: IOException) {
                "Tidak dapat terhubung ke server RestoKu: ${exception.message}"
            } catch (exception: JSONException) {
                "Respons tes dari server bukan JSON yang valid."
            } catch (exception: IllegalArgumentException) {
                "Alamat endpoint tidak valid: ${exception.message}"
            }

            runOnUiThread {
                ListenerPreferences.setStatus(this, message)
                logStatus.text = message
                findViewById<Button>(R.id.test_button).isEnabled = true
            }
        }
    }

    private fun validateEndpoint(endpoint: String) {
        val url = try {
            URL(endpoint)
        } catch (exception: MalformedURLException) {
            throw IllegalArgumentException("Alamat endpoint tidak valid.")
        }
        if ((url.protocol != "http" && url.protocol != "https") ||
            url.host.isBlank() || url.userInfo != null
        ) {
            throw IllegalArgumentException("Gunakan URL HTTP/HTTPS yang valid.")
        }
    }

    private fun hasNotificationAccess(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners",
        ).orEmpty()
        val component = ComponentName(this, RestoKuNotificationListener::class.java).flattenToString()
        return enabledListeners.split(':').contains(component)
    }
}
