package com.example.contacts_phase1

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.contacts_phase1.agent.AppAction
import com.example.contacts_phase1.intents.ContactIntents
import com.example.contacts_phase1.ui.assistant.AssistantScreen
import com.example.contacts_phase1.ui.assistant.AssistantViewModel
import com.example.contacts_phase1.ui.theme.ContactsTheme
import kotlinx.coroutines.launch

/**
 * Phase 2: the AI assistant. MainActivity opens it with an explicit Intent.
 * When the assistant asks to call, text, email, map or open a contact, this Activity does it,
 * with Person 6's implicit Intents or an explicit Intent to DetailActivity.
 */
class AssistantActivity : ComponentActivity() {

    private val viewModel: AssistantViewModel by viewModels { AssistantViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(LifecycleLogger("AssistantActivity"))
        enableEdgeToEdge()

        // Collect the assistant's actions only while the screen is visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.actions.collect { action -> perform(action) }
            }
        }

        setContent {
            ContactsTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                AssistantScreen(
                    state = state,
                    onSend = viewModel::send,
                    onAnswerDelete = viewModel::answerDelete,
                    onDismissError = viewModel::dismissError,
                    onNewChat = viewModel::newChat,
                    onBack = ::finish,
                )
            }
        }
    }

    private fun perform(action: AppAction) {
        when (action) {
            is AppAction.Dial -> ContactIntents.dial(this, action.phone)
            is AppAction.SendSms -> ContactIntents.sendSms(this, action.phone, action.message)
            is AppAction.SendEmail -> ContactIntents.sendEmail(this, action.address, action.subject, action.message)
            is AppAction.ShowOnMap -> ContactIntents.showOnMap(this, action.place)
            is AppAction.OpenContact -> {
                val intent = Intent(this, DetailActivity::class.java)
                intent.putExtra(DetailActivity.EXTRA_CONTACT_ID, action.contactId)
                startActivity(intent)
            }
        }
    }
}
