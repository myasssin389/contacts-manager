package com.example.contacts_phase1.agent

import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.data.ContactsRepository
import com.example.contacts_phase1.data.Group
import com.example.contacts_phase1.data.GroupWithContacts
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import org.hamcrest.CoreMatchers.containsString
import org.hamcrest.MatcherAssert.assertThat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import java.time.LocalDate

/**
 * Mockito tests (Lab 6) for the tools the model can call. The repository and the confirmation
 * dialog are mocks, so each test decides what the "database" holds and what the user answers.
 */
class ContactToolsTest {

    @Mock
    private lateinit var repository: ContactsRepository

    @Mock
    private lateinit var confirmation: Confirmation

    private lateinit var mocks: AutoCloseable
    private lateinit var tools: ContactTools

    private val work = Group(id = 2, name = "Work")
    private val family = Group(id = 1, name = "Family")
    private val omar = Contact(
        id = 10, name = "Omar Khaled", phone = "0122 555 0101", city = "Alexandria",
        birthday = LocalDate.of(1999, 3, 2), groupId = work.id,
    )
    private val sara = Contact(
        id = 11, name = "Sara Ahmed", phone = "0100 123 4567", email = "sara@example.com",
        birthday = LocalDate.of(2001, 12, 20),
    )

    @Before
    fun setUp() = runBlocking<Unit> {
        mocks = MockitoAnnotations.openMocks(this@ContactToolsTest)
        tools = ContactTools(repository, confirmation, today = { LocalDate.of(2026, 12, 5) })
        `when`(repository.groupsWithContacts()).thenReturn(
            listOf(GroupWithContacts(family, emptyList()), GroupWithContacts(work, listOf(omar)))
        )
        `when`(repository.allContacts()).thenReturn(listOf(omar, sara))
        `when`(repository.findContact(omar.id)).thenReturn(omar)
        `when`(repository.findContact(sara.id)).thenReturn(sara)
    }

    @After
    fun tearDown() {
        mocks.close()
    }

    @Test
    fun specs_listEveryToolOnce() {
        val names = tools.specs.map { it.name }

        assertEquals(names.distinct(), names)
        assertTrue(ContactTools.ADD in names)
        assertTrue(ContactTools.DELETE in names)
    }

    @Test
    fun addContact_valid_isSavedInTheRightGroup() = runBlocking<Unit> {
        `when`(repository.save(any())).thenReturn(12L)

        val outcome = runTool(ContactTools.ADD, "name" to "Mona Ali", "phone" to "0111 222 3333", "group" to "work")

        assertTrue(outcome.ok)
        val saved = argumentCaptor<Contact>()
        verify(repository).save(saved.capture())
        assertEquals("Mona Ali", saved.firstValue.name)
        assertEquals(work.id, saved.firstValue.groupId)
        assertEquals(12L, outcome.response["contact"]!!.jsonObject["id"]!!.jsonPrimitive.long)
    }

    @Test
    fun addContact_invalidPhone_isNotSaved() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.ADD, "name" to "Mona Ali", "phone" to "call me")

        assertFalse(outcome.ok)
        assertThat(outcome.error, containsString("phone"))
        verify(repository, never()).save(any())
    }

    @Test
    fun addContact_samePhoneWithOtherSpaces_isRefused() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.ADD, "name" to "Omar 2", "phone" to "01225550101")

        assertFalse(outcome.ok)
        assertThat(outcome.error, containsString("Omar Khaled"))
        verify(repository, never()).save(any())
    }

    @Test
    fun addContact_unknownGroup_namesTheRealGroups() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.ADD, "name" to "Mona Ali", "phone" to "0111 222 3333", "group" to "Gym")

        assertFalse(outcome.ok)
        assertThat(outcome.error, containsString("Family"))
    }

    @Test
    fun addContact_futureBirthday_isRefused() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.ADD, "name" to "Mona Ali", "phone" to "0111 222 3333", "birthday" to "2030-01-01")

        assertFalse(outcome.ok)
        verify(repository, never()).save(any())
    }

    @Test
    fun search_birthdayMonth_findsOnlyThatMonth() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.SEARCH, "birthday_month" to 12)

        assertEquals(1, outcome.response["count"]!!.jsonPrimitive.int)
        assertEquals("Sara Ahmed", outcome.firstContactName())
    }

    @Test
    fun search_phoneWithoutSpaces_stillMatches() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.SEARCH, "query" to "0122555")

        assertEquals("Omar Khaled", outcome.firstContactName())
    }

    @Test
    fun search_byGroup_usesTheGroupName() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.SEARCH, "group" to "Work")

        assertEquals(1, outcome.response["count"]!!.jsonPrimitive.int)
        assertEquals("Omar Khaled", outcome.firstContactName())
    }

    @Test
    fun updateContact_onlyChangesTheGivenFields() = runBlocking<Unit> {
        `when`(repository.save(any())).thenReturn(omar.id)

        val outcome = runTool(ContactTools.UPDATE, "id" to omar.id, "favorite" to true)

        assertTrue(outcome.ok)
        val saved = argumentCaptor<Contact>()
        verify(repository).save(saved.capture())
        assertEquals(omar.copy(isFavorite = true), saved.firstValue)
    }

    @Test
    fun deleteContact_userSaysNo_nothingIsDeleted() = runBlocking<Unit> {
        `when`(confirmation.confirmDelete(omar)).thenReturn(false)

        val outcome = runTool(ContactTools.DELETE, "id" to omar.id)

        assertFalse(outcome.ok)
        verify(repository, never()).delete(any())
    }

    @Test
    fun deleteContact_userSaysYes_contactIsDeleted() = runBlocking<Unit> {
        `when`(confirmation.confirmDelete(omar)).thenReturn(true)

        val outcome = runTool(ContactTools.DELETE, "id" to omar.id)

        assertTrue(outcome.ok)
        verify(repository).delete(omar)
    }

    @Test
    fun callContact_asksTheScreenToOpenTheDialer() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.CALL, "id" to omar.id)

        assertTrue(outcome.ok)
        assertEquals(AppAction.Dial(omar.phone), outcome.action)
    }

    @Test
    fun sendSms_carriesTheMessage() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.SMS, "id" to sara.id, "message" to "On my way")

        assertEquals(AppAction.SendSms(sara.phone, "On my way"), outcome.action)
    }

    @Test
    fun sendEmail_contactWithoutEmail_fails() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.EMAIL, "id" to omar.id)

        assertFalse(outcome.ok)
        assertNull(outcome.action)
    }

    @Test
    fun missingId_isReportedToTheModel() = runBlocking<Unit> {
        val outcome = runTool(ContactTools.CALL)

        assertFalse(outcome.ok)
        assertThat(outcome.error, containsString("id"))
    }

    @Test
    fun unknownTool_isReportedToTheModel() = runBlocking<Unit> {
        val outcome = runTool("format_phone")

        assertFalse(outcome.ok)
        assertThat(outcome.error, containsString("format_phone"))
    }

    // ----- helpers -----

    private suspend fun runTool(tool: String, vararg args: Pair<String, Any>): ToolOutcome {
        val json = buildJsonObject {
            args.forEach { (key, value) ->
                when (value) {
                    is String -> put(key, value)
                    is Number -> put(key, value)
                    is Boolean -> put(key, value)
                    else -> error("Unsupported argument type")
                }
            }
        }
        return tools.execute(ToolCall(id = "test", name = tool, args = json))
    }

    private val ToolOutcome.ok: Boolean
        get() = response["ok"]!!.jsonPrimitive.boolean

    private val ToolOutcome.error: String
        get() = (response["error"] as JsonPrimitive).content

    private fun ToolOutcome.firstContactName(): String =
        ((response["contacts"] as JsonArray).first() as JsonObject)["name"]!!.jsonPrimitive.content
}
