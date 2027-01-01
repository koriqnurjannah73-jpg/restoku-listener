package id.restoku.listener

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class HttpResult(val statusCode: Int, val responseBody: String)

object RestoKuHttp {
    fun post(endpoint: String, token: String, payload: JSONObject): HttpResult {
        val url = URL(endpoint)
        require(url.protocol == "http" || url.protocol == "https") {
            "Endpoint harus menggunakan HTTP atau HTTPS."
        }
        require(url.host.isNotBlank() && url.userInfo == null) {
            "URL endpoint tidak valid."
        }

        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        val connection = url.openConnection() as? HttpURLConnection
            ?: throw IOException("Koneksi HTTP tidak tersedia.")
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (token.isNotBlank()) {
                connection.setRequestProperty("X-Restoku-Token", token)
            }
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return HttpResult(statusCode, responseBody)
        } finally {
            connection.disconnect()
        }
    }
}
