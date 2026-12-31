package com.foliopulse.android.platform.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class SecretVaultTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun generatesSealsPersistsAndReloads32ByteDatabaseKey() {
        val keyDir = tempFolder.newFolder("sync_keys")
        val wrapper = SoftwareAesGcmKeyWrapper(ByteArray(32) { 0x11 })
        val vault = FileBackedSecretVault(keyDir, wrapper)

        assertFalse(vault.hasDatabaseKey())
        val created = vault.getOrCreateDatabaseKey()
        assertEquals(SecretVault.DATABASE_KEY_BYTES, created.size)
        assertTrue(vault.hasDatabaseKey())

        // Raw file on disk must be ciphertext, never equal to plaintext DEK.
        val sealedBytes = File(keyDir, FileBackedSecretVault.DEFAULT_DEK_FILE_NAME).readBytes()
        assertFalse(sealedBytes.contentEquals(created))

        val reloaded = vault.getOrCreateDatabaseKey()
        assertArrayEquals(created, reloaded)
    }

    @Test
    fun failsClosedOnWrongMasterKeyOrCorruptedDekFileAndSupportsExplicitReset() {
        val keyDir = tempFolder.newFolder("sync_keys_fail_closed")
        val wrapperA = SoftwareAesGcmKeyWrapper(ByteArray(32) { 0x22 })
        val wrapperB = SoftwareAesGcmKeyWrapper(ByteArray(32) { 0x33 })

        val vaultA = FileBackedSecretVault(keyDir, wrapperA)
        vaultA.getOrCreateDatabaseKey()

        // Different master key (simulating keystore invalidation) must fail closed.
        val vaultB = FileBackedSecretVault(keyDir, wrapperB)
        try {
            vaultB.getOrCreateDatabaseKey()
            fail("Expected SecretVaultException for mismatched master key")
        } catch (_: SecretVaultException) {
            // Expected
        }

        // Corrupted sealed blob must also fail closed.
        val dekFile = File(keyDir, FileBackedSecretVault.DEFAULT_DEK_FILE_NAME)
        val corrupted = dekFile.readBytes().also { it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0xFF).toByte() }
        dekFile.writeBytes(corrupted)
        try {
            vaultA.getOrCreateDatabaseKey()
            fail("Expected SecretVaultException for tampered DEK file")
        } catch (_: SecretVaultException) {
            // Expected
        }

        // Explicit reset allows cleanly provisioning a new DEK.
        vaultA.resetDatabaseKey()
        assertFalse(vaultA.hasDatabaseKey())
        val fresh = vaultA.getOrCreateDatabaseKey()
        assertEquals(SecretVault.DATABASE_KEY_BYTES, fresh.size)
    }

    private class SoftwareAesGcmKeyWrapper(rawKey: ByteArray) : KeyWrapper {
        private val keySpec = SecretKeySpec(rawKey, "AES")
        private val rng = SecureRandom()

        override fun wrap(plaintext: ByteArray): ByteArray {
            val iv = ByteArray(12).also(rng::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(128, iv))
            val ct = cipher.doFinal(plaintext)
            return byteArrayOf(iv.size.toByte()) + iv + ct
        }

        override fun unwrap(sealed: ByteArray): ByteArray {
            if (sealed.size < 1 + 12 + 16) throw SecretVaultException("truncated")
            val ivLen = sealed[0].toInt() and 0xFF
            val iv = sealed.copyOfRange(1, 1 + ivLen)
            val ct = sealed.copyOfRange(1 + ivLen, sealed.size)
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(128, iv))
                cipher.doFinal(ct)
            } catch (err: GeneralSecurityException) {
                throw SecretVaultException("decrypt failed", err)
            }
        }
    }
}
