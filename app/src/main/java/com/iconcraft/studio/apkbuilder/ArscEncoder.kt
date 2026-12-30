package com.iconcraft.studio.apkbuilder

import java.io.ByteArrayOutputStream

data class ArscResult(
    val bytes: ByteArray,
    val appNameResId: Int,
    val launcherIconResId: Int,
    val appFilterResId: Int,
    val drawableListResId: Int
)

// AXML and ARSC use the same little-endian chunk, Res_value and string pool formats.
internal class ResourceBuffer : ByteArrayOutputStream() {
    fun u16(value: Int) {
        write(value)
        write(value ushr 8)
    }

    fun i32(value: Int) {
        u16(value)
        u16(value ushr 16)
    }

    fun value(type: Int, data: Int) {
        u16(8)
        write(0)
        write(type)
        i32(data)
    }

    fun chunk(type: Int, headerSize: Int, body: ResourceBuffer.() -> Unit) {
        val start = size()
        u16(type)
        u16(headerSize)
        i32(0)
        body()
        while (size() % 4 != 0) write(0)
        val length = size() - start
        check(length >= headerSize)
        for (i in 0..3) buf[start + 4 + i] = (length ushr (8 * i)).toByte()
    }

    fun stringPool(strings: Collection<String>) = chunk(0x0001, 28) {
        i32(strings.size)
        i32(0) // styleCount
        i32(0) // UTF-16, unsorted
        i32(28 + 4 * strings.size)
        i32(0)
        var offset = 0
        for (s in strings) {
            i32(offset)
            offset += 2 * s.length + if (s.length >= 0x8000) 6 else 4
        }
        for (s in strings) {
            if (s.length >= 0x8000) u16(0x8000 or (s.length ushr 16))
            u16(s.length)
            for (c in s) u16(c.code)
            u16(0)
        }
    }
}

object ArscEncoder {
    private const val PACKAGE_HEADER = 288
    private const val TYPE_HEADER = 20 + 64

    fun encode(spec: IconPackSpec): ArscResult {
        require(spec.packageName.length in 1..127) { "Package name must fit the resource table" }
        val types = listOf("string", "xml", "drawable")
        val drawables = spec.drawables().keys
        val keys = listOf("app_name", "appfilter", "drawable") + drawables
        val values = listOf(spec.appName, "res/xml/appfilter.xml", "res/xml/drawable.xml") +
            drawables.map(::drawablePath)
        val typePool = ResourceBuffer().apply { stringPool(types) }
        val table = ResourceBuffer()
        table.chunk(0x0002, 12) {
            i32(1)
            stringPool(values)
            chunk(0x0200, PACKAGE_HEADER) {
                i32(0x7f)
                repeat(128) { u16(spec.packageName.getOrNull(it)?.code ?: 0) }
                i32(PACKAGE_HEADER)
                i32(0) // lastPublicType
                i32(PACKAGE_HEADER + typePool.size())
                i32(0) // lastPublicKey
                i32(0) // typeIdOffset
                typePool.writeTo(this)
                stringPool(keys)
                // The key and global value pools use identical entry ordering.
                writeType(1, 0, 1)
                writeType(2, 1, 2)
                writeType(3, 3, drawables.size)
            }
        }
        return ArscResult(
            bytes = table.toByteArray(),
            appNameResId = 0x7f010000,
            launcherIconResId = 0x7f030000,
            appFilterResId = 0x7f020000,
            drawableListResId = 0x7f020001
        )
    }

    private fun ResourceBuffer.writeType(id: Int, first: Int, count: Int) {
        require(count <= 0x10000) { "Too many resources of the same type" }
        chunk(0x0202, 16) {
            i32(id) // uint8 id followed by three reserved bytes
            i32(count)
            repeat(count) { i32(0) }
        }
        chunk(0x0201, TYPE_HEADER) {
            i32(id)
            i32(count)
            i32(TYPE_HEADER + count * 4)
            i32(64)
            repeat(15) { index ->
                // ResTable_config.screenType (density) and version (sdkVersion).
                i32(when {
                    id == 3 && index == 2 -> 0xffff0000.toInt() // nodpi
                    id == 3 && index == 5 -> 4
                    else -> 0
                })
            }
            repeat(count) { i32(it * 16) }
            repeat(count) { index ->
                u16(8)
                u16(0)
                i32(first + index)
                value(0x03, first + index)
            }
        }
    }
}
