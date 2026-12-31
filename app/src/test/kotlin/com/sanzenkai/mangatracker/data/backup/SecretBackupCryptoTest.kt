package com.sanzenkai.mangatracker.data.backup

import java.security.GeneralSecurityException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SecretBackupCryptoTest {
    @Test
    fun encryptedBackupCanOnlyBeDecodedWithItsPassword() {
        val ciphertext = SecretBackupCrypto.encrypt("""{"secret":"entry"}""", "private-passphrase")

        assertNotEquals("""{"secret":"entry"}""", ciphertext)
        assertNotEquals(
            ciphertext,
            SecretBackupCrypto.encrypt("""{"secret":"entry"}""", "private-passphrase"),
        )
        assertEquals(
            """{"secret":"entry"}""",
            SecretBackupCrypto.decrypt(ciphertext, "private-passphrase"),
        )
        assertThrows(GeneralSecurityException::class.java) {
            SecretBackupCrypto.decrypt(ciphertext, "another-passphrase")
        }
    }

    @Test
    fun encryptionRejectsShortPasswords() {
        assertThrows(IllegalArgumentException::class.java) {
            SecretBackupCrypto.encrypt("private data", "short")
        }
    }
}
