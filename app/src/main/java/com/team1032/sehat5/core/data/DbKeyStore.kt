package com.team1032.sehat5.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The database passphrase: 32 random bytes made once, wrapped with an AES-GCM key that never
 * leaves the Android Keystore (TECH_STACK §7.7). The wrapped blob is a private file
 * (iv length, iv, ciphertext); backup is off app-wide, so it never leaves the phone.
 */
class DbKeyStore(context: Context) {
    private val file = File(context.noBackupFilesDir, "db.key")

    fun passphrase(): ByteArray {
        if (file.exists()) return unwrap(file.readBytes())
        val pass = ByteArray(32).also { SecureRandom().nextBytes(it) }
        file.writeBytes(wrap(pass))
        return pass
    }

    /** Delete-all: forget the wrapped passphrase and the Keystore key. The old DB becomes unreadable. */
    fun destroy() {
        file.delete()
        keyStore().deleteEntry(ALIAS)
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(): SecretKey {
        (keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun wrap(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val iv = c.iv
        return byteArrayOf(iv.size.toByte()) + iv + c.doFinal(plain)
    }

    private fun unwrap(blob: ByteArray): ByteArray {
        val ivLen = blob[0].toInt()
        val iv = blob.copyOfRange(1, 1 + ivLen)
        val c = Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
        return c.doFinal(blob.copyOfRange(1 + ivLen, blob.size))
    }

    private companion object {
        const val ALIAS = "sehat5_db_key"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
