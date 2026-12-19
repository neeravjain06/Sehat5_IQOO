package com.team1032.sehat5.link

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

sealed class LinkError : Exception() {
    object NotAnUpdate : LinkError()
    object WrongCode : LinkError()
}

/** Sealed update file: MAGIC(4) | linkId(16 hex) | iv(12) | AES-GCM ciphertext+tag. First 32 bytes are the AAD. */
object LinkFile {
    const val MAGIC = "S5L1"
    private const val ID_LEN = 16
    private const val IV_LEN = 12
    private const val HEAD = 4 + ID_LEN + IV_LEN // 32
    private const val TAG_BITS = 128
    private const val MIN = HEAD + TAG_BITS / 8 // 48

    fun linkId(key: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(key).take(8).joinToString("") { "%02x".format(it) }

    fun seal(key: ByteArray, plain: ByteArray, rnd: SecureRandom = SecureRandom()): ByteArray {
        val iv = ByteArray(IV_LEN).also { rnd.nextBytes(it) }
        val head = (MAGIC + linkId(key)).toByteArray(Charsets.US_ASCII) + iv
        val c = cipher(Cipher.ENCRYPT_MODE, key, iv).apply { updateAAD(head) }
        return head + c.doFinal(plain)
    }

    fun peekLinkId(file: ByteArray): String? =
        if (isUpdate(file)) String(file, 4, ID_LEN, Charsets.US_ASCII) else null

    fun open(key: ByteArray, file: ByteArray): ByteArray {
        val id = peekLinkId(file) ?: throw LinkError.NotAnUpdate
        if (id != linkId(key)) throw LinkError.WrongCode
        val c = cipher(Cipher.DECRYPT_MODE, key, file.copyOfRange(4 + ID_LEN, HEAD))
        c.updateAAD(file, 0, HEAD)
        try {
            return c.doFinal(file, HEAD, file.size - HEAD)
        } catch (e: AEADBadTagException) {
            throw LinkError.WrongCode
        }
    }

    private fun isUpdate(file: ByteArray) =
        file.size >= MIN && String(file, 0, 4, Charsets.US_ASCII) == MAGIC

    private fun cipher(mode: Int, key: ByteArray, iv: ByteArray) =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv)) }
}
