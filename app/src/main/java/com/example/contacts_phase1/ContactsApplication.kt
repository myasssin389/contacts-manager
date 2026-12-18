package com.example.contacts_phase1

import android.app.Application
import com.example.contacts_phase1.agent.GeminiClient
import com.example.contacts_phase1.agent.LlmClient
import com.example.contacts_phase1.data.ContactsDatabase
import com.example.contacts_phase1.data.ContactsRepository
import com.example.contacts_phase1.data.SettingsRepository

/**
 * Runs before any Activity (it is registered in AndroidManifest.xml).
 * It creates the database, the repositories and the Gemini client once, for the whole app.
 */
class ContactsApplication : Application() {

    val contactsRepository: ContactsRepository by lazy {
        ContactsRepository(ContactsDatabase.getDatabase(this).contactDao())
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }

    // BuildConfig is generated from app/build.gradle.kts, which reads the key from local.properties.
    val hasGeminiKey: Boolean
        get() = BuildConfig.GEMINI_API_KEY.isNotBlank()

    val llmClient: LlmClient by lazy { GeminiClient(BuildConfig.GEMINI_API_KEY, BuildConfig.GEMINI_MODEL) }
}
