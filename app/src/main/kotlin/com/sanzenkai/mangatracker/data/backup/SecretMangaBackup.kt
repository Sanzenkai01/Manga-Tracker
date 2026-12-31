package com.sanzenkai.mangatracker.data.backup

import android.content.ContentResolver
import android.net.Uri
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaBackupRepository
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStreamWriter
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

interface SecretMangaBackupExporter {
    suspend fun export(destination: Uri, password: String)
}

interface SecretMangaBackupImporter {
    suspend fun importBackup(source: Uri, password: String)
}

class JsonSecretMangaBackupExporter(
    private val repository: SecretMangaBackupRepository,
    private val contentResolver: ContentResolver,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
) : SecretMangaBackupExporter {
    override suspend fun export(destination: Uri, password: String) = withContext(Dispatchers.IO) {
        val snapshot = repository.createSecretBackupSnapshot(nowEpochMillis())
        val encrypted = SecretBackupCrypto.encrypt(MangaBackupJsonCodec.encode(snapshot), password)
        val output = contentResolver.openOutputStream(destination, "w")
            ?: throw IOException("The selected private backup destination could not be opened.")
        OutputStreamWriter(output, Charsets.UTF_8).use { writer ->
            writer.write(encrypted)
            writer.write("\n")
        }
    }
}

class JsonSecretMangaBackupImporter(
    private val repository: SecretMangaBackupRepository,
    private val contentResolver: ContentResolver,
) : SecretMangaBackupImporter {
    override suspend fun importBackup(source: Uri, password: String) = withContext(Dispatchers.IO) {
        val input = contentResolver.openInputStream(source)
            ?: throw IOException("The selected private backup file could not be opened.")
        val envelope = input.use(::readBoundedUtf8)
        val json = SecretBackupCrypto.decrypt(envelope, password)
        val snapshot = MangaBackupJsonCodec.decode(json)
        repository.restoreSecretBackup(snapshot)
    }

    private fun readBoundedUtf8(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var totalBytes = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (totalBytes + count > MAX_BACKUP_SIZE_BYTES) {
                throw IOException("The selected private backup file is too large.")
            }
            output.write(buffer, 0, count)
            totalBytes += count
        }
        return output.toByteArray().toString(Charsets.UTF_8).removePrefix("\uFEFF")
    }

    private companion object {
        const val MAX_BACKUP_SIZE_BYTES = 20 * 1024 * 1024
    }
}

internal object SecretBackupCrypto {
    private const val FORMAT = "com.sanzenkai.mangatracker.secret-backup"
    private const val FORMAT_VERSION = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val ITERATIONS = 250_000
    private const val MAX_ENVELOPE_CHARS = 20 * 1024 * 1024

    fun encrypt(plaintext: String, password: String): String {
        validatePassword(password)
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        val iv = ByteArray(IV_BYTES).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val envelope = JSONObject()
            .put("format", FORMAT)
            .put("version", FORMAT_VERSION)
            .put("iterations", ITERATIONS)
            .put("salt", Base64.getEncoder().withoutPadding().encodeToString(salt))
            .put("iv", Base64.getEncoder().withoutPadding().encodeToString(iv))
            .put("ciphertext", Base64.getEncoder().withoutPadding().encodeToString(ciphertext))
            .toString()
        require(envelope.length <= MAX_ENVELOPE_CHARS) { "The private backup is too large." }
        return envelope
    }

    @Throws(GeneralSecurityException::class)
    fun decrypt(envelope: String, password: String): String {
        validatePassword(password)
        require(envelope.length <= MAX_ENVELOPE_CHARS) { "The private backup file is too large." }
        val root = JSONObject(envelope)
        require(root.optString("format") == FORMAT && root.optInt("version") == FORMAT_VERSION) {
            "The selected file is not a supported encrypted private backup."
        }
        require(root.optInt("iterations") == ITERATIONS) {
            "The private backup uses unsupported encryption parameters."
        }
        val salt = decodeBase64(root.getString("salt"), SALT_BYTES)
        val iv = decodeBase64(root.getString("iv"), IV_BYTES)
        val ciphertext = Base64.getDecoder().decode(root.getString("ciphertext"))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(128, iv))
        return try {
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
        } catch (error: AEADBadTagException) {
            throw GeneralSecurityException("The password is incorrect or the backup is damaged.", error)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val passwordChars = password.toCharArray()
        val keySpec = PBEKeySpec(passwordChars, salt, ITERATIONS, KEY_BITS)
        passwordChars.fill('\u0000')
        return try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(keySpec)
                .encoded
            SecretKeySpec(key, "AES").also { key.fill(0) }
        } finally {
            keySpec.clearPassword()
        }
    }

    private fun decodeBase64(value: String, expectedSize: Int): ByteArray =
        Base64.getDecoder().decode(value).also { decoded ->
            require(decoded.size == expectedSize) { "The private backup is malformed." }
        }

    private fun validatePassword(password: String) {
        require(password.length >= 8) { "Use a password with at least 8 characters." }
    }
}
