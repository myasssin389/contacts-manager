package com.example.contacts_phase1.util

/**
 * The phone and email rules from android.util.Patterns, written as Kotlin Regex.
 * android.util.Patterns does not exist when unit tests run on the computer (the Android classes
 * there are empty stubs), so code that uses these Regex objects can be tested with plain JUnit.
 */
object TextPatterns {

    /** An email address such as sara@example.com. */
    val EMAIL = Regex(
        "[a-zA-Z0-9+._%\\-]{1,256}" +
            "@" +
            "[a-zA-Z0-9][a-zA-Z0-9\\-]{0,64}" +
            "(\\.[a-zA-Z0-9][a-zA-Z0-9\\-]{0,25})+"
    )

    /** A phone number such as +20 100 123 4567 or (02) 2345-6789: digits, spaces, dots and dashes. */
    val PHONE = Regex(
        "(\\+[0-9]+[\\- .]*)?" +
            "(\\([0-9]+\\)[\\- .]*)?" +
            "([0-9][0-9\\- .]+[0-9])"
    )
}
