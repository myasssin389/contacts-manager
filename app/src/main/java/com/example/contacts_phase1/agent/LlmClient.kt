package com.example.contacts_phase1.agent

import kotlinx.serialization.json.JsonObject

/**
 * The large language model, seen from the app. Only GeminiClient talks to the real API;
 * tests replace this interface with a Mockito mock, so they run without internet (Lab 6).
 */
interface LlmClient {
    suspend fun generate(systemPrompt: String, history: List<ChatMessage>, tools: List<ToolSpec>): ModelReply
}

/**
 * A function the model may call: its name, what it does, and its parameters as a JSON schema.
 * [parameters] is null for a function that takes no arguments.
 */
data class ToolSpec(val name: String, val description: String, val parameters: JsonObject? = null)

/** One function call the model asked for. [id] must be sent back with the result. */
data class ToolCall(val id: String?, val name: String, val args: JsonObject)

/** The result of running one [ToolCall], sent back to the model. */
data class ToolResult(val call: ToolCall, val response: JsonObject)

/**
 * What the model answered: either text for the user, or functions it wants the app to run.
 * [raw] is the model's message exactly as it arrived. It is sent back unchanged in the next request,
 * because Gemini hides "thought signatures" in it that it needs to continue.
 */
sealed interface ModelReply {
    val raw: JsonObject

    data class Text(val text: String, override val raw: JsonObject) : ModelReply

    data class ToolCalls(val calls: List<ToolCall>, override val raw: JsonObject) : ModelReply
}

/** One entry of the conversation, in the order it happened. */
sealed interface ChatMessage {
    data class User(val text: String) : ChatMessage

    data class Model(val reply: ModelReply) : ChatMessage

    data class ToolResults(val results: List<ToolResult>) : ChatMessage
}

/** Why a request to the model failed; the screen shows a different message for each. */
enum class LlmError { MissingKey, BadKey, RateLimited, Network, Server, Blocked, BadResponse }

class LlmException(val error: LlmError, message: String, cause: Throwable? = null) : Exception(message, cause)
