package com.example.contacts_phase1.agent

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor

/**
 * Mockito tests (Lab 6) for the agent loop. The language model is a mock, so the tests decide
 * exactly what it "answers", and they run without internet or an API key.
 */
class ContactsAgentTest {

    @Mock
    private lateinit var llm: LlmClient

    @Mock
    private lateinit var tools: ContactTools

    private lateinit var mocks: AutoCloseable
    private lateinit var agent: ContactsAgent

    private val raw = JsonObject(emptyMap())
    private val searchCall = ToolCall(id = "1", name = ContactTools.SEARCH, args = raw)
    private val callOmar = ToolCall(id = "2", name = ContactTools.CALL, args = buildJsonObject { put("id", 10) })
    private val okResult = buildJsonObject { put("ok", true) }

    @Before
    fun setUp() {
        mocks = MockitoAnnotations.openMocks(this)
        `when`(tools.specs).thenReturn(emptyList())
        agent = ContactsAgent(llm, tools)
    }

    @After
    fun tearDown() {
        mocks.close()
    }

    @Test
    fun textAnswer_isReturnedWithoutRunningTools() = runBlocking<Unit> {
        `when`(llm.generate(any(), any(), any())).thenReturn(ModelReply.Text("Hello!", raw))

        val turn = agent.send("Hi")

        assertEquals("Hello!", turn.text)
        assertTrue(turn.toolCalls.isEmpty())
        verify(tools, never()).execute(any())
        // The user message and the model's answer.
        assertEquals(2, agent.historySize)
    }

    @Test
    fun toolCall_isRunAndItsResultSentBack() = runBlocking<Unit> {
        `when`(llm.generate(any(), any(), any())).thenReturn(
            ModelReply.ToolCalls(listOf(callOmar), raw),
            ModelReply.Text("The dialer is open.", raw),
        )
        `when`(tools.execute(callOmar)).thenReturn(ToolOutcome(okResult, AppAction.Dial("0122 555 0101")))

        val turn = agent.send("Call Omar")

        assertEquals("The dialer is open.", turn.text)
        assertEquals(listOf(callOmar), turn.toolCalls)
        assertEquals(listOf(AppAction.Dial("0122 555 0101")), turn.actions)
        val histories = argumentCaptor<List<ChatMessage>>()
        verify(llm, times(2)).generate(any(), histories.capture(), any())
        // The second request ends with the tool's result.
        val lastMessage = histories.secondValue.last()
        assertEquals(ChatMessage.ToolResults(listOf(ToolResult(callOmar, okResult))), lastMessage)
    }

    @Test
    fun refusedTool_isNotReportedAsDone() = runBlocking<Unit> {
        val deleteOmar = ToolCall(id = "3", name = ContactTools.DELETE, args = buildJsonObject { put("id", 10) })
        val refused = buildJsonObject {
            put("ok", false)
            put("error", "The user said no")
        }
        `when`(llm.generate(any(), any(), any())).thenReturn(
            ModelReply.ToolCalls(listOf(searchCall, deleteOmar), raw),
            ModelReply.Text("Omar was not deleted.", raw),
        )
        `when`(tools.execute(searchCall)).thenReturn(ToolOutcome(okResult))
        `when`(tools.execute(deleteOmar)).thenReturn(ToolOutcome(refused))

        val turn = agent.send("Delete Omar")

        // Both were tried, but only the search worked.
        assertEquals(listOf(searchCall, deleteOmar), turn.toolCalls)
        assertEquals(listOf(searchCall), turn.succeededCalls)
    }

    @Test
    fun severalCallsInOneAnswer_areAllRunInOrder() = runBlocking<Unit> {
        `when`(llm.generate(any(), any(), any())).thenReturn(
            ModelReply.ToolCalls(listOf(searchCall, callOmar), raw),
            ModelReply.Text("Done", raw),
        )
        `when`(tools.execute(any())).thenReturn(ToolOutcome(okResult))
        val seen = mutableListOf<String>()

        agent.send("Find and call Omar") { call -> seen += call.name }

        assertEquals(listOf(ContactTools.SEARCH, ContactTools.CALL), seen)
    }

    @Test
    fun modelThatNeverAnswers_isStoppedAfterMaxSteps() = runBlocking<Unit> {
        `when`(llm.generate(any(), any(), any())).thenReturn(ModelReply.ToolCalls(listOf(searchCall), raw))
        `when`(tools.execute(any())).thenReturn(ToolOutcome(okResult))

        val turn = agent.send("Loop forever")

        assertTrue(turn.reachedStepLimit)
        verify(llm, times(ContactsAgent.MAX_STEPS)).generate(any(), any(), any())
    }

    @Test
    fun failedRequest_isThrownAndLeavesNoHalfTurn() {
        // thenAnswer, because Mockito refuses thenThrow with an exception Kotlin does not declare.
        `when`(runBlocking { llm.generate(any(), any(), any()) }).thenAnswer {
            throw LlmException(LlmError.Network, "offline")
        }

        val error = assertThrows(LlmException::class.java) { runBlocking { agent.send("Hi") } }

        assertEquals(LlmError.Network, error.error)
        assertEquals(0, agent.historySize)
    }

    @Test
    fun reset_startsANewConversation() = runBlocking<Unit> {
        `when`(llm.generate(any(), any(), any())).thenReturn(ModelReply.Text("Hi", raw))
        agent.send("Hello")

        agent.reset()

        assertEquals(0, agent.historySize)
        assertFalse(agent.send("Hello again").reachedStepLimit)
    }
}
