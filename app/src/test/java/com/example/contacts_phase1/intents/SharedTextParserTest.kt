package com.example.contacts_phase1.intents

import org.junit.Assert.assertEquals
import org.junit.Test

/** Plain JUnit tests (Lab 6) for reading contact details out of text shared by another app (Lab 3). */
class SharedTextParserTest {

    @Test
    fun fullText_findsNamePhoneAndEmail() {
        val shared = SharedTextParser.parse("Sara Ahmed\n+20 100 123 4567\nsara@example.com")

        assertEquals(SharedContact(name = "Sara Ahmed", phone = "+20 100 123 4567", email = "sara@example.com"), shared)
    }

    @Test
    fun missingEmail_leavesItEmpty() {
        val shared = SharedTextParser.parse("Omar Khaled\n0122 555 0101")

        assertEquals("Omar Khaled", shared.name)
        assertEquals("0122 555 0101", shared.phone)
        assertEquals("", shared.email)
    }

    @Test
    fun name_isTheFirstLineWithoutDigitsOrAt() {
        val shared = SharedTextParser.parse("0100 123 4567\nsara@example.com\nSara Ahmed")

        assertEquals("Sara Ahmed", shared.name)
    }

    @Test
    fun longName_isCutTo60Characters() {
        val shared = SharedTextParser.parse("A".repeat(100))

        assertEquals(60, shared.name.length)
    }

    @Test
    fun emptyText_givesAnEmptyContact() {
        assertEquals(SharedContact(), SharedTextParser.parse(""))
    }
}
