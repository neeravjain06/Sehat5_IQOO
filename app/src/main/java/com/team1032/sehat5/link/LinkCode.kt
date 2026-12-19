package com.team1032.sehat5.link

import java.security.SecureRandom

/** One-time family link code: a 128-bit AES key as 26 Crockford base32 chars (4-4-4-4-4-4-2). */
object LinkCode {
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val KEY_BYTES = 16
    private const val CHARS = 26

    fun newKey(rnd: SecureRandom = SecureRandom()): ByteArray = ByteArray(KEY_BYTES).also { rnd.nextBytes(it) }

    fun format(key: ByteArray): String {
        require(key.size == KEY_BYTES)
        val sb = StringBuilder()
        var acc = 0
        var bits = 0
        for (b in key) {
            acc = (acc shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) { sb.append(ALPHABET[(acc shr (bits - 5)) and 31]); bits -= 5 }
            acc = acc and ((1 shl bits) - 1)
        }
        if (bits > 0) sb.append(ALPHABET[(acc shl (5 - bits)) and 31]) // zero-pad the last char
        return sb.chunked(4).joinToString("-")
    }

    fun parse(text: String): ByteArray? {
        val chars = text.uppercase().filter { it.isLetterOrDigit() }
            .map { when (it) { 'I', 'L' -> '1'; 'O' -> '0'; else -> it } }
        if (chars.size != CHARS) return null
        val out = ByteArray(KEY_BYTES)
        var acc = 0
        var bits = 0
        var n = 0
        for (c in chars) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) return null
            acc = (acc shl 5) or v
            bits += 5
            if (bits >= 8 && n < KEY_BYTES) { out[n++] = (acc shr (bits - 8)).toByte(); bits -= 8 }
            acc = acc and ((1 shl bits) - 1)
        }
        return out
    }
}
