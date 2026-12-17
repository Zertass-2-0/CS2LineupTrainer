package com.example.cs2lineuptrainer.domain

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {

    @Test
    fun email_validAndInvalid() {
        assertNull(validateEmail("player@example.com"))
        assertNull(validateEmail("  player@example.com  "))
        listOf("", "   ", "player", "player@", "@example.com", "a b@example.com", "player@example").forEach {
            assertNotNull("'$it'", validateEmail(it))
        }
    }

    @Test
    fun password_needsMinimumLength() {
        assertNotNull(validatePassword(""))
        assertNotNull(validatePassword("12345"))
        assertNull(validatePassword("123456"))
    }

    @Test
    fun name_isOptionalButLimited() {
        assertNull(validateName(""))
        assertNull(validateName("Misha"))
        assertNotNull(validateName("x".repeat(MAX_NAME_LENGTH + 1)))
    }
}
