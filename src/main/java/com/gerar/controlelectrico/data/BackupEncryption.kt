package com.gerar.controlelectrico.data

import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Shared envelope with web; missing iterations means the original Android format. */
internal object BackupEncryption {
    private const val ITERATIONS = 180_000

    fun encrypt(plainJson: String, password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), GCMParameterSpec(128, iv))
        return JSONObject()
            .put("format", "control_electrico_encrypted_backup")
            .put("version", 1).put("createdAt", java.time.Instant.now().toString()).put("algorithm", "AES-GCM").put("kdf", "PBKDF2-SHA256")
            .put("iterations", ITERATIONS)
            .put("salt", Base64.getEncoder().encodeToString(salt))
            .put("iv", Base64.getEncoder().encodeToString(iv))
            .put("payload", Base64.getEncoder().encodeToString(cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))))
            .toString(2)
    }

    fun decrypt(root: JSONObject, password: String): String {
        val iterations = if (root.has("iterations")) root.getInt("iterations") else 120_000
        require(iterations in 120_000..1_000_000) { "Parámetros de cifrado no válidos." }
        val salt = Base64.getDecoder().decode(root.getString("salt"))
        val iv = Base64.getDecoder().decode(root.getString("iv"))
        require(salt.size == 16 && iv.size == 12) { "Parámetros de cifrado no válidos." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
        return cipher.doFinal(Base64.getDecoder().decode(root.getString("payload"))).toString(Charsets.UTF_8)
    }

    private fun key(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        try {
            return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }
}
