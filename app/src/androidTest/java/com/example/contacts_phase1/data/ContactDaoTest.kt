package com.example.contacts_phase1.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test (src/androidTest, Lab 6): runs on a phone or emulator against a real Room
 * database that lives only in memory, so the app's own contacts are never touched.
 */
@RunWith(AndroidJUnit4::class)
class ContactDaoTest {

    private lateinit var database: ContactsDatabase
    private lateinit var dao: ContactDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ContactsDatabase::class.java).build()
        dao = database.contactDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertedContacts_comeBackSortedByName() = runBlocking<Unit> {
        dao.insert(Contact(name = "sara", phone = "0100 123 4567"))
        dao.insert(Contact(name = "Omar", phone = "0122 555 0101"))

        val names = dao.getAll().first().map { it.name }

        assertEquals(listOf("Omar", "sara"), names)
    }

    @Test
    fun search_matchesPartOfTheNameOrPhone() = runBlocking<Unit> {
        dao.insert(Contact(name = "Sara Ahmed", phone = "0100 123 4567"))
        dao.insert(Contact(name = "Omar Khaled", phone = "0122 555 0101"))

        assertEquals("Sara Ahmed", dao.search("ahm").first().single().name)
        assertEquals("Omar Khaled", dao.search("555").first().single().name)
    }

    @Test
    fun updateAndDelete_changeTheRow() = runBlocking<Unit> {
        val id = dao.insert(Contact(name = "Sara", phone = "0100 123 4567"))

        dao.update(Contact(id = id, name = "Sara Ahmed", phone = "0100 123 4567", city = "Cairo"))
        assertEquals("Cairo", dao.findById(id)?.city)

        dao.delete(dao.findById(id)!!)
        assertNull(dao.findById(id))
    }

    @Test
    fun groupWithContacts_bringsEachGroupsMembers() = runBlocking<Unit> {
        val work = dao.insertGroup(Group(name = "Work"))
        val family = dao.insertGroup(Group(name = "Family"))
        dao.insert(Contact(name = "Omar", phone = "0122 555 0101", groupId = work))
        dao.insert(Contact(name = "Mona", phone = "0111 222 3333", groupId = work))

        val groups = dao.getGroupsWithContacts()

        assertEquals(2, groups.first { it.group.id == work }.contacts.size)
        assertTrue(groups.first { it.group.id == family }.contacts.isEmpty())
    }

    @Test
    fun deletingAGroup_keepsItsContacts() = runBlocking<Unit> {
        val work = dao.insertGroup(Group(name = "Work"))
        val id = dao.insert(Contact(name = "Omar", phone = "0122 555 0101", groupId = work))

        // There is no "delete group" screen, so the test uses SQL directly.
        database.openHelper.writableDatabase.execSQL("DELETE FROM contact_groups WHERE id = $work")

        // The foreign key uses SET_NULL: the contact stays, without a group.
        val omar = dao.findById(id)
        assertEquals("Omar", omar?.name)
        assertNull(omar?.groupId)
    }
}
