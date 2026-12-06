package com.nicolastorreio.logme.security

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class WrongPassphraseException : Exception()

/** Wraps a secret with a key derived from a passphrase: PBKDF2-HMAC-SHA256, then AES-256-GCM. Plain JCA, no Android. */
object PassphraseCrypto {
    const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256

    fun newSalt(): ByteArray = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }

    /** Returns the IV followed by the ciphertext. */
    fun wrap(secret: ByteArray, passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt, iterations))
        return cipher.iv + cipher.doFinal(secret)
    }

    /** @throws WrongPassphraseException when the passphrase isn't the one given to [wrap]. */
    fun unwrap(wrapped: ByteArray, passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            deriveKey(passphrase, salt, iterations),
            GCMParameterSpec(TAG_BITS, wrapped, 0, IV_SIZE),
        )
        return try {
            cipher.doFinal(wrapped, IV_SIZE, wrapped.size - IV_SIZE)
        } catch (e: AEADBadTagException) {
            throw WrongPassphraseException()
        }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
