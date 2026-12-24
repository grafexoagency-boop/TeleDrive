package com.drdisagree.teledrive.presentation.applock

import javax.crypto.Cipher

/** Desktop has no biometric Keystore; PIN unlock only. */
actual object AuthBoundKeyStore {
    actual fun available(): Boolean = false
    actual fun encryptCipher(alias: String): Cipher? = null
    actual fun decryptCipher(alias: String, wrapped: ByteArray): Cipher? = null
    actual fun ivOf(cipher: Cipher): ByteArray = cipher.iv
    actual fun delete(alias: String) = Unit
}
