package com.since.timetracker.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted, deliberately slow hashes for the PIN and the security answers. Neither is ever stored in
 * readable form. Hashing takes a noticeable moment, so call it off the main thread.
 */
object Secrets {
    private const val PREFIX = "pbkdf2:"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()

    fun hash(secret: String, salt: String): String {
        // The SHA-256 variant only exists from Android 8, and this app supports Android 7
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        val spec = PBEKeySpec(secret.toCharArray(), salt.toByteArray(Charsets.UTF_8), ITERATIONS, KEY_BITS)
        return try {
            PREFIX + factory.generateSecret(spec).encoded.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(secret: String, salt: String, expected: String): Boolean {
        if (secret.isEmpty() || !isCurrent(expected)) return false
        return sameText(hash(secret, salt), expected)
    }

    /** False for the quick hashes that version 1.3.0 and older stored. */
    fun isCurrent(hash: String): Boolean = hash.startsWith(PREFIX)

    /** Compares in constant time, so timing reveals nothing about the stored value. */
    fun sameText(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    /** Capitals and extra spaces don't matter when an answer is typed again months later. */
    fun normalizeAnswer(answer: String): String =
        Normalizer.normalize(answer, Normalizer.Form.NFKC)
            .trim()
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(Locale.US, it) }
}

/** One chosen question with the hash of its answer. */
data class SecurityAnswer(val questionId: String, val salt: String, val hash: String)

object SecurityQuestions {
    const val REQUIRED = 2
    const val MIN_ANSWER_LENGTH = 2

    /** The ids are stored, so never reuse or rename them. */
    val ALL = linkedMapOf(
        "pet" to "What was the name of your first pet?",
        "street" to "What street did you grow up on?",
        "teacher" to "Who was your favorite teacher?",
        "friend" to "Who was your best friend as a child?",
        "job" to "Where was your first job?",
        "toy" to "What was your favorite toy as a child?",
        "trip" to "Where was your first trip abroad?",
        "book" to "What was the first book you loved?"
    )

    fun create(questionId: String, answer: String): SecurityAnswer {
        val salt = Secrets.newSalt()
        return SecurityAnswer(questionId, salt, Secrets.hash(Secrets.normalizeAnswer(answer), salt))
    }

    /** Every answer must be right. Always checks all of them, so timing doesn't show which was wrong. */
    fun verify(stored: List<SecurityAnswer>, answers: List<String>): Boolean {
        if (stored.size < REQUIRED || stored.size != answers.size) return false
        return stored.zip(answers)
            .map { (s, a) -> Secrets.verify(Secrets.normalizeAnswer(a), s.salt, s.hash) }
            .all { it }
    }
}
