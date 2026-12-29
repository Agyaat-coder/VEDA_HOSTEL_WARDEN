package com.devesh.vedahostelwarden.data.util

import java.security.SecureRandom
import java.util.Random

object HostelCodeGenerator {

    private const val RANDOM_CHARSET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DEFAULT_PREFIX = "VEDA"
    private const val MAX_PREFIX_LENGTH = 6
    private const val SUFFIX_LENGTH = 4

    val HOSTEL_CODE_REGEX = Regex("^[A-Z0-9_-]{4,32}$")

    private val defaultRandom = SecureRandom()

    /**
     * Generates a Spark-safe uppercase hostel join code derived from the hostel name
     * prefix (up to 6 alphanumeric chars) plus 4 unambiguous random chars (no 0/O/1/I).
     * Always matches ^[A-Z0-9_-]{4,32}$.
     */
    fun generate(hostelName: String, random: Random = defaultRandom): String {
        val prefix = buildPrefix(hostelName)
        val suffix = buildString(SUFFIX_LENGTH) {
            repeat(SUFFIX_LENGTH) {
                append(RANDOM_CHARSET[random.nextInt(RANDOM_CHARSET.length)])
            }
        }
        return (prefix + suffix).take(32)
    }

    fun buildPrefix(hostelName: String): String {
        val cleaned = hostelName
            .uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(MAX_PREFIX_LENGTH)
        return cleaned.ifEmpty { DEFAULT_PREFIX }
    }

    fun normalize(code: String): String = code.trim().uppercase()

    fun isValid(code: String): Boolean = HOSTEL_CODE_REGEX.matches(normalize(code))
}
