package com.foliopulse.android.platform.security

/**
 * Thrown whenever hardware-backed key sealing or unsealing fails.
 * Implementations must fail closed and never silently fall back to plaintext.
 */
class SecretVaultException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Low-level authenticated key-wrapping seam (DIP) backed by `AndroidKeyStore` in
 * production and a software AEAD cipher in JVM unit tests.
 */
interface KeyWrapper {
    fun wrap(plaintext: ByteArray): ByteArray
    fun unwrap(sealed: ByteArray): ByteArray
}

/**
 * Hardware-backed vault managing the 32-byte AES-256-GCM database envelope key
 * passed into `FolioPulseCore.openWithSecretKey(...)`.
 */
interface SecretVault {
    /**
     * Loads and unseals the persistent 32-byte DEK, or generates, seals, and
     * persists a fresh random 32-byte DEK on first launch.
     */
    fun getOrCreateDatabaseKey(): ByteArray

    fun hasDatabaseKey(): Boolean

    /**
     * Permanently deletes the stored sealed DEK (for explicit user-confirmed reset).
     */
    fun resetDatabaseKey()

    companion object {
        const val DATABASE_KEY_BYTES: Int = 32
    }
}
