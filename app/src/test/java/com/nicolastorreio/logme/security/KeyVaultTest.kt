package com.nicolastorreio.logme.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The Android Keystore key is replaced by a plain AES key: what is tested is the vault's own logic
 * (two layers, file format), not the Keystore.
 */
class KeyVaultTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val iterations = 1_000
    private val deviceKey: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private fun encryptCipher(key: SecretKey = deviceKey): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }

    private fun decryptCipher(iv: ByteArray, key: SecretKey = deviceKey): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }

    private fun newVault() = KeyVault(File(folder.root, "vault.bin"))

    @Test
    fun `the key comes back with the passphrase and the device key`() {
        val vault = newVault()
        assertFalse(vault.exists())

        val created = vault.create("correct horse".toCharArray(), encryptCipher(), iterations)

        assertTrue(vault.exists())
        assertEquals(KeyVault.DATABASE_KEY_SIZE, created.size)
        val reopened = newVault()
        assertArrayEquals(created, reopened.open("correct horse".toCharArray(), decryptCipher(reopened.keystoreIv())))
    }

    @Test
    fun `a wrong passphrase is refused`() {
        val vault = newVault()
        vault.create("correct horse".toCharArray(), encryptCipher(), iterations)

        assertThrows(WrongPassphraseException::class.java) {
            vault.open("correct horsf".toCharArray(), decryptCipher(vault.keystoreIv()))
        }
    }

    @Test
    fun `the right passphrase is not enough without the device key`() {
        val vault = newVault()
        vault.create("correct horse".toCharArray(), encryptCipher(), iterations)
        val otherDeviceKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        assertThrows(AEADBadTagException::class.java) {
            vault.open("correct horse".toCharArray(), decryptCipher(vault.keystoreIv(), otherDeviceKey))
        }
    }

    @Test
    fun `the stored file does not contain the key`() {
        val file = File(folder.root, "vault.bin")
        val created = KeyVault(file).create("correct horse".toCharArray(), encryptCipher(), iterations)

        val stored = file.readBytes()
        val found = (0..stored.size - created.size).any { start ->
            created.indices.all { stored[start + it] == created[it] }
        }
        assertFalse(found)
    }

    @Test
    fun `each vault gets its own key`() {
        val first = KeyVault(File(folder.root, "a.bin")).create("p".toCharArray(), encryptCipher(), iterations)
        val second = KeyVault(File(folder.root, "b.bin")).create("p".toCharArray(), encryptCipher(), iterations)
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun `delete removes the vault`() {
        val vault = newVault()
        vault.create("p".toCharArray(), encryptCipher(), iterations)
        vault.delete()
        assertFalse(vault.exists())
    }

    @Test
    fun `the sqlcipher raw key is the hex of the key between quotes`() {
        val key = ByteArray(KeyVault.DATABASE_KEY_SIZE) { it.toByte() }
        val expected = "x'" + key.joinToString("") { "%02x".format(it) } + "'"
        assertEquals(expected, String(SqlCipherKey.fromRawKey(key), Charsets.US_ASCII))
        assertEquals("x'ff", String(SqlCipherKey.fromRawKey(ByteArray(32) { -1 }), Charsets.US_ASCII).take(4))
    }
}
