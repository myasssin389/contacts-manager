package com.example.contacts_phase1.ui.list

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.contacts_phase1.R
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.ui.ContactListUiState
import com.example.contacts_phase1.ui.theme.ContactsTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI test (Compose, Espresso underneath): the top-bar buttons of the contact list,
 * including the Phase 2 button that opens the Flutter app.
 */
@RunWith(AndroidJUnit4::class)
class ContactListScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var flutterClicks = 0
    private var assistantClicks = 0
    private var opened: Contact? = null

    private val sara = Contact(id = 1, name = "Sara Ahmed", phone = "0100 123 4567")

    @Before
    fun showList() {
        composeRule.setContent {
            ContactsTheme {
                ContactListScreen(
                    state = ContactListUiState(contacts = listOf(sara), isLoading = false),
                    onQueryChange = {},
                    onToggleSort = {},
                    onFavoritesOnlyChange = {},
                    onToggleFavorite = {},
                    onContactClick = { contact -> opened = contact },
                    onAddClick = {},
                    onAssistantClick = { assistantClicks++ },
                    onFlutterClick = { flutterClicks++ },
                )
            }
        }
    }

    @Test
    fun flutterButton_isShownAndOpensTheFlutterApp() {
        composeRule.onNodeWithContentDescription(context.getString(R.string.open_flutter_app_description))
            .assertIsDisplayed()
            .performClick()

        assertEquals(1, flutterClicks)
        assertEquals(0, assistantClicks)
    }

    @Test
    fun assistantButton_opensTheAssistant() {
        composeRule.onNodeWithContentDescription(context.getString(R.string.open_assistant)).performClick()

        assertEquals(1, assistantClicks)
        assertEquals(0, flutterClicks)
    }

    @Test
    fun tappingAContact_opensIt() {
        composeRule.onNodeWithText("Sara Ahmed").performClick()

        assertEquals(sara, opened)
    }
}
