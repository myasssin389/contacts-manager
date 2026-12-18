package com.example.contacts_phase1.ui.edit

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.contacts_phase1.R
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.data.Group
import com.example.contacts_phase1.ui.theme.ContactsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI test (src/androidTest): the Compose test rule clicks and types on the real form,
 * on a phone or emulator, like Espresso does for XML screens (it runs on Espresso underneath).
 * Save is in the top bar, so it is always on screen.
 */
@RunWith(AndroidJUnit4::class)
class ContactEditScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var saved: Contact? = null

    @Before
    fun showEmptyForm() {
        composeRule.setContent {
            ContactsTheme {
                ContactEditScreen(
                    initial = Contact(name = "", phone = ""),
                    groups = listOf(Group(id = 1, name = "Family"), Group(id = 2, name = "Work")),
                    onSave = { contact -> saved = contact },
                    onCancel = {},
                    photoPicker = { _, _, _ -> },
                )
            }
        }
    }

    @Test
    fun saveWithEmptyFields_showsErrorsAndSavesNothing() {
        composeRule.onNodeWithText(context.getString(R.string.save)).performClick()

        // The form scrolls, so each node is scrolled into view before it is checked.
        composeRule.onNodeWithText(context.getString(R.string.error_name_required)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.error_phone_required)).performScrollTo().assertIsDisplayed()
        assertNull(saved)
    }

    @Test
    fun filledForm_savesTheContactWithItsGroup() {
        composeRule.onNodeWithText(context.getString(R.string.label_name)).performTextInput("Sara Ahmed")
        composeRule.onNodeWithText(context.getString(R.string.label_phone)).performTextInput("0100 123 4567")
        composeRule.onNodeWithText("Work").performScrollTo().performClick()

        composeRule.onNodeWithText(context.getString(R.string.save)).performClick()

        assertEquals("Sara Ahmed", saved?.name)
        assertEquals("0100 123 4567", saved?.phone)
        assertEquals(2L, saved?.groupId)
    }
}
