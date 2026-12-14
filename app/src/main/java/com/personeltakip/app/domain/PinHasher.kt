package com.personeltakip.app.domain

import java.security.MessageDigest

object PinHasher {
    fun hash(rawPin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(rawPin.trim().toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verify(rawPin: String, expectedHash: String): Boolean {
        if (rawPin.isBlank() || expectedHash.isBlank()) return false
        return hash(rawPin) == expectedHash
    }
}
