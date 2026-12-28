
package com.theunstoppables.scamshield.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class UrlhausResult(
    val listed: Boolean,
    val status: String,
    val message: String,
    val threat: String?,
    val tags: List<String>
)

object UrlhausApi {

    private const val API_URL =
        "http://10.0.2.2:8000/api/v1/url-check"

    suspend fun checkUrl(url: String): UrlhausResult =
        withContext(Dispatchers.IO) {

            val connection =
                URL(API_URL).openConnection() as HttpURLConnection

            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                connection.setRequestProperty(
                    "Accept",
                    "application/json"
                )

                val requestBody = JSONObject()
                    .put("url", url)
                    .toString()

                connection.outputStream.use {
                    it.write(requestBody.toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode

                val responseStream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val responseText =
                    responseStream?.bufferedReader()?.use {
                        it.readText()
                    } ?: throw IOException("Empty backend response.")

                if (responseCode !in 200..299) {
                    throw IOException("Backend error: $responseCode")
                }

                val response = JSONObject(responseText)

                if (!response.optBoolean("success", false)) {
                    throw IOException("Backend request unsuccessful.")
                }

                val intelligence =
                    response.getJSONObject("threat_intelligence")

                val tagsJson = intelligence.optJSONArray("tags")
                val tags = mutableListOf<String>()

                if (tagsJson != null) {
                    for (i in 0 until tagsJson.length()) {
                        tags.add(tagsJson.getString(i))
                    }
                }

                UrlhausResult(
                    listed = intelligence.optBoolean("listed", false),
                    status = intelligence.optString("status"),
                    message = intelligence.optString("message"),
                    threat = intelligence.optString("threat")
                        .takeIf { it.isNotBlank() },
                    tags = tags
                )

            } finally {
                connection.disconnect()
            }
        }
}
