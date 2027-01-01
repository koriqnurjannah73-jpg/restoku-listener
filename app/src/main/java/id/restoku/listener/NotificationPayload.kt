package id.restoku.listener

import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

object NotificationPayload {
    private val rupiahPattern =
        Regex("""(?i)(?:rp|idr)\s*[:.]?\s*([0-9][0-9.,]*)""")

    private val acceptedPackages = setOf<String>()

    private val providerKeywords = listOf(
        "shopeepay merchant",
        "shopee merchant",
        "shopee partner",
        "gopay merchant",
        "dana bisnis",
        "ovo merchant",
    )

    private val successKeywords = listOf(
        "diterima",
        "menerima pembayaran",
        "pembayaran masuk",
        "pembayaran berhasil",
        "transaksi berhasil",
        "received",
        "credited",
    )

    fun shouldForward(packageName: String, title: String, text: String): Boolean {
        val content = "$title $text".lowercase(Locale.ROOT)
        val knownPackage = packageName in acceptedPackages
        val knownProvider = providerKeywords.any(content::contains)
        val successfulPayment = successKeywords.any(content::contains)
        return (knownPackage || knownProvider) && successfulPayment
    }

    fun extractAmount(text: String): Int? {
        for (match in rupiahPattern.findAll(text)) {
            val raw = match.groupValues[1]
            val lastSeparator = maxOf(raw.lastIndexOf('.'), raw.lastIndexOf(','))
            val decimalDigits = raw.length - lastSeparator - 1
            val integerPart = if (lastSeparator >= 0 && decimalDigits in 1..2) {
                raw.substring(0, lastSeparator)
            } else {
                raw
            }
            val digits = integerPart.filter { it.isDigit() }
            val amount = digits.toLongOrNull()
            if (amount != null && amount in 1..Int.MAX_VALUE.toLong()) {
                return amount.toInt()
            }
        }
        return null
    }

    fun create(
        packageName: String,
        title: String,
        text: String,
        timestamp: Long,
        notificationKey: String,
    ): JSONObject {
        val amount = extractAmount("$title $text")
        val idSource = notificationKey.ifBlank { "$packageName:$timestamp:$title:$text" }
        val notificationId = MessageDigest.getInstance("SHA-256")
            .digest(idSource.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

        return JSONObject()
            .put("source", packageName)
            .put("title", title.take(300))
            .put("text", text.take(1500))
            .put("amount", amount ?: JSONObject.NULL)
            .put("timestamp", timestamp)
            .put("notif_id", notificationId)
    }
}
