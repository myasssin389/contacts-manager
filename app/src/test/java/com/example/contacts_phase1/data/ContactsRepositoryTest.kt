package com.example.contacts_phase1.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any

/**
 * Mockito tests (Lab 6): the DAO is a mock, so the repository is tested without a real database.
 * runBlocking lets the tests call suspend functions; <Unit> makes each test return nothing, as JUnit requires.
 */
class ContactsRepositoryTest {

    @Mock
    private lateinit var dao: ContactDao

    // JUnit rule: a temporary folder for the photo files, deleted after each test.
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var mocks: AutoCloseable
    private lateinit var repository: ContactsRepository

    private val sara = Contact(id = 5, name = "Sara Ahmed", phone = "0100 123 4567")

    @Before
    fun setUp() {
        // Creates the @Mock fields before each test.
        mocks = MockitoAnnotations.openMocks(this)
        repository = ContactsRepository(dao)
    }

    @After
    fun tearDown() {
        mocks.close()
    }

    @Test
    fun search_blankQuery_readsAllContacts() = runBlocking<Unit> {
        `when`(dao.getAll()).thenReturn(flowOf(listOf(sara)))

        val result = repository.search("   ").first()

        assertEquals(listOf(sara), result)
        verify(dao, never()).search(any())
    }

    @Test
    fun search_query_isTrimmedBeforeSearching() = runBlocking<Unit> {
        `when`(dao.search("sara")).thenReturn(flowOf(listOf(sara)))

        val result = repository.search("  sara ").first()

        assertEquals(listOf(sara), result)
        verify(dao).search("sara")
    }

    @Test
    fun save_newContact_isInserted() = runBlocking<Unit> {
        val newContact = sara.copy(id = 0)
        `when`(dao.insert(newContact)).thenReturn(7L)

        val id = repository.save(newContact)

        assertEquals(7L, id)
        verify(dao).insert(newContact)
        verify(dao, never()).update(any())
    }

    @Test
    fun save_newPhoto_updatesAndDeletesTheOldPhotoFile() = runBlocking<Unit> {
        val oldPhoto = folder.newFile("old.jpg")
        val newPhoto = folder.newFile("new.jpg")
        `when`(dao.findById(sara.id)).thenReturn(sara.copy(photoPath = oldPhoto.path))

        val id = repository.save(sara.copy(photoPath = newPhoto.path))

        assertEquals(sara.id, id)
        verify(dao).update(sara.copy(photoPath = newPhoto.path))
        assertFalse(oldPhoto.exists())
        assertTrue(newPhoto.exists())
    }

    @Test
    fun save_samePhoto_keepsTheFile() = runBlocking<Unit> {
        val photo = folder.newFile("photo.jpg")
        val withPhoto = sara.copy(photoPath = photo.path)
        `when`(dao.findById(sara.id)).thenReturn(withPhoto)

        repository.save(withPhoto.copy(city = "Cairo"))

        assertTrue(photo.exists())
    }

    @Test
    fun delete_removesTheContactAndItsPhoto() = runBlocking<Unit> {
        val photo = folder.newFile("photo.jpg")
        val withPhoto = sara.copy(photoPath = photo.path)

        repository.delete(withPhoto)

        verify(dao).delete(withPhoto)
        assertFalse(photo.exists())
    }

    @Test
    fun allContacts_readsTheListOnce() = runBlocking<Unit> {
        `when`(dao.getAllOnce()).thenReturn(listOf(sara))

        assertEquals(listOf(sara), repository.allContacts())
    }
}
