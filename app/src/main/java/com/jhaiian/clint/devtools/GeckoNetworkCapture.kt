package com.jhaiian.clint.devtools

import org.json.JSONArray
import org.json.JSONObject

object GeckoNetworkCapture {
    fun parse(msg: JSONObject, id: Long): NetworkEntry? {
        val url = msg.optString("u")
        if (url.isEmpty()) return null
        return NetworkEntry(
            id = id,
            method = msg.optString("mt", "GET"),
            url = url,
            type = msg.optString("t", "other"),
            status = msg.optInt("st"),
            statusText = msg.optString("stx"),
            durationMs = msg.optLong("ms"),
            sizeBytes = msg.optLong("sz", -1L),
            fromCache = msg.optBoolean("cache"),
            error = msg.optString("err"),
            requestHeaders = headers(msg.optJSONArray("rq")),
            responseHeaders = headers(msg.optJSONArray("rs"))
        )
    }

    private fun headers(array: JSONArray?): List<Pair<String, String>> {
        if (array == null) return emptyList()
        return List(array.length()) { index ->
            val pair = array.optJSONArray(index)
            pair?.optString(0).orEmpty() to pair?.optString(1).orEmpty()
        }
    }
}
