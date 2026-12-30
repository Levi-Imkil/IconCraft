package com.iconcraft.studio.data

import android.content.Context
import java.io.File

data class AiCacheStats(
    val fileCount: Int,
    val totalBytes: Long
)

class AiIconCache(context: Context) {
    private val rootDir = File(context.filesDir, "ai_cache").apply { mkdirs() }

    fun fileFor(projectId: String, componentName: String): File {
        val projDir = File(rootDir, sanitize(projectId)).apply { mkdirs() }
        return File(projDir, "${sanitize(componentName)}.png")
    }

    fun getCachedPath(projectId: String, componentName: String): String? {
        val file = fileFor(projectId, componentName)
        return if (file.exists() && file.length() > 0L) file.absolutePath else null
    }

    fun save(projectId: String, componentName: String, pngBytes: ByteArray): String {
        val file = fileFor(projectId, componentName)
        file.writeBytes(pngBytes)
        return file.absolutePath
    }

    fun stats(): AiCacheStats {
        val files = rootDir.walkTopDown().filter { it.isFile }.toList()
        return AiCacheStats(fileCount = files.size, totalBytes = files.sumOf { it.length() })
    }

    fun clearAll() {
        rootDir.walkTopDown().filter { it.isFile }.forEach { it.delete() }
    }

    private fun sanitize(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
