package com.iconcraft.studio.apkbuilder

import com.android.apksig.ApkSigner
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

class IconPackApkBuilder {
    fun sanitizeDrawableName(raw: String, used: MutableSet<String>): String {
        val clean = raw.lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_')
        val base = when {
            clean.isEmpty() -> "icon"
            clean.first() in 'a'..'z' -> clean
            else -> "ic_$clean"
        }.take(120)
        var name = base
        var suffix = 2
        while (!used.add(name)) name = "${base}_${suffix++}"
        return name
    }

    fun build(spec: IconPackSpec, signingDir: File, outputApk: File): File {
        require(spec.packageName.matches(Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+"))) {
            "Invalid APK package name"
        }
        val used = mutableSetOf("ic_pack_launcher", "iconback", "iconmask", "iconupon")
        val normalized = spec.copy(entries = spec.entries.map { entry ->
            entry.copy(
                componentName = normalizeComponent(entry.componentName),
                drawableName = sanitizeDrawableName(entry.drawableName, used)
            )
        })
        val dir = outputApk.absoluteFile.parentFile!!
        Files.createDirectories(dir.toPath())
        val unsigned = File.createTempFile("unsigned-", ".apk", dir)
        try {
            ApkZipWriter.write(unsigned, files(normalized))
            val identity = LocalKeyStoreManager.loadOrCreate(signingDir)
            val signer = ApkSigner.SignerConfig.Builder(
                "ICONCRAFT", identity.privateKey, listOf(identity.certificate)
            ).build()
            // Publish only a complete, signed file; keep a previous export on failure.
            val signed = File.createTempFile("signed-", ".apk", dir)
            try {
                ApkSigner.Builder(listOf(signer))
                    .setInputApk(unsigned)
                    .setOutputApk(signed)
                    .setMinSdkVersion(29)
                    .setV1SigningEnabled(true)
                    .setV2SigningEnabled(true)
                    .setV3SigningEnabled(true)
                    .setV4SigningEnabled(false)
                    .build().sign()
                Files.move(signed.toPath(), outputApk.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                signed.delete()
            }
        } finally {
            unsigned.delete()
        }
        return outputApk
    }

    private fun normalizeComponent(raw: String): String {
        val component = raw.trim().removeSurrounding("ComponentInfo{", "}")
        val pkg = component.substringBefore('/')
        val activity = component.substringAfter('/', "")
        require(pkg.matches(Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)*")) &&
            activity.matches(Regex("\\.?(?:[\\p{L}_$][\\p{L}\\p{N}_$]*\\.)*[\\p{L}_$][\\p{L}\\p{N}_$]*"))) {
            "Expected a package/activity component"
        }
        val className = if (activity.startsWith('.')) pkg + activity else activity
        return "ComponentInfo{$pkg/$className}"
    }

    private fun files(spec: IconPackSpec): Map<String, ByteArray> = buildMap {
        val arsc = ArscEncoder.encode(spec)
        val back = spec.iconBackPng != null
        val mask = spec.iconMaskPng != null
        val upon = spec.iconUponPng != null
        val names = spec.entries.map { it.drawableName }
        put("AndroidManifest.xml", AxmlEncoder.encodeManifest(
            spec.packageName, spec.versionCode, spec.versionName,
            appNameResId = arsc.appNameResId, launcherIconResId = arsc.launcherIconResId
        ))
        put("resources.arsc", arsc.bytes)
        put("res/xml/appfilter.xml", AxmlEncoder.encodeAppFilter(
            spec.entries, back, mask, upon, spec.scaleFactor
        ))
        put("res/xml/drawable.xml", AxmlEncoder.encodeDrawableList(names))
        put("assets/appfilter.xml", AxmlEncoder.renderPlainAppFilterXml(
            spec.entries, back, mask, upon, spec.scaleFactor
        ).toByteArray())
        put("assets/drawable.xml", AxmlEncoder.renderPlainDrawableXml(names).toByteArray())
        for ((name, png) in spec.drawables()) put(drawablePath(name), png)
    }
}
