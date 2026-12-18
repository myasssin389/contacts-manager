package com.example.contacts_phase1.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.contacts_phase1.ContactsApplication
import com.example.contacts_phase1.agent.AppAction
import com.example.contacts_phase1.agent.Confirmation
import com.example.contacts_phase1.agent.ContactTools
import com.example.contacts_phase1.agent.ContactsAgent
import com.example.contacts_phase1.agent.LlmClient
import com.example.contacts_phase1.agent.LlmError
import com.example.contacts_phase1.agent.LlmException
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.data.ContactsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One chat bubble. [toolNames] lists what the assistant did before answering. */
data class ChatBubble(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val toolNames: List<String> = emptyList(),
    /** true when the assistant ran out of steps before it could answer. */
    val stoppedEarly: Boolean = false,
)

/** Everything the assistant screen shows. */
data class AssistantUiState(
    val bubbles: List<ChatBubble> = emptyList(),
    val isThinking: Boolean = false,
    /** The tool running right now, for example "search_contacts". */
    val currentTool: String? = null,
    /** A contact the assistant wants to delete; the screen asks the user to confirm. */
    val contactToDelete: Contact? = null,
    val error: LlmError? = null,
    val hasApiKey: Boolean = true,
)

/**
 * Connects the agent to the screen. It keeps the chat when the phone rotates, runs the agent in
 * viewModelScope, and sends the screen the actions it must perform (open the dialer, and so on).
 */
class AssistantViewModel(
    llm: LlmClient,
    repository: ContactsRepository,
    hasApiKey: Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(AssistantUiState(hasApiKey = hasApiKey))
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    // Actions wait in the channel until the screen collects them, even if the screen is busy.
    private val actionChannel = Channel<AppAction>(Channel.BUFFERED)
    val actions: Flow<AppAction> = actionChannel.receiveAsFlow()

    private var pendingAnswer: CompletableDeferred<Boolean>? = null
    private var nextBubbleId = 0L

    /** When the agent wants to delete a contact, it waits here until the user answers the dialog. */
    private val confirmation = object : Confirmation {
        override suspend fun confirmDelete(contact: Contact): Boolean {
            val answer = CompletableDeferred<Boolean>()
            pendingAnswer = answer
            _state.update { it.copy(contactToDelete = contact) }
            return try {
                answer.await()
            } finally {
                pendingAnswer = null
                _state.update { it.copy(contactToDelete = null) }
            }
        }
    }

    private val agent = ContactsAgent(llm, ContactTools(repository, confirmation))

    fun send(text: String) {
        val message = text.trim()
        if (message.isEmpty() || _state.value.isThinking) return
        _state.update {
            it.copy(bubbles = it.bubbles + bubble(fromUser = true, text = message), isThinking = true, error = null)
        }
        viewModelScope.launch {
            try {
                val turn = agent.send(message) { call -> _state.update { it.copy(currentTool = call.name) } }
                _state.update {
                    it.copy(
                        bubbles = it.bubbles + bubble(
                            fromUser = false,
                            text = turn.text,
                            // Only what really happened: a cancelled delete is not shown as "deleted a contact".
                            toolNames = turn.succeededCalls.map { call -> call.name },
                            stoppedEarly = turn.reachedStepLimit,
                        )
                    )
                }
                turn.actions.forEach { action -> actionChannel.send(action) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LlmException) {
                _state.update { it.copy(error = e.error) }
            } catch (e: Exception) {
                _state.update { it.copy(error = LlmError.BadResponse) }
            } finally {
                _state.update { it.copy(isThinking = false, currentTool = null) }
            }
        }
    }

    /** The user's answer to "Delete this contact?". */
    fun answerDelete(confirmed: Boolean) {
        pendingAnswer?.complete(confirmed)
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun newChat() {
        if (_state.value.isThinking) return
        agent.reset()
        _state.update { it.copy(bubbles = emptyList(), error = null) }
    }

    private fun bubble(fromUser: Boolean, text: String, toolNames: List<String> = emptyList(), stoppedEarly: Boolean = false) =
        ChatBubble(id = nextBubbleId++, fromUser = fromUser, text = text, toolNames = toolNames, stoppedEarly = stoppedEarly)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[AndroidViewModelFactory.APPLICATION_KEY] as ContactsApplication
                AssistantViewModel(app.llmClient, app.contactsRepository, app.hasGeminiKey)
            }
        }
    }
}
