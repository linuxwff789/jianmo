package com.linuxwff.jianmo.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

internal object SecretStore {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "jianmo_webdav_v1"
    private const val PREFIX = "enc1:"
    private val enc: Base64.Encoder = Base64.getEncoder().withoutPadding()
    private val dec: Base64.Decoder = Base64.getDecoder()

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val iv = cipher.iv
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            PREFIX + enc.encodeToString(iv) + ":" + enc.encodeToString(ct)
        } catch (_: Throwable) {
            plain
        }
    }

    fun decrypt(stored: String): String {
        if (stored.isEmpty() || !stored.startsWith(PREFIX)) return stored
        return try {
            val parts = stored.removePrefix(PREFIX).split(':', limit = 2)
            if (parts.size != 2) return ""
            val iv = dec.decode(parts[0])
            val ct = dec.decode(parts[1])
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }
}

internal object PinHasher {
    private const val PREFIX = "pbkdf2\$"
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256

    private val enc: Base64.Encoder = Base64.getEncoder().withoutPadding()
    private val dec: Base64.Decoder = Base64.getDecoder()

    private fun encode(bytes: ByteArray): String = enc.encodeToString(bytes)

    private fun decode(text: String): ByteArray = dec.decode(text)

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun isHashed(stored: String): Boolean = stored.startsWith(PREFIX)

    fun hashPin(pin: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = derive(pin, salt, ITERATIONS)
        return "$PREFIX$ITERATIONS\$${encode(salt)}\$${encode(hash)}"
    }

    fun verify(pin: String, stored: String): Boolean {
        if (pin.isEmpty() || stored.isEmpty()) return false
        if (!isHashed(stored)) {
            return MessageDigest.isEqual(
                pin.toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8),
            )
        }
        return try {
            val parts = stored.removePrefix(PREFIX).split('$', limit = 3)
            if (parts.size != 3) return false
            val iterations = parts[0].toIntOrNull()?.coerceIn(10_000, 1_000_000) ?: return false
            val salt = decode(parts[1])
            val expected = decode(parts[2])
            val actual = derive(pin, salt, iterations)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Throwable) {
            false
        }
    }
}
