package com.iconcraft.studio.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.iconcraft.studio.engine.PresetCatalog
import com.iconcraft.studio.model.AppSettings
import com.iconcraft.studio.model.IconThemeProject
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ThemeRepository(context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val themesDir = File(context.filesDir, "themes").apply { mkdirs() }
    private val settingsFile = File(context.filesDir, "settings.json")
    private val keystoreCipher = ApiKeyCipher()

    fun loadProjects(): List<IconThemeProject> {
        val files = themesDir.listFiles { f -> f.isFile && f.extension == "json" }.orEmpty()
        val parsed = files.mapNotNull { file ->
            runCatching { json.decodeFromString<IconThemeProject>(file.readText()) }.getOrNull()
        }.sortedByDescending { it.updatedAt }

        if (parsed.isNotEmpty()) return parsed

        val seeded = createDefaultProject()
        saveProject(seeded)
        return listOf(seeded)
    }

    fun saveProject(project: IconThemeProject) {
        val file = File(themesDir, "${project.id}.json")
        file.writeText(json.encodeToString(project))
    }

    fun deleteProject(projectId: String) {
        File(themesDir, "$projectId.json").delete()
    }

    fun createDefaultProject(name: String = "Pure White"): IconThemeProject {
        val preset = PresetCatalog.byId("pure_white_glyph")
        return IconThemeProject(
            id = UUID.randomUUID().toString(),
            name = name,
            presetId = preset.id,
            defaultEngine = preset.engineType,
            proceduralConfig = preset.proceduralConfig,
            textSymbolConfig = preset.textSymbolConfig,
            exportPackageName = IconThemeProject.DEFAULT_EXPORT_PACKAGE_NAME,
            exportAppName = "IconCraft Pack"
        )
    }

    fun loadSettings(): AppSettings {
        if (!settingsFile.exists()) return AppSettings()
        return runCatching {
            val raw = json.decodeFromString<AppSettings>(settingsFile.readText())
            raw.copy(
                aiProfiles = raw.aiProfiles.map { p ->
                    p.copy(apiKey = keystoreCipher.decrypt(p.apiKey))
                }
            )
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        val encrypted = settings.copy(
            aiProfiles = settings.aiProfiles.map { p ->
                p.copy(apiKey = keystoreCipher.encrypt(p.apiKey))
            }
        )
        settingsFile.writeText(json.encodeToString(encrypted))
    }
}

private class ApiKeyCipher {
    private val alias = "iconcraft_api_key_aes"
    private val prefix = "enc:v1:"

    fun encrypt(plain: String): String {
        if (plain.isEmpty() || plain.startsWith(prefix)) return plain
        return runCatching {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + body.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(body, 0, combined, iv.size, body.size)
            prefix + Base64.getEncoder().encodeToString(combined)
        }.getOrDefault(plain)
    }

    fun decrypt(stored: String): String {
        if (!stored.startsWith(prefix)) return stored
        return runCatching {
            val combined = Base64.getDecoder().decode(stored.removePrefix(prefix))
            val iv = combined.copyOfRange(0, 12)
            val body = combined.copyOfRange(12, combined.size)
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }
}
