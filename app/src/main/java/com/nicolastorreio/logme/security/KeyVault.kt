package com.nicolastorreio.logme.security

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher

/**
 * Stores the database key wrapped twice: first with a key derived from the passphrase, then with the
 * Android Keystore key that only biometrics release. Both are needed to get the key back.
 *
 * The Keystore layer comes as a [Cipher] already initialised with [BiometricKey] and authenticated by
 * BiometricPrompt, so this class has no Android dependency.
 */
class KeyVault(private val file: File) {

    fun exists(): Boolean = file.exists()

    fun delete() {
        file.delete()
    }

    /** Creates a new database key, stores it wrapped, and returns it. [keystoreCipher] is in encrypt mode. */
    fun create(passphrase: CharArray, keystoreCipher: Cipher, iterations: Int = ITERATIONS): ByteArray {
        val databaseKey = ByteArray(DATABASE_KEY_SIZE).also { SecureRandom().nextBytes(it) }
        val salt = PassphraseCrypto.newSalt()
        val passphraseWrapped = PassphraseCrypto.wrap(databaseKey, passphrase, salt, iterations)
        val wrapped = keystoreCipher.doFinal(passphraseWrapped)
        write(Content(iterations, salt, keystoreCipher.iv, wrapped))
        return databaseKey
    }

    /** The IV needed to initialise the Keystore cipher in decrypt mode before [open]. */
    fun keystoreIv(): ByteArray = read().keystoreIv

    /**
     * Returns the database key. [keystoreCipher] is in decrypt mode with [keystoreIv].
     * @throws WrongPassphraseException
     */
    fun open(passphrase: CharArray, keystoreCipher: Cipher): ByteArray {
        val content = read()
        val passphraseWrapped = keystoreCipher.doFinal(content.wrappedKey)
        return PassphraseCrypto.unwrap(passphraseWrapped, passphrase, content.salt, content.iterations)
    }

    private class Content(val iterations: Int, val salt: ByteArray, val keystoreIv: ByteArray, val wrappedKey: ByteArray)

    private fun write(content: Content) {
        val temp = File(file.parentFile, file.name + ".tmp")
        DataOutputStream(temp.outputStream()).use { out ->
            out.writeInt(FORMAT_VERSION)
            out.writeInt(content.iterations)
            for (bytes in listOf(content.salt, content.keystoreIv, content.wrappedKey)) {
                out.writeInt(bytes.size)
                out.write(bytes)
            }
        }
        if (!temp.renameTo(file)) error("can't write the key vault")
    }

    private fun read(): Content = DataInputStream(file.inputStream()).use { input ->
        check(input.readInt() == FORMAT_VERSION) { "unknown key vault format" }
        val iterations = input.readInt()
        fun bytes() = ByteArray(input.readInt()).also { input.readFully(it) }
        Content(iterations, bytes(), bytes(), bytes())
    }

    companion object {
        const val DATABASE_KEY_SIZE = 32
        const val ITERATIONS = 300_000
        private const val FORMAT_VERSION = 1
    }
}
