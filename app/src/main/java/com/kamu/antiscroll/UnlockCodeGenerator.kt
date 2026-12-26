package com.kamu.antiscroll

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object UnlockCodeGenerator {
    private const val SECRET_KEY = "GANTI_DENGAN_SECRET_RAHASIA_KAMU"

    fun todayKey(): String {
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    }

    fun generate(requestId: String): String {
        val clean = requestId.trim().uppercase(Locale.US)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(SECRET_KEY.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val bytes = mac.doFinal(clean.toByteArray(Charsets.UTF_8))

        val num = ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)

        val code = (num.toLong() and 0xFFFFFFFFL) % 10000L
        return code.toString().padStart(4, '0')
    }
}
