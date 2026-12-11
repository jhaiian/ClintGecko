package com.jhaiian.clint.util

import android.util.Base64
import java.net.URLDecoder

class DataUri private constructor(val mimeType: String?, val isBase64: Boolean, val payload: String) {

    fun bytes(): ByteArray? = if (isBase64) {
        try { Base64.decode(payload, Base64.DEFAULT) } catch (_: Exception) { null }
    } else {
        try {
            URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
        } catch (_: Exception) {
            payload.toByteArray(Charsets.UTF_8)
        }
    }

    companion object {
        fun parse(uri: String): DataUri? {
            if (!uri.startsWith("data:", ignoreCase = true)) return null
            val comma = uri.indexOf(',')
            if (comma < 0) return null
            val params = uri.substring(5, comma).split(';')
            return DataUri(
                mimeType = params.first().trim().lowercase().ifEmpty { null },
                isBase64 = params.drop(1).any { it.trim().equals("base64", ignoreCase = true) },
                payload = uri.substring(comma + 1),
            )
        }
    }
}
