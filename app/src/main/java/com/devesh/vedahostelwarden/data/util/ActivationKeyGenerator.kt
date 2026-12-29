package com.devesh.vedahostelwarden.data.util

import java.security.MessageDigest
import java.security.SecureRandom

object ActivationKeyGenerator {

    private const val ALPHANUMERIC_CHARSET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    private const val PREFIX = "VEDA"
    private const val SUFFIX_LENGTH = 6

    private val random = SecureRandom()

    fun generatePlaintextKey(): String {
        val sb = StringBuilder(PREFIX)
        for (i in 0 until SUFFIX_LENGTH) {
            val idx = random.nextInt(ALPHANUMERIC_CHARSET.length)
            sb.append(ALPHANUMERIC_CHARSET[idx])
        }
        return sb.toString()
    }

    fun hashKey(plaintextKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(plaintextKey.trim().uppercase().toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
