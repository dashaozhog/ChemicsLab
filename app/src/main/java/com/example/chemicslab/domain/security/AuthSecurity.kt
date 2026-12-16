package com.example.chemicslab.domain.security

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure JVM salted SHA-256 password hasher (no Android dependencies).
 */
object PasswordHasher {
    private val random = SecureRandom()

    fun hash(password: String): String {
        val salt = ByteArray(16)
        random.nextBytes(salt)
        val saltHex = salt.toHex()
        val digestHex = sha256Hex(saltHex, password)
        return "$saltHex:$digestHex"
    }

    fun verify(password: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        val expected = sha256Hex(parts[0], password)
        return constantTimeEquals(expected, parts[1])
    }

    private fun sha256Hex(saltHex: String, password: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$saltHex:$password".toByteArray(Charsets.UTF_8))
        return bytes.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}

/**
 * Generates 6-character alphanumeric class invite codes avoiding ambiguous characters (0/O, 1/I).
 */
object InviteCodeGenerator {
    const val CHARSET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LENGTH = 6
    private val secureRandom = SecureRandom()

    fun generate(nextInt: (Int) -> Int = { bound -> secureRandom.nextInt(bound) }): String =
        buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(CHARSET[nextInt(CHARSET.length)])
            }
        }

    fun normalize(raw: String): String =
        raw.trim().uppercase().replace("-", "").replace(" ", "")
}
