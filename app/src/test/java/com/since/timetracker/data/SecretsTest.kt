package com.since.timetracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretsTest {
    @Test
    fun hashesAreSaltedAndNeverContainTheSecret() {
        val first = SecurityQuestions.create("pet", "Rex")
        val second = SecurityQuestions.create("pet", "Rex")
        assertNotEquals(first.salt, second.salt)
        assertNotEquals(first.hash, second.hash)
        assertFalse(first.toString().contains("rex", ignoreCase = true))
    }

    @Test
    fun pinHashOnlyMatchesTheSamePin() {
        val salt = Secrets.newSalt()
        val hash = Secrets.hash("1234", salt)
        assertTrue(Secrets.verify("1234", salt, hash))
        assertFalse(Secrets.verify("1235", salt, hash))
        assertFalse(Secrets.verify("1234", Secrets.newSalt(), hash))
    }

    @Test
    fun answersIgnoreCaseAndSpacingButAllMustBeRight() {
        val stored = listOf(
            SecurityQuestions.create("pet", "Rex"),
            SecurityQuestions.create("street", "Rue de  Paris")
        )
        assertTrue(SecurityQuestions.verify(stored, listOf(" REX ", "rue de paris")))
        assertFalse(SecurityQuestions.verify(stored, listOf("rex", "rue de lyon")))
        assertFalse(SecurityQuestions.verify(stored, listOf("rue de paris", "rex")))
        assertFalse(SecurityQuestions.verify(stored, listOf("rex")))
        assertFalse(SecurityQuestions.verify(emptyList(), emptyList()))
    }

    @Test
    fun waitsGrowAfterRepeatedFailures() {
        val seconds = (0..12).map { AttemptPolicy.delayMillis(it) / 1000 }
        assertEquals(listOf<Long>(0, 0, 0, 0, 0, 30, 60, 300, 900, 3600, 3600, 3600, 3600), seconds)
    }
}
