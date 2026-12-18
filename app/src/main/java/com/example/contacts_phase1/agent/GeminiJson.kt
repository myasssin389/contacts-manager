package com.example.contacts_phase1.agent

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Turns the conversation into a Gemini "generateContent" request, and the answer back into a [ModelReply].
 * It only works with text, no network, so plain JUnit tests check it (GeminiJsonTest).
 */
object GeminiJson {

    fun buildRequest(systemPrompt: String, history: List<ChatMessage>, tools: List<ToolSpec>): JsonObject =
        buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", systemPrompt) } }
            }
            put("contents", JsonArray(history.map(::toContent)))
            if (tools.isNotEmpty()) {
                putJsonArray("tools") {
                    addJsonObject {
                        putJsonArray("functionDeclarations") {
                            tools.forEach { tool ->
                                addJsonObject {
                                    put("name", tool.name)
                                    put("description", tool.description)
                                    // Gemini rejects an empty parameter list, so a tool without arguments sends none.
                                    tool.parameters?.let { parameters -> put("parameters", parameters) }
                                }
                            }
                        }
                    }
                }
            }
        }

    private fun toContent(message: ChatMessage): JsonObject = when (message) {
        is ChatMessage.User -> buildJsonObject {
            put("role", "user")
            putJsonArray("parts") { addJsonObject { put("text", message.text) } }
        }
        // The model's own message goes back exactly as it came (with its thought signatures).
        is ChatMessage.Model -> message.reply.raw
        // Function results are sent as a "user" message with one functionResponse part per call.
        is ChatMessage.ToolResults -> buildJsonObject {
            put("role", "user")
            putJsonArray("parts") {
                message.results.forEach { result ->
                    addJsonObject {
                        putJsonObject("functionResponse") {
                            result.call.id?.let { id -> put("id", id) }
                            put("name", result.call.name)
                            put("response", result.response)
                        }
                    }
                }
            }
        }
    }

    /** Reads a successful response body. Throws [LlmException] when there is no usable answer. */
    fun parseReply(body: String): ModelReply {
        val root = parseObject(body)
        val candidate = (root["candidates"] as? JsonArray)?.firstOrNull() as? JsonObject
        if (candidate == null) {
            val reason = (root["promptFeedback"] as? JsonObject)?.string("blockReason")
            throw if (reason != null) {
                LlmException(LlmError.Blocked, "The request was blocked: $reason")
            } else {
                LlmException(LlmError.BadResponse, "The answer had no candidates")
            }
        }
        val content = candidate["content"] as? JsonObject
            ?: throw LlmException(LlmError.Blocked, "No answer, finish reason: ${candidate.string("finishReason")}")
        val parts = (content["parts"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

        // Make sure the message we send back is marked as the model's.
        val raw = if (content.containsKey("role")) content else JsonObject(content + ("role" to JsonPrimitive("model")))

        val calls = parts.mapNotNull { part ->
            val call = part["functionCall"] as? JsonObject ?: return@mapNotNull null
            ToolCall(
                id = call.string("id"),
                name = call.string("name") ?: return@mapNotNull null,
                args = call["args"] as? JsonObject ?: JsonObject(emptyMap()),
            )
        }
        if (calls.isNotEmpty()) return ModelReply.ToolCalls(calls, raw)

        // Text parts, without the model's hidden thinking.
        val text = parts
            .filter { part -> (part["thought"] as? JsonPrimitive)?.booleanOrNull != true }
            .mapNotNull { part -> part.string("text") }
            .joinToString("")
            .trim()
        // Gemini sometimes ends with no text and no tool call. Showing that as an empty bubble
        // would leave the user with no answer and no error, so treat it as a failed answer.
        if (text.isEmpty()) {
            throw LlmException(LlmError.BadResponse, "Empty answer, finish reason: ${candidate.string("finishReason")}")
        }
        return ModelReply.Text(text, raw)
    }

    /** The "error.message" of a failed response, if the body has one. */
    fun errorMessage(body: String): String? = try {
        (parseObject(body)["error"] as? JsonObject)?.string("message")
    } catch (e: LlmException) {
        null
    }

    private fun parseObject(body: String): JsonObject = try {
        Json.parseToJsonElement(body).jsonObject
    } catch (e: SerializationException) {
        throw LlmException(LlmError.BadResponse, "The answer was not valid JSON", e)
    } catch (e: IllegalArgumentException) {
        // jsonObject throws this when the JSON is not an object.
        throw LlmException(LlmError.BadResponse, "The answer was not a JSON object", e)
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
