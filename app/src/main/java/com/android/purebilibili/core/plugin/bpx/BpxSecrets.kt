package com.android.purebilibili.core.plugin.bpx

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Encrypt only the on-disk copy. Bind ciphertext to the approved source and installation. */
internal object BpxSecrets {
    private const val ALIAS = "bilipai.bpx.settings.v1"

    private val key: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(ALIAS, null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }

    private fun InstalledBpxRecord.aad() = "${manifest.id}|$sha256|$storageNamespace".toByteArray()

    fun seal(record: InstalledBpxRecord): InstalledBpxRecord {
        val visibleValues = BpxSettingsPolicy.stripSensitiveForExport(record.manifest.settings, record.settingValues)
        val secrets = record.manifest.settings.filter { it.type == "secret" }
            .associate { it.key to record.settingValues[it.key].orEmpty() }.filterValues { it.isNotEmpty() }
        val ciphertext = if (secrets.isEmpty()) null else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.updateAAD(record.aad())
            val body = cipher.doFinal(Json.encodeToString(secrets).toByteArray())
            Base64.getEncoder().encodeToString(cipher.iv + body)
        }
        return record.copy(settingValues = visibleValues, sealedSecrets = ciphertext)
    }

    fun open(record: InstalledBpxRecord): InstalledBpxRecord {
        val encrypted = record.sealedSecrets ?: return record
        val bytes = Base64.getDecoder().decode(encrypted)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(record.aad())
        val plaintext = cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()
        val secrets = Json.decodeFromString<Map<String, String>>(plaintext)
        return record.copy(settingValues = record.settingValues + secrets, sealedSecrets = null)
    }
}
