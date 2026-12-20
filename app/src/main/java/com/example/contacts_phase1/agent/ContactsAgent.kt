package com.example.contacts_phase1.agent

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The result of one user message: the assistant's answer and everything it did on the way. */
data class AgentTurn(
    val text: String,
    val toolCalls: List<ToolCall>,
    val actions: List<AppAction>,
    /** true when the assistant used all its steps without finishing its answer. */
    val reachedStepLimit: Boolean = false,
    /**
     * Only the calls that worked ({"ok": true}). A delete the user cancelled, or a call with wrong
     * arguments, is in [toolCalls] but not here, so the screen never says "Did: deleted a contact" wrongly.
     */
    val succeededCalls: List<ToolCall> = toolCalls,
)

/**
 * The agent loop. For each user message:
 *  1. send the conversation and the tool list to the model;
 *  2. if the model asks for tools, run them with [ContactTools] and send the results back;
 *  3. repeat until the model answers with text (or [MAX_STEPS] is reached).
 * The model, not this class, decides which tools to run; that is what "agentic" means.
 */
class ContactsAgent(
    private val llm: LlmClient,
    private val tools: ContactTools,
    private val today: () -> LocalDate = { LocalDate.now() },
) {

    private val history = mutableListOf<ChatMessage>()

    /** Number of entries in the conversation so far (user messages, model replies and tool results). */
    val historySize: Int
        get() = history.size

    /**
     * Handles one user message. [onToolCall] is called just before each tool runs,
     * so the screen can show what the assistant is doing.
     * If the model cannot be reached, the message is taken back out and the exception is thrown on.
     */
    suspend fun send(userText: String, onToolCall: (ToolCall) -> Unit = {}): AgentTurn {
        val start = history.size
        history += ChatMessage.User(userText)
        val calls = mutableListOf<ToolCall>()
        val succeeded = mutableListOf<ToolCall>()
        val actions = mutableListOf<AppAction>()
        try {
            repeat(MAX_STEPS) {
                // A copy, so later changes to the history do not change what was sent.
                val reply = llm.generate(systemPrompt(), history.toList(), tools.specs)
                history += ChatMessage.Model(reply)
                when (reply) {
                    is ModelReply.Text -> return AgentTurn(reply.text, calls, actions, succeededCalls = succeeded)
                    is ModelReply.ToolCalls -> {
                        val results = reply.calls.map { call ->
                            onToolCall(call)
                            calls += call
                            val outcome = tools.execute(call)
                            if ((outcome.response["ok"] as? JsonPrimitive)?.booleanOrNull == true) succeeded += call
                            outcome.action?.let { actions += it }
                            ToolResult(call, outcome.response)
                        }
                        history += ChatMessage.ToolResults(results)
                    }
                }
            }
        } catch (e: Exception) {
            // A half-finished turn (a tool call without its result) would make every later request fail.
            history.subList(start, history.size).clear()
            throw e
        }
        return AgentTurn(text = "", toolCalls = calls, actions = actions, reachedStepLimit = true, succeededCalls = succeeded)
    }

    /** Starts a new conversation. */
    fun reset() {
        history.clear()
    }

    private fun systemPrompt(): String {
        val date = today()
        val day = date.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH))
        return """
            You are the assistant inside contacts_phase1, an Android contacts app. Today is $date ($day).
            You can read and change the user's contacts only through the tools.
            Rules:
            - Always look contacts up with the tools. Never invent contacts, phone numbers or ids.
            - Before changing, deleting, calling or messaging someone, find their id with search_contacts.
              If several contacts match, ask the user which one they mean.
            - delete_contact asks the user to confirm on screen. If they say no, accept it and do not try again.
            - Only say something was done if the tool result has "ok": true. If it failed, say so briefly and explain why; never claim success.
            - Calling, texting and emailing open another app; tell the user they still press Call or Send there.
            - Write dates as YYYY-MM-DD when you pass them to tools.
            - Answer briefly, in the same language the user writes in (for example Arabic or English).
        """.trimIndent()
    }

    companion object {
        /** Model requests per user message; stops a confused model from looping forever. */
        const val MAX_STEPS = 6
    }
}
