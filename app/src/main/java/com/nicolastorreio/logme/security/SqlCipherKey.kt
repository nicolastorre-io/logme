package com.nicolastorreio.logme.security

/** SQLCipher raw key syntax, `x'<64 hex digits>'`: the 32 bytes are used as the key itself, with no derivation. */
object SqlCipherKey {
    private const val HEX = "0123456789abcdef"

    /** Built as bytes, never as a String, so it can be wiped. */
    fun fromRawKey(key: ByteArray): ByteArray {
        require(key.size == KeyVault.DATABASE_KEY_SIZE) { "the database key must be 32 bytes" }
        val out = ByteArray(key.size * 2 + 3)
        out[0] = 'x'.code.toByte()
        out[1] = '\''.code.toByte()
        key.forEachIndexed { i, byte ->
            out[2 + i * 2] = HEX[(byte.toInt() shr 4) and 0x0F].code.toByte()
            out[3 + i * 2] = HEX[byte.toInt() and 0x0F].code.toByte()
        }
        out[out.size - 1] = '\''.code.toByte()
        return out
    }
}
