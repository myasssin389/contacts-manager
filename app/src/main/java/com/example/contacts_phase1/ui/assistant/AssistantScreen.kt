package com.example.contacts_phase1.ui.assistant

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.contacts_phase1.R
import com.example.contacts_phase1.agent.ContactTools
import com.example.contacts_phase1.agent.LlmError
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.ui.components.AppTextField
import com.example.contacts_phase1.ui.components.BackButton
import com.example.contacts_phase1.ui.components.ConfirmDeleteDialog
import com.example.contacts_phase1.ui.theme.ContactsTheme

/**
 * The chat with the assistant. Like the other screens it is stateless: it shows [state] and
 * reports what the user does through the lambdas. Only the text being typed is kept here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    state: AssistantUiState,
    onSend: (String) -> Unit,
    onAnswerDelete: (Boolean) -> Unit,
    onDismissError: () -> Unit,
    onNewChat: () -> Unit,
    onBack: () -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    fun sendDraft() {
        if (draft.isBlank() || state.isThinking) return
        onSend(draft)
        draft = ""
    }

    // Keep the newest message in view.
    LaunchedEffect(state.bubbles.size, state.isThinking) {
        val lastIndex = state.bubbles.size + (if (state.isThinking) 1 else 0) - 1
        if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.assistant_title)) },
                navigationIcon = { BackButton(onClick = onBack) },
                actions = {
                    IconButton(onClick = onNewChat, enabled = !state.isThinking && state.bubbles.isNotEmpty()) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.new_chat))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .imePadding(),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when {
                    !state.hasApiKey -> NoKeyCard()
                    state.bubbles.isEmpty() && !state.isThinking -> Examples(onPick = onSend)
                    else -> LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.bubbles, key = { bubble -> bubble.id }) { bubble -> MessageBubble(bubble) }
                        if (state.isThinking) {
                            item(key = "thinking") { ThinkingRow(state.currentTool) }
                        }
                    }
                }
            }

            state.error?.let { error -> ErrorCard(error = error, onDismiss = onDismissError) }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                AppTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = stringResource(R.string.assistant_hint),
                    enabled = state.hasApiKey,
                    // A long request can wrap onto up to four lines.
                    singleLine = false,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendDraft() }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { sendDraft() },
                    enabled = state.hasApiKey && draft.isNotBlank() && !state.isThinking,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send_message))
                }
            }
        }
    }

    state.contactToDelete?.let { contact ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_message, contact.name, contact.phone),
            onConfirm = { onAnswerDelete(true) },
            onDismiss = { onAnswerDelete(false) },
        )
    }
}

/** A user message on the right, an assistant message on the left with what it did underneath. */
@Composable
fun MessageBubble(bubble: ChatBubble, modifier: Modifier = Modifier) {
    val text = when {
        bubble.stoppedEarly -> stringResource(R.string.assistant_stopped)
        bubble.text.isBlank() -> stringResource(R.string.assistant_no_answer)
        else -> bubble.text
    }
    Column(
        horizontalAlignment = if (bubble.fromUser) Alignment.End else Alignment.Start,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(if (bubble.fromUser) R.string.assistant_you else R.string.assistant_name),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (bubble.fromUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(12.dp))
        }
        if (bubble.toolNames.isNotEmpty()) {
            val done = bubble.toolNames.distinct().map { name -> stringResource(toolLabel(name)) }
            Text(
                text = stringResource(R.string.assistant_used_tools, done.joinToString(", ")),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun ThinkingRow(currentTool: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
            text = currentTool?.let { stringResource(toolLabel(it)) } ?: stringResource(R.string.assistant_thinking),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Examples(onPick: (String) -> Unit) {
    val examples = listOf(
        stringResource(R.string.assistant_example_add),
        stringResource(R.string.assistant_example_birthdays),
        stringResource(R.string.assistant_example_favorite),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(text = stringResource(R.string.assistant_intro), style = MaterialTheme.typography.bodyLarge)
        examples.forEach { example ->
            SuggestionChip(onClick = { onPick(example) }, label = { Text(example) })
        }
    }
}

@Composable
private fun NoKeyCard() {
    Card(modifier = Modifier.padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.assistant_no_key_title), style = MaterialTheme.typography.titleMedium)
            Text(text = stringResource(R.string.assistant_no_key_steps), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorCard(error: LlmError, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
            Text(
                text = stringResource(errorMessage(error)),
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dismiss)) }
        }
    }
}

@StringRes
private fun toolLabel(toolName: String): Int = when (toolName) {
    ContactTools.SEARCH -> R.string.tool_search_contacts
    ContactTools.LIST_GROUPS -> R.string.tool_list_groups
    ContactTools.ADD -> R.string.tool_add_contact
    ContactTools.UPDATE -> R.string.tool_update_contact
    ContactTools.DELETE -> R.string.tool_delete_contact
    ContactTools.CALL -> R.string.tool_call_contact
    ContactTools.SMS -> R.string.tool_send_sms
    ContactTools.EMAIL -> R.string.tool_send_email
    ContactTools.MAP -> R.string.tool_show_on_map
    ContactTools.OPEN -> R.string.tool_open_contact
    else -> R.string.assistant_thinking
}

@StringRes
private fun errorMessage(error: LlmError): Int = when (error) {
    LlmError.MissingKey -> R.string.error_missing_key
    LlmError.BadKey -> R.string.error_bad_key
    LlmError.RateLimited -> R.string.error_rate_limited
    LlmError.Network -> R.string.error_network
    LlmError.Server -> R.string.error_server
    LlmError.Blocked -> R.string.error_blocked
    LlmError.BadResponse -> R.string.error_bad_response
}

// ----- Previews (Lab 5): shown in Android Studio's Split view without running the app -----

@Preview(showBackground = true)
@Composable
private fun ChatPreview() {
    ContactsTheme {
        AssistantScreen(
            state = AssistantUiState(
                bubbles = listOf(
                    ChatBubble(id = 0, fromUser = true, text = "Add Sara Ahmed, 0100 123 4567, to Work"),
                    ChatBubble(
                        id = 1,
                        fromUser = false,
                        text = "Done! Sara Ahmed is saved in your Work group.",
                        toolNames = listOf(ContactTools.LIST_GROUPS, ContactTools.ADD),
                    ),
                    ChatBubble(id = 2, fromUser = true, text = "Who has a birthday this month?"),
                ),
                isThinking = true,
                currentTool = ContactTools.SEARCH,
            ),
            onSend = {},
            onAnswerDelete = {},
            onDismissError = {},
            onNewChat = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyChatPreview() {
    ContactsTheme {
        AssistantScreen(
            state = AssistantUiState(),
            onSend = {},
            onAnswerDelete = {},
            onDismissError = {},
            onNewChat = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DeleteDialogPreview() {
    ContactsTheme {
        AssistantScreen(
            state = AssistantUiState(
                contactToDelete = Contact(id = 3, name = "Omar Khaled", phone = "0122 555 0101"),
                error = LlmError.RateLimited,
            ),
            onSend = {},
            onAnswerDelete = {},
            onDismissError = {},
            onNewChat = {},
            onBack = {},
        )
    }
}
