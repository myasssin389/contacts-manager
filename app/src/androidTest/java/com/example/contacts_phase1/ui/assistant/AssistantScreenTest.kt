package com.example.contacts_phase1.ui.assistant

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.contacts_phase1.R
import com.example.contacts_phase1.agent.ContactTools
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.ui.theme.ContactsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** UI tests for the assistant chat: what it shows, and what it reports when the user acts. */
@RunWith(AndroidJUnit4::class)
class AssistantScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun show(
        state: AssistantUiState,
        onSend: (String) -> Unit = {},
        onAnswerDelete: (Boolean) -> Unit = {},
    ) {
        composeRule.setContent {
            ContactsTheme {
                AssistantScreen(
                    state = state,
                    onSend = onSend,
                    onAnswerDelete = onAnswerDelete,
                    onDismissError = {},
                    onNewChat = {},
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun messages_andWhatTheAssistantDid_areShown() {
        show(
            AssistantUiState(
                bubbles = listOf(
                    ChatBubble(id = 0, fromUser = true, text = "Add Mona"),
                    ChatBubble(id = 1, fromUser = false, text = "Mona is saved.", toolNames = listOf(ContactTools.ADD)),
                ),
            )
        )

        composeRule.onNodeWithText("Add Mona").assertIsDisplayed()
        composeRule.onNodeWithText("Mona is saved.").assertIsDisplayed()
        val did = context.getString(R.string.assistant_used_tools, context.getString(R.string.tool_add_contact))
        composeRule.onNodeWithText(did).assertIsDisplayed()
    }

    @Test
    fun typingAndPressingSend_reportsTheText() {
        var sent = ""
        show(AssistantUiState(), onSend = { text -> sent = text })

        composeRule.onNodeWithText(context.getString(R.string.assistant_hint)).performTextInput("Who is in Work?")
        composeRule.onNodeWithContentDescription(context.getString(R.string.send_message)).performClick()

        assertEquals("Who is in Work?", sent)
    }

    @Test
    fun exampleChip_sendsTheExample() {
        var sent = ""
        show(AssistantUiState(), onSend = { text -> sent = text })

        val example = context.getString(R.string.assistant_example_birthdays)
        composeRule.onNodeWithText(example).performClick()

        assertEquals(example, sent)
    }

    @Test
    fun whileThinking_sendIsDisabled() {
        show(AssistantUiState(bubbles = listOf(ChatBubble(id = 0, fromUser = true, text = "Hi")), isThinking = true))

        composeRule.onNodeWithContentDescription(context.getString(R.string.send_message)).assertIsNotEnabled()
    }

    @Test
    fun deleteRequest_asksTheUserAndReportsTheAnswer() {
        var answer: Boolean? = null
        val omar = Contact(id = 3, name = "Omar Khaled", phone = "0122 555 0101")
        show(AssistantUiState(contactToDelete = omar), onAnswerDelete = { confirmed -> answer = confirmed })

        composeRule.onNodeWithText(context.getString(R.string.confirm_delete_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.delete)).performClick()

        assertEquals(true, answer)
    }

    @Test
    fun withoutApiKey_explainsHowToAddOne() {
        show(AssistantUiState(hasApiKey = false))

        composeRule.onNodeWithText(context.getString(R.string.assistant_no_key_title)).assertIsDisplayed()
    }
}
