package com.example.contacts_phase1.ui.edit

import com.example.contacts_phase1.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plain JUnit tests (Lab 6) for the rules of the add/edit form, which the assistant uses too. */
class ContactValidatorTest {

    @Test
    fun validContact_hasNoErrors() {
        val errors = ContactValidator.validate("Sara Ahmed", "+20 100 123 4567", "sara@example.com")

        assertFalse(errors.hasErrors)
        assertNull(errors.name)
        assertNull(errors.phone)
        assertNull(errors.email)
    }

    @Test
    fun blankName_isRequired() {
        val errors = ContactValidator.validate("   ", "0100 123 4567", "")

        assertEquals(R.string.error_name_required, errors.name)
        assertTrue(errors.hasErrors)
    }

    @Test
    fun blankPhone_isRequired() {
        assertEquals(R.string.error_phone_required, ContactValidator.validate("Sara", "", "").phone)
    }

    @Test
    fun lettersInPhone_areInvalid() {
        assertEquals(R.string.error_phone_invalid, ContactValidator.validate("Sara", "call me", "").phone)
    }

    @Test
    fun commonPhoneFormats_areValid() {
        listOf("01001234567", "+20 100 123 4567", "(02) 2345-6789", "0100.123.4567").forEach { phone ->
            assertNull("$phone should be valid", ContactValidator.validate("Sara", phone, "").phone)
        }
    }

    @Test
    fun email_isOptional() {
        assertNull(ContactValidator.validate("Sara", "0100 123 4567", "").email)
    }

    @Test
    fun badEmail_isInvalid() {
        listOf("sara", "sara@", "sara@example", "@example.com").forEach { email ->
            assertEquals("$email should be invalid", R.string.error_email_invalid, ContactValidator.validate("Sara", "0100", email).email)
        }
    }
}
