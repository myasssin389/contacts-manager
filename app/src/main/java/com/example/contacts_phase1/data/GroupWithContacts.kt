package com.example.contacts_phase1.data

import androidx.room.Embedded
import androidx.room.Relation

/**
 * A group together with all its contacts, read in one query (Lab 4's MovieWithActors).
 * @Embedded copies the group's columns in; @Relation fetches every contact whose groupId is this group's id.
 */
data class GroupWithContacts(
    @Embedded val group: Group,
    @Relation(parentColumn = "id", entityColumn = "groupId")
    val contacts: List<Contact>,
)
