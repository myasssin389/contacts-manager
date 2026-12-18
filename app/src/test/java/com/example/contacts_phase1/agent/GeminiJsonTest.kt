package com.example.contacts_phase1.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.CoreMatchers.instanceOf
import org.hamcrest.MatcherAssert.assertThat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plain JUnit tests (Lab 6): the JSON sent to Gemini and read back, with no network. */
class GeminiJsonTest {

    private val searchTool = ToolSpec(
        name = "search_contacts",
        description = "Finds contacts",
        parameters = buildJsonObject { put("type", "object") },
    )
    private val groupsTool = ToolSpec(name = "list_groups", description = "Lists groups")

    @Test
    fun buildRequest_containsSystemPromptMessageAndTools() {
        val request = GeminiJson.buildRequest("Be brief", listOf(ChatMessage.User("Hi")), listOf(searchTool, groupsTool))

        assertEquals("Be brief", request.at("systemInstruction", "parts", 0, "text").text())
        assertEquals("user", request.at("contents", 0, "role").text())
        assertEquals("Hi", request.at("contents", 0, "parts", 0, "text").text())
        val declarations = request.at("tools", 0, "functionDeclarations") as JsonArray
        assertEquals(2, declarations.size)
        assertEquals("search_contacts", declarations.at(0, "name").text())
    }

    @Test
    fun buildRequest_toolWithoutArguments_sendsNoParameters() {
        val request = GeminiJson.buildRequest("", emptyList(), listOf(groupsTool))

        val declaration = request.at("tools", 0, "functionDeclarations", 0) as JsonObject
        assertFalse(declaration.containsKey("parameters"))
    }

    @Test
    fun buildRequest_toolResult_isAFunctionResponseWithTheCallId() {
        val call = ToolCall(id = "call-1", name = "search_contacts", args = JsonObject(emptyMap()))
        val response = buildJsonObject { put("ok", true) }

        val request = GeminiJson.buildRequest("", listOf(ChatMessage.ToolResults(listOf(ToolResult(call, response)))), emptyList())

        val functionResponse = request.at("contents", 0, "parts", 0, "functionResponse")
        assertEquals("user", request.at("contents", 0, "role").text())
        assertEquals("call-1", functionResponse.at("id").text())
        assertEquals("search_contacts", functionResponse.at("name").text())
        assertEquals(response, functionResponse.at("response"))
    }

    @Test
    fun buildRequest_modelMessage_isSentBackUnchanged() {
        val reply = GeminiJson.parseReply(FUNCTION_CALL_ANSWER)

        val request = GeminiJson.buildRequest("", listOf(ChatMessage.Model(reply)), emptyList())

        // The thought signature must go back exactly as Gemini sent it.
        assertSame(reply.raw, request.at("contents", 0))
        assertEquals("sig-123", request.at("contents", 0, "parts", 0, "thoughtSignature").text())
    }

    @Test
    fun parseReply_text_joinsTextPartsAndSkipsThoughts() {
        val reply = GeminiJson.parseReply(
            """{"candidates":[{"content":{"role":"model","parts":[
                {"text":"thinking...","thought":true},{"text":"You have "},{"text":"3 contacts."}]}}]}"""
        )

        assertThat(reply, instanceOf(ModelReply.Text::class.java))
        assertEquals("You have 3 contacts.", (reply as ModelReply.Text).text)
    }

    @Test
    fun parseReply_functionCall_readsIdNameAndArguments() {
        val reply = GeminiJson.parseReply(FUNCTION_CALL_ANSWER)

        assertTrue(reply is ModelReply.ToolCalls)
        val call = (reply as ModelReply.ToolCalls).calls.single()
        assertEquals("abc", call.id)
        assertEquals("search_contacts", call.name)
        assertEquals("Sara", call.args.at("query").text())
    }

    @Test
    fun parseReply_contentWithoutRole_isMarkedAsTheModels() {
        val reply = GeminiJson.parseReply("""{"candidates":[{"content":{"parts":[{"text":"Hi"}]}}]}""")

        assertEquals("model", reply.raw.at("role").text())
    }

    @Test
    fun parseReply_blockedPrompt_throwsBlocked() {
        val error = assertThrows(LlmException::class.java) {
            GeminiJson.parseReply("""{"promptFeedback":{"blockReason":"SAFETY"}}""")
        }

        assertEquals(LlmError.Blocked, error.error)
        assertThat(error.message, containsString("SAFETY"))
    }

    @Test
    fun parseReply_emptyOrThinkingOnlyAnswer_throwsBadResponse() {
        val noParts = """{"candidates":[{"content":{"role":"model","parts":[]},"finishReason":"STOP"}]}"""
        val onlyThinking = """{"candidates":[{"content":{"role":"model","parts":[{"text":"plan","thought":true}]},"finishReason":"STOP"}]}"""
        val blankText = """{"candidates":[{"content":{"role":"model","parts":[{"text":"  "}]},"finishReason":"STOP"}]}"""

        listOf(noParts, onlyThinking, blankText).forEach { body ->
            val error = assertThrows(LlmException::class.java) { GeminiJson.parseReply(body) }
            assertEquals(LlmError.BadResponse, error.error)
        }
    }

    @Test
    fun parseReply_notJson_throwsBadResponse() {
        val error = assertThrows(LlmException::class.java) { GeminiJson.parseReply("<html>Error</html>") }

        assertEquals(LlmError.BadResponse, error.error)
    }

    @Test
    fun errorMessage_readsTheApiErrorOrReturnsNull() {
        assertEquals(
            "API key not valid.",
            GeminiJson.errorMessage("""{"error":{"code":400,"message":"API key not valid."}}"""),
        )
        assertNull(GeminiJson.errorMessage("not json"))
    }

    // Walks into nested JSON: a String is an object key, an Int is an array index.
    private fun JsonElement.at(vararg path: Any): JsonElement = path.fold(this) { element, step ->
        when (step) {
            is String -> (element as JsonObject).getValue(step)
            is Int -> (element as JsonArray)[step]
            else -> error("Use a String or an Int")
        }
    }

    private fun JsonElement.text(): String = (this as JsonPrimitive).content

    private companion object {
        const val FUNCTION_CALL_ANSWER = """{"candidates":[{"content":{"role":"model","parts":[
            {"functionCall":{"id":"abc","name":"search_contacts","args":{"query":"Sara"}},"thoughtSignature":"sig-123"}
        ]},"finishReason":"STOP"}]}"""
    }
}
