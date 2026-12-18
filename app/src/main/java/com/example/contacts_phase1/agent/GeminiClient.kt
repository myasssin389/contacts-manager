package com.example.contacts_phase1.agent

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/**
 * Sends the conversation to Google's Gemini API ("generateContent") over HTTPS and reads the answer.
 * The key comes from local.properties through BuildConfig (see app/build.gradle.kts).
 */
class GeminiClient(
    private val apiKey: String,
    private val model: String,
    private val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
) : LlmClient {

    override suspend fun generate(
        systemPrompt: String,
        history: List<ChatMessage>,
        tools: List<ToolSpec>,
    ): ModelReply {
        if (apiKey.isBlank()) throw LlmException(LlmError.MissingKey, "GEMINI_API_KEY is not set in local.properties")
        val body = GeminiJson.buildRequest(systemPrompt, history, tools).toString()

        // Network calls must never run on the main thread, so this runs on the IO dispatcher.
        return withContext(Dispatchers.IO) {
            val started = System.nanoTime()
            val connection = URI("$baseUrl/models/$model:generateContent").toURL().openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                // The key goes in a header, not in the URL, so it does not end up in logs.
                connection.setRequestProperty("x-goog-api-key", apiKey)
                connection.outputStream.use { output -> output.write(body.toByteArray(Charsets.UTF_8)) }

                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val answer = stream?.bufferedReader(Charsets.UTF_8)?.use { reader -> reader.readText() }.orEmpty()
                if (status !in 200..299) throw httpError(status, answer)
                GeminiJson.parseReply(answer)
            } catch (e: IOException) {
                throw LlmException(LlmError.Network, "Could not reach Gemini: ${e.message}", e)
            } finally {
                // No connection.disconnect(): that closes the socket, so every agent step paid for a new
                // TLS handshake (about 0.2 s on Wi-Fi, often 0.5–1 s on mobile data). Reading the answer
                // to the end and closing the stream (done above by use) lets the next request reuse it.
                Log.d(TAG, "Gemini request took ${(System.nanoTime() - started) / 1_000_000} ms")
            }
        }
    }

    private fun httpError(status: Int, body: String): LlmException {
        val message = GeminiJson.errorMessage(body) ?: "HTTP $status"
        val error = when {
            status == 429 -> LlmError.RateLimited
            status in 400..403 && message.contains("API key", ignoreCase = true) -> LlmError.BadKey
            else -> LlmError.Server
        }
        return LlmException(error, "Gemini answered $status: $message")
    }

    private companion object {
        const val TAG = "GeminiClient"
    }
}
