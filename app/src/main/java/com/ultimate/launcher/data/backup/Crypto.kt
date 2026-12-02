package com.ultimate.launcher.data.backup

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** AES-256-GCM with PBKDF2 key derivation for encrypted backups, and PIN hashing. */
object Crypto {
    private const val ITER = 120_000
    private val rnd = SecureRandom()

    fun randomBytes(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }

    fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int = ITER): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    /** Output format: "ULB1:" + base64(salt[16] | iv[12] | ciphertext+tag). */
    fun encrypt(plain: ByteArray, password: String): String {
        val salt = randomBytes(16)
        val iv = randomBytes(12)
        val key = SecretKeySpec(deriveKey(password.toCharArray(), salt), "AES")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = c.doFinal(plain)
        return "ULB1:" + Base64.getEncoder().encodeToString(salt + iv + ct)
    }

    fun isEncrypted(data: String) = data.startsWith("ULB1:")

    fun decrypt(data: String, password: String): ByteArray {
        val raw = Base64.getDecoder().decode(data.removePrefix("ULB1:"))
        val salt = raw.copyOfRange(0, 16)
        val iv = raw.copyOfRange(16, 28)
        val ct = raw.copyOfRange(28, raw.size)
        val key = SecretKeySpec(deriveKey(password.toCharArray(), salt), "AES")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return c.doFinal(ct)
    }

    fun hashPin(pin: String, saltB64: String? = null): Pair<String, String> {
        val salt = saltB64?.let { Base64.getDecoder().decode(it) } ?: randomBytes(16)
        val hash = deriveKey(pin.toCharArray(), salt, 60_000)
        return Base64.getEncoder().encodeToString(hash) to Base64.getEncoder().encodeToString(salt)
    }

    fun verifyPin(pin: String, hash: String, salt: String): Boolean {
        if (hash.isEmpty()) return false
        val (h, _) = hashPin(pin, salt)
        return java.security.MessageDigest.isEqual(h.toByteArray(), hash.toByteArray())
    }
}
