package com.iconcraft.studio.apkbuilder

data class IconPackEntry(val componentName: String, val drawableName: String, val pngBytes: ByteArray)

data class IconPackSpec(
    val packageName: String,
    val appName: String,
    val versionCode: Int,
    val versionName: String,
    val launcherIconPng: ByteArray,
    val iconBackPng: ByteArray? = null,
    val iconMaskPng: ByteArray? = null,
    val iconUponPng: ByteArray? = null,
    val scaleFactor: Float = 0.85f,
    val entries: List<IconPackEntry>
)

// Insertion order determines the resource entry indices in resources.arsc.
internal fun IconPackSpec.drawables(): Map<String, ByteArray> = buildMap {
    put("ic_pack_launcher", launcherIconPng)
    iconBackPng?.let { put("iconback", it) }
    iconMaskPng?.let { put("iconmask", it) }
    iconUponPng?.let { put("iconupon", it) }
    for (entry in this@drawables.entries) {
        if (entry.drawableName !in this) put(entry.drawableName, entry.pngBytes)
    }
}

internal fun drawablePath(name: String) = "res/drawable-nodpi-v4/$name.png"
