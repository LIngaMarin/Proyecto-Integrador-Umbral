package com.umbral.umbral_backend.security

import org.springframework.security.crypto.bcrypt.BCrypt
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Verifica formatos existentes de Django sin copiar ni modificar sus contraseñas. */
@Component
class PasswordAcademico {
    /** Genera un hash PBKDF2-SHA256 en el mismo formato que Django, para que ambos servicios lo acepten. */
    fun codificar(password: String): String {
        val iteraciones=600000
        val bytes=ByteArray(12).also { SecureRandom().nextBytes(it) }
        val sal=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        val spec=PBEKeySpec(password.toCharArray(),sal.toByteArray(Charsets.UTF_8),iteraciones,256)
        val hash = try {
            Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
        } finally { spec.clearPassword() }
        return "pbkdf2_sha256\$$iteraciones\$$sal\$$hash"
    }

    /** BCrypt-SHA256 evita el truncamiento a 72 bytes; PBKDF2 conserva acceso a usuarios administrativos existentes. */
    fun coincide(password: String, encoded: String): Boolean = try {
        when {
            encoded.startsWith("bcrypt_sha256$") -> {
                val digest=MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                BCrypt.checkpw(digest,encoded.removePrefix("bcrypt_sha256$"))
            }
            encoded.startsWith("pbkdf2_sha256$") -> {
                val parts=encoded.split('$')
                val iterations=parts.getOrNull(1)?.toIntOrNull() ?: 0
                // Los límites impiden trabajo descontrolado ante hashes corruptos o manipulados.
                if(parts.size!=4 || iterations !in 10000..5000000 || parts[2].length !in 1..128) false
                else {
                    val expected=Base64.getDecoder().decode(parts[3])
                    if(expected.size!=32) false else {
                        val spec=PBEKeySpec(password.toCharArray(),parts[2].toByteArray(Charsets.UTF_8),iterations,256)
                        try { MessageDigest.isEqual(expected,SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded) }
                        finally { spec.clearPassword() }
                    }
                }
            }
            else -> false // Contraseñas inutilizables o algoritmos no admitidos nunca conceden acceso.
        }
    } catch (_: IllegalArgumentException) { false }
}
