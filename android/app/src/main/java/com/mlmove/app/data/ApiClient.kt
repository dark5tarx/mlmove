package com.mlmove.app.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class ApiClient(
    private val baseUrl: String,
    private val token: String,
) {
    data class FetchResult(
        val date: String,
        val body: String,
        val count: Long,
        val startTime: Long,
        val endTime: Long,
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    fun fetchLatest(): FetchResult {
        val url = baseUrl.trimEnd('/') + "/daily/latest"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body.string()
            if (body.isBlank()) throw IOException("Empty response")
            val date = response.header("X-Data-Date") ?: LocalDate.now(ZoneOffset.UTC).toString()
            val array = JSONArray(body)
            if (array.length() == 0) throw IOException("No data")
            val first = array.getJSONObject(0)
            return FetchResult(
                date = date,
                body = body,
                count = first.getLong("count"),
                startTime = first.getLong("startTime"),
                endTime = first.getLong("endTime"),
            )
        }
    }
}
