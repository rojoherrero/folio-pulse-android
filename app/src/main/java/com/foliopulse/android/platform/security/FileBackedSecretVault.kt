package com.foliopulse.android.platform.security

import java.io.File
import java.io.IOException
import java.security.SecureRandom

/**
 * File-backed [SecretVault] storing an authenticated [KeyWrapper]-sealed 32-byte
 * Data Encryption Key (DEK) atomically inside the app-private key directory.
 */
class FileBackedSecretVault(
    private val keyStorageDir: File,
    private val keyWrapper: KeyWrapper,
    private val secureRandom: SecureRandom = SecureRandom(),
    private val dekFileName: String = DEFAULT_DEK_FILE_NAME,
) : SecretVault {

    private val lock = Any()

    private val dekFile: File
        get() = File(keyStorageDir, dekFileName)

    override fun hasDatabaseKey(): Boolean = synchronized(lock) {
        dekFile.isFile && dekFile.length() > 0L
    }

    override fun getOrCreateDatabaseKey(): ByteArray = synchronized(lock) {
        val target = dekFile
        if (target.exists()) {
            val sealed = try {
                target.readBytes()
            } catch (err: IOException) {
                throw SecretVaultException("Failed to read sealed database key", err)
            }
            val unwrapped = keyWrapper.unwrap(sealed)
            if (unwrapped.size != SecretVault.DATABASE_KEY_BYTES) {
                unwrapped.fill(0)
                throw SecretVaultException(
                    "Unsealed database key has invalid length (${unwrapped.size} bytes)",
                )
            }
            return@synchronized unwrapped
        }

        val freshDek = ByteArray(SecretVault.DATABASE_KEY_BYTES)
        secureRandom.nextBytes(freshDek)
        try {
            if (!keyStorageDir.exists() && !keyStorageDir.mkdirs()) {
                throw SecretVaultException(
                    "Unable to create key storage directory: ${keyStorageDir.absolutePath}",
                )
            }
            val sealed = keyWrapper.wrap(freshDek)
            writeAtomically(target, sealed)
            freshDek
        } catch (err: Throwable) {
            freshDek.fill(0)
            if (err is SecretVaultException) throw err
            throw SecretVaultException("Failed to persist sealed database key", err)
        }
    }

    override fun resetDatabaseKey() {
        synchronized(lock) {
            val target = dekFile
            if (target.exists() && !target.delete()) {
                throw SecretVaultException("Failed to delete sealed database key")
            }
        }
    }

    private fun writeAtomically(target: File, data: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.writeBytes(data)
            if (!tmp.renameTo(target)) {
                target.writeBytes(data)
                tmp.delete()
            }
        } catch (err: IOException) {
            tmp.delete()
            throw SecretVaultException("Failed to write sealed database key atomically", err)
        }
    }

    companion object {
        const val DEFAULT_DEK_FILE_NAME: String = "master_dek.bin"
    }
}
