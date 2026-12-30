package com.iconcraft.studio.apkbuilder

object AxmlEncoder {
    private const val ANDROID_URI = "http://schemas.android.com/apk/res/android"
    private const val STRING = 0x03
    private const val REFERENCE = 0x01
    private const val INT_DEC = 0x10
    private const val BOOLEAN = 0x12

    // The resource map is indexed by string pool index, in framework ID order.
    private val framework = linkedMapOf(
        "label" to 0x01010001,
        "icon" to 0x01010002,
        "name" to 0x01010003,
        "hasCode" to 0x0101000c,
        "exported" to 0x01010010,
        "minSdkVersion" to 0x0101020c,
        "versionCode" to 0x0101021b,
        "versionName" to 0x0101021c,
        "targetSdkVersion" to 0x01010270,
        "allowBackup" to 0x01010280
    )

    private val themeActions = listOf(
        "org.adw.launcher.THEMES",
        "com.anddoes.launcher.THEME",
        "com.novalauncher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.dlto.atom.launcher.THEME"
    )

    private data class Attr(val name: String, val type: Int, val data: Int, val raw: String? = null) {
        constructor(name: String, text: String) : this(name, STRING, 0, text)
    }

    private class Element(
        val tag: String,
        vararg val attributes: Attr,
        val children: List<Element> = emptyList(),
        val text: String? = null
    )

    fun encodeManifest(
        packageName: String,
        versionCode: Int,
        versionName: String,
        minSdk: Int = 29,
        targetSdk: Int = 35,
        appNameResId: Int,
        launcherIconResId: Int
    ): ByteArray {
        val label = Attr("label", REFERENCE, appNameResId)
        val activity = Element(
            "activity", label, Attr("name", "android.app.Activity"), Attr("exported", BOOLEAN, -1),
            children = themeActions.map { action ->
                Element("intent-filter", children = listOf(
                    Element("action", Attr("name", action)),
                    Element("category", Attr("name", "android.intent.category.DEFAULT"))
                ))
            }
        )
        val application = Element(
            "application", label, Attr("icon", REFERENCE, launcherIconResId),
            Attr("hasCode", BOOLEAN, 0), Attr("allowBackup", BOOLEAN, 0),
            children = listOf(activity)
        )
        val sdk = Element(
            "uses-sdk", Attr("minSdkVersion", INT_DEC, minSdk), Attr("targetSdkVersion", INT_DEC, targetSdk)
        )
        return binary(Element(
            "manifest", Attr("versionCode", INT_DEC, versionCode), Attr("versionName", versionName),
            Attr("package", packageName), children = listOf(sdk, application)
        ), framework)
    }

    fun encodeAppFilter(
        entries: List<IconPackEntry>, hasIconBack: Boolean, hasIconMask: Boolean,
        hasIconUpon: Boolean, scaleFactor: Float
    ): ByteArray = binary(appFilter(entries, hasIconBack, hasIconMask, hasIconUpon, scaleFactor))

    fun renderPlainAppFilterXml(
        entries: List<IconPackEntry>, hasIconBack: Boolean, hasIconMask: Boolean,
        hasIconUpon: Boolean, scaleFactor: Float
    ): String = plain(appFilter(entries, hasIconBack, hasIconMask, hasIconUpon, scaleFactor))

    fun encodeDrawableList(drawableNames: List<String>): ByteArray = binary(drawableList(drawableNames))

    fun renderPlainDrawableXml(drawableNames: List<String>): String = plain(drawableList(drawableNames))

    private fun appFilter(
        entries: List<IconPackEntry>, back: Boolean, mask: Boolean, upon: Boolean, scale: Float
    ) = Element("resources", children = buildList {
        require(scale.isFinite()) { "Invalid scale factor" }
        if (back) add(Element("iconback", Attr("img1", "iconback")))
        if (mask) add(Element("iconmask", Attr("img1", "iconmask")))
        if (upon) add(Element("iconupon", Attr("img1", "iconupon")))
        add(Element("scale", Attr("factor", scale.toString())))
        for (entry in entries) {
            val name = entry.componentName.trim().removeSurrounding("ComponentInfo{", "}")
            add(Element("item", Attr("component", "ComponentInfo{$name}"), Attr("drawable", entry.drawableName)))
        }
    })

    private fun drawableList(names: List<String>) = Element("resources", children = buildList {
        add(Element("version", text = "1"))
        add(Element("category", Attr("title", "IconCraft")))
        for (name in names) add(Element("item", Attr("drawable", name)))
    })

    private fun String.escaped() = replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    private fun plain(root: Element): String = buildString {
        appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
        fun emit(element: Element) {
            append("<${element.tag}")
            for (attr in element.attributes) append(" ${attr.name}=\"${attr.raw!!.escaped()}\"")
            if (element.children.isEmpty() && element.text == null) {
                append("/>")
            } else {
                append('>')
                element.text?.let { append(it.escaped()) }
                element.children.forEach(::emit)
                append("</${element.tag}>")
            }
        }
        emit(root)
    }

    private fun binary(root: Element, ids: Map<String, Int> = emptyMap()): ByteArray {
        val pool = linkedMapOf<String, Int>()
        fun index(s: String) = pool.getOrPut(s) { pool.size }
        ids.keys.forEach { index(it) }
        val uri = if (ids.isEmpty()) -1 else index(ANDROID_URI)
        val nodes = ResourceBuffer()

        fun node(type: Int, extension: ResourceBuffer.() -> Unit) = nodes.chunk(type, 16) {
            i32(1) // line number
            i32(-1) // no comment
            extension()
        }
        fun namespace(type: Int) = node(type) {
            i32(index("android"))
            i32(uri)
        }
        fun emit(element: Element) {
            val tag = index(element.tag)
            node(0x0102) {
                i32(-1)
                i32(tag)
                u16(20) // attributeStart relative to ResXMLTree_attrExt
                u16(20)
                u16(element.attributes.size)
                repeat(3) { u16(0) } // idIndex, classIndex, styleIndex
                for (attr in element.attributes) {
                    val raw = attr.raw?.let(::index) ?: -1
                    i32(if (attr.name in ids) uri else -1)
                    i32(index(attr.name))
                    i32(raw)
                    value(attr.type, if (attr.type == STRING) raw else attr.data)
                }
            }
            element.text?.let { text ->
                node(0x0104) {
                    i32(index(text))
                    value(STRING, index(text))
                }
            }
            element.children.forEach(::emit)
            node(0x0103) {
                i32(-1)
                i32(tag)
            }
        }

        if (uri != -1) namespace(0x0100)
        emit(root)
        if (uri != -1) namespace(0x0101)
        val xml = ResourceBuffer()
        xml.chunk(0x0003, 8) {
            stringPool(pool.keys)
            chunk(0x0180, 8) { ids.values.forEach(::i32) }
            nodes.writeTo(this)
        }
        return xml.toByteArray()
    }
}
