package com.example.contacts_phase1.agent

import androidx.annotation.StringRes
import com.example.contacts_phase1.R
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.data.ContactsRepository
import com.example.contacts_phase1.data.Group
import com.example.contacts_phase1.ui.edit.ContactValidator
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Something the assistant asked for that needs the screen, because it opens another app or Activity. */
sealed interface AppAction {
    data class Dial(val phone: String) : AppAction

    data class SendSms(val phone: String, val message: String) : AppAction

    data class SendEmail(val address: String, val subject: String, val message: String) : AppAction

    data class ShowOnMap(val place: String) : AppAction

    data class OpenContact(val contactId: Long) : AppAction
}

/** Asks the user on screen before the assistant does something that cannot be undone. */
interface Confirmation {
    suspend fun confirmDelete(contact: Contact): Boolean
}

/** What running a tool produced: the JSON answer for the model, and maybe something for the screen to do. */
data class ToolOutcome(val response: JsonObject, val action: AppAction? = null)

/**
 * The functions the language model is allowed to call ("tools"). This is what makes the assistant
 * agentic: the model decides which tool to run and with which arguments, and this class runs it
 * on the real contacts through [ContactsRepository].
 */
class ContactTools(
    private val repository: ContactsRepository,
    private val confirmation: Confirmation,
    private val today: () -> LocalDate = { LocalDate.now() },
) {

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            name = SEARCH,
            description = "Finds contacts. With no arguments it returns every contact. " +
                "Use it to find a contact's id before changing, deleting, calling or messaging them.",
            parameters = objectSchema(
                required = emptyList(),
                "query" to stringParameter("Part of the name, phone number, email or city"),
                "group" to stringParameter("Only contacts in this group, for example Family. Use none for contacts without a group"),
                "favorites_only" to booleanParameter("Only favorite contacts"),
                "birthday_month" to integerParameter("Only contacts whose birthday is in this month, 1 to 12"),
            ),
        ),
        ToolSpec(
            name = LIST_GROUPS,
            description = "Lists the contact groups, how many contacts each has and their names.",
        ),
        ToolSpec(
            name = ADD,
            description = "Adds a new contact. Name and phone are required.",
            parameters = objectSchema(
                required = listOf("name", "phone"),
                "name" to stringParameter("Full name"),
                "phone" to stringParameter("Phone number"),
                "email" to stringParameter("Email address"),
                "city" to stringParameter("City"),
                "birthday" to stringParameter("Birthday as YYYY-MM-DD"),
                "group" to stringParameter("Group name: one of the groups from list_groups"),
                "favorite" to booleanParameter("Mark the contact as a favorite"),
            ),
        ),
        ToolSpec(
            name = UPDATE,
            description = "Changes an existing contact. Only the fields you pass are changed.",
            parameters = objectSchema(
                required = listOf("id"),
                "id" to integerParameter("The contact's id, from search_contacts"),
                "name" to stringParameter("New full name"),
                "phone" to stringParameter("New phone number"),
                "email" to stringParameter("New email address, or an empty text to remove it"),
                "city" to stringParameter("New city, or an empty text to remove it"),
                "birthday" to stringParameter("New birthday as YYYY-MM-DD, or none to remove it"),
                "group" to stringParameter("New group name, or none to remove the group"),
                "favorite" to booleanParameter("true to make the contact a favorite, false to remove it"),
            ),
        ),
        ToolSpec(
            name = DELETE,
            description = "Deletes a contact. The app first asks the user to confirm on screen.",
            parameters = idOnly(),
        ),
        ToolSpec(
            name = CALL,
            description = "Opens the phone's dialer with the contact's number. The user still presses Call.",
            parameters = idOnly(),
        ),
        ToolSpec(
            name = SMS,
            description = "Opens the messages app to the contact with a text filled in. The user still presses Send.",
            parameters = objectSchema(
                required = listOf("id"),
                "id" to integerParameter("The contact's id, from search_contacts"),
                "message" to stringParameter("The text to fill in"),
            ),
        ),
        ToolSpec(
            name = EMAIL,
            description = "Opens the email app to the contact with a subject and text filled in. The user still presses Send.",
            parameters = objectSchema(
                required = listOf("id"),
                "id" to integerParameter("The contact's id, from search_contacts"),
                "subject" to stringParameter("Email subject"),
                "message" to stringParameter("Email text"),
            ),
        ),
        ToolSpec(
            name = MAP,
            description = "Opens a map app at the contact's city.",
            parameters = idOnly(),
        ),
        ToolSpec(
            name = OPEN,
            description = "Opens the contact's page in this app.",
            parameters = idOnly(),
        ),
    )

    /** Runs the tool the model asked for. Wrong arguments become an error message for the model, never a crash. */
    suspend fun execute(call: ToolCall): ToolOutcome = try {
        val args = call.args
        when (call.name) {
            SEARCH -> ToolOutcome(search(args))
            LIST_GROUPS -> ToolOutcome(listGroups())
            ADD -> ToolOutcome(add(args))
            UPDATE -> ToolOutcome(update(args))
            DELETE -> ToolOutcome(delete(args))
            CALL -> contactById(args).let { contact ->
                ToolOutcome(
                    success { put("done", "Opened the dialer with ${contact.phone}. The user must press Call.") },
                    AppAction.Dial(contact.phone),
                )
            }
            SMS -> contactById(args).let { contact ->
                ToolOutcome(
                    success { put("done", "Opened the messages app to ${contact.name}. The user must press Send.") },
                    AppAction.SendSms(contact.phone, args.optString("message").orEmpty()),
                )
            }
            EMAIL -> contactById(args).let { contact ->
                if (contact.email.isBlank()) throw ToolError("${contact.name} has no email address")
                ToolOutcome(
                    success { put("done", "Opened the email app to ${contact.email}. The user must press Send.") },
                    AppAction.SendEmail(contact.email, args.optString("subject").orEmpty(), args.optString("message").orEmpty()),
                )
            }
            MAP -> contactById(args).let { contact ->
                if (contact.city.isBlank()) throw ToolError("${contact.name} has no city")
                ToolOutcome(success { put("done", "Opened the map at ${contact.city}.") }, AppAction.ShowOnMap(contact.city))
            }
            OPEN -> contactById(args).let { contact ->
                ToolOutcome(success { put("done", "Opened ${contact.name}'s page.") }, AppAction.OpenContact(contact.id))
            }
            else -> ToolOutcome(failure("There is no tool called ${call.name}"))
        }
    } catch (e: ToolError) {
        ToolOutcome(failure(e.message.orEmpty()))
    }

    private suspend fun search(args: JsonObject): JsonObject {
        val query = args.optString("query")?.trim()?.lowercase()
        val queryDigits = query?.filter { it.isDigit() }.orEmpty()
        val month = args.optLong("birthday_month")?.toInt()
        if (month != null && month !in 1..12) throw ToolError("birthday_month must be a number from 1 to 12")
        val favoritesOnly = args.optBoolean("favorites_only") ?: false

        val groups = repository.groupsWithContacts().map { it.group }
        val groupName = args.optString("group")
        val ungroupedOnly = groupName.equals("none", ignoreCase = true)
        val groupId = if (groupName == null || ungroupedOnly) null else groupIdFor(groups, groupName)

        val found = repository.allContacts().filter { contact ->
            val matchesText = query.isNullOrEmpty() ||
                listOf(contact.name, contact.email, contact.city).any { it.lowercase().contains(query) } ||
                // Phone numbers match without spaces or dashes: "0100123" finds "0100 123 4567".
                (queryDigits.isNotEmpty() && contact.phone.filter { it.isDigit() }.contains(queryDigits))
            val matchesGroup = when {
                ungroupedOnly -> contact.groupId == null
                groupId != null -> contact.groupId == groupId
                else -> true
            }
            matchesText && matchesGroup &&
                (!favoritesOnly || contact.isFavorite) &&
                (month == null || contact.birthday?.monthValue == month)
        }
        val names = groups.associate { it.id to it.name }
        return success {
            put("count", found.size)
            put("contacts", JsonArray(found.take(MAX_RESULTS).map { it.toJson(names) }))
            if (found.size > MAX_RESULTS) put("note", "Only the first $MAX_RESULTS are listed; ask for something narrower")
        }
    }

    private suspend fun listGroups(): JsonObject {
        val groups = repository.groupsWithContacts()
        val grouped = groups.sumOf { it.contacts.size }
        val total = repository.allContacts().size
        return success {
            putJsonArray("groups") {
                groups.forEach { entry ->
                    add(
                        buildJsonObject {
                            put("name", entry.group.name)
                            put("count", entry.contacts.size)
                            putJsonArray("members") { entry.contacts.take(MAX_RESULTS).forEach { add(it.name) } }
                        }
                    )
                }
            }
            put("contacts_without_group", total - grouped)
        }
    }

    private suspend fun add(args: JsonObject): JsonObject {
        val groups = repository.groupsWithContacts().map { it.group }
        val contact = Contact(
            name = args.requireString("name").trim(),
            phone = args.requireString("phone").trim(),
            email = args.optString("email")?.trim().orEmpty(),
            city = args.optString("city")?.trim().orEmpty(),
            birthday = args.optString("birthday")?.let(::parseBirthday),
            groupId = args.optString("group")?.let { groupIdFor(groups, it) },
            isFavorite = args.optBoolean("favorite") ?: false,
        )
        checkValid(contact)
        val existing = repository.allContacts().firstOrNull { samePhone(it.phone, contact.phone) }
        if (existing != null) {
            throw ToolError("${existing.name} (id ${existing.id}) already has the phone number ${existing.phone}")
        }
        val id = repository.save(contact)
        val names = groups.associate { it.id to it.name }
        return success { put("contact", contact.copy(id = id).toJson(names)) }
    }

    private suspend fun update(args: JsonObject): JsonObject {
        val current = contactById(args)
        val groups = repository.groupsWithContacts().map { it.group }
        val updated = current.copy(
            name = args.optString("name")?.trim() ?: current.name,
            phone = args.optString("phone")?.trim() ?: current.phone,
            // An empty email or city is allowed here: it removes the value.
            email = if (args.containsKey("email")) args.optString("email")?.trim().orEmpty() else current.email,
            city = if (args.containsKey("city")) args.optString("city")?.trim().orEmpty() else current.city,
            birthday = if (args.containsKey("birthday")) args.optString("birthday")?.let(::parseBirthday) else current.birthday,
            groupId = if (args.containsKey("group")) args.optString("group")?.let { groupIdFor(groups, it) } else current.groupId,
            isFavorite = args.optBoolean("favorite") ?: current.isFavorite,
        )
        checkValid(updated)
        val clash = repository.allContacts().firstOrNull { it.id != updated.id && samePhone(it.phone, updated.phone) }
        if (clash != null) throw ToolError("${clash.name} (id ${clash.id}) already has the phone number ${clash.phone}")
        repository.save(updated)
        return success { put("contact", updated.toJson(groups.associate { it.id to it.name })) }
    }

    private suspend fun delete(args: JsonObject): JsonObject {
        val contact = contactById(args)
        if (!confirmation.confirmDelete(contact)) {
            return failure("The user said no, so ${contact.name} was not deleted. Do not try again.")
        }
        repository.delete(contact)
        return success { put("deleted", contact.name) }
    }

    private suspend fun contactById(args: JsonObject): Contact {
        val id = args.optLong("id") ?: throw ToolError("id is required; find it with $SEARCH")
        return repository.findContact(id) ?: throw ToolError("There is no contact with id $id")
    }

    /** The same rules as the add/edit form (Person 5's ContactValidator). */
    private fun checkValid(contact: Contact) {
        val errors = ContactValidator.validate(contact.name, contact.phone, contact.email)
        val problems = listOfNotNull(describe(errors.name), describe(errors.phone), describe(errors.email))
        if (problems.isNotEmpty()) throw ToolError("Not saved: ${problems.joinToString()}")
    }

    private fun describe(@StringRes error: Int?): String? = when (error) {
        null -> null
        R.string.error_name_required -> "the name is empty"
        R.string.error_phone_required -> "the phone number is empty"
        R.string.error_phone_invalid -> "the phone number is not valid"
        R.string.error_email_invalid -> "the email address is not valid"
        else -> "a field is not valid"
    }

    private fun parseBirthday(text: String): LocalDate? {
        if (text.isBlank() || text.equals("none", ignoreCase = true)) return null
        val date = try {
            LocalDate.parse(text.trim())
        } catch (e: DateTimeParseException) {
            throw ToolError("The birthday must look like 2001-04-23")
        }
        if (date.isAfter(today())) throw ToolError("A birthday cannot be in the future")
        return date
    }

    private fun groupIdFor(groups: List<Group>, name: String): Long? {
        if (name.trim().equals("none", ignoreCase = true)) return null
        return groups.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.id
            ?: throw ToolError("There is no group called \"$name\". The groups are: ${groups.joinToString { it.name }}")
    }

    private fun JsonObject.requireString(key: String): String =
        optString(key)?.takeIf { it.isNotBlank() } ?: throw ToolError("$key is required")

    private fun samePhone(first: String, second: String): Boolean {
        val digits = first.filter { it.isDigit() }
        return digits.isNotEmpty() && digits == second.filter { it.isDigit() }
    }

    private fun Contact.toJson(groupNames: Map<Long, String>): JsonObject = buildJsonObject {
        put("id", id)
        put("name", name)
        put("phone", phone)
        if (email.isNotBlank()) put("email", email)
        if (city.isNotBlank()) put("city", city)
        birthday?.let { put("birthday", it.toString()) }
        groupId?.let { groupNames[it] }?.let { put("group", it) }
        put("favorite", isFavorite)
    }

    /** A wrong argument from the model; it becomes {"ok": false, "error": ...} so the model can fix it. */
    private class ToolError(message: String) : Exception(message)

    companion object {
        const val SEARCH = "search_contacts"
        const val LIST_GROUPS = "list_groups"
        const val ADD = "add_contact"
        const val UPDATE = "update_contact"
        const val DELETE = "delete_contact"
        const val CALL = "call_contact"
        const val SMS = "send_sms"
        const val EMAIL = "send_email"
        const val MAP = "show_on_map"
        const val OPEN = "open_contact"
        private const val MAX_RESULTS = 25
    }
}

// ----- Small helpers for building the JSON answers and schemas -----

private fun success(fill: JsonObjectBuilder.() -> Unit = {}): JsonObject = buildJsonObject {
    put("ok", true)
    fill()
}

private fun failure(error: String): JsonObject = buildJsonObject {
    put("ok", false)
    put("error", error)
}

private fun objectSchema(required: List<String>, vararg properties: Pair<String, JsonObject>): JsonObject =
    buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { properties.forEach { (name, schema) -> put(name, schema) } }
        if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(it) } }
    }

private fun idOnly(): JsonObject =
    objectSchema(listOf("id"), "id" to integerParameter("The contact's id, from search_contacts"))

private fun parameter(type: String, description: String): JsonObject = buildJsonObject {
    put("type", type)
    put("description", description)
}

private fun stringParameter(description: String) = parameter("string", description)

private fun integerParameter(description: String) = parameter("integer", description)

private fun booleanParameter(description: String) = parameter("boolean", description)

// ----- Reading the model's arguments safely (it may send 3, 3.0 or "3") -----

private fun JsonObject.optString(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.optBoolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.optLong(key: String): Long? {
    val text = optString(key) ?: return null
    return text.toLongOrNull() ?: text.toDoubleOrNull()?.toLong()
}
