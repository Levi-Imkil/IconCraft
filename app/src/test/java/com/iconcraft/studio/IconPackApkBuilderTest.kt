package com.iconcraft.studio

import com.android.apksig.ApkVerifier
import com.iconcraft.studio.apkbuilder.IconPackApkBuilder
import com.iconcraft.studio.apkbuilder.IconPackEntry
import com.iconcraft.studio.apkbuilder.IconPackSpec
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.w3c.dom.Element

class IconPackApkBuilderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val buildTools = File("/opt/homebrew/share/android-commandlinetools/build-tools/35.0.0")
    private val spec = IconPackSpec(
        packageName = "dev.iconcraft.testpack",
        appName = "风铃 & Stars",
        versionCode = 7,
        versionName = "1.7",
        launcherIconPng = png(1),
        iconBackPng = png(2),
        iconMaskPng = png(3),
        iconUponPng = png(4),
        scaleFactor = 0.75f,
        entries = listOf(
            IconPackEntry("ComponentInfo{com.example.mail/.Inbox}", "com.example.mail", png(5)),
            IconPackEntry("com.example.mail/.Compose", "com.example.mail", png(6)),
            IconPackEntry("ComponentInfo{org.test/org.test.Main}", "Com.Example++Mail!", png(7)),
            IconPackEntry("org.test/.Other", "123-天气.Me", png(8)),
            IconPackEntry("org.test/.Alias", "ICONMASK", png(9)),
            IconPackEntry("org.test/.Empty", "?!", png(10))
        )
    )

    private fun png(value: Int): ByteArray {
        val r = ((value ushr 16) and 0xFF).toByte()
        val g = ((value ushr 8) and 0xFF).toByte()
        val b = (value and 0xFF).toByte()
        val ihdr = byteArrayOf(
            0, 0, 0, 1, // width = 1
            0, 0, 0, 1, // height = 1
            8,          // bit depth
            6,          // color type RGBA
            0, 0, 0     // compression, filter, interlace
        )
        val rawScanline = byteArrayOf(0, r, g, b, 0xFF.toByte())
        val deflater = Deflater()
        deflater.setInput(rawScanline)
        deflater.finish()
        val buf = ByteArray(64)
        val idatStream = ByteArrayOutputStream()
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            idatStream.write(buf, 0, count)
        }
        deflater.end()

        fun writeChunk(out: ByteArrayOutputStream, type: String, data: ByteArray) {
            val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(data.size).array()
            val typeBytes = type.toByteArray(Charsets.US_ASCII)
            val crc = CRC32().apply {
                update(typeBytes)
                update(data)
            }.value.toInt()
            val crcBuf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc).array()
            out.write(lenBuf)
            out.write(typeBytes)
            out.write(data)
            out.write(crcBuf)
        }

        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        writeChunk(out, "IHDR", ihdr)
        writeChunk(out, "IDAT", idatStream.toByteArray())
        writeChunk(out, "IEND", ByteArray(0))
        return out.toByteArray()
    }

    private fun build(name: String = "pack.apk", pack: IconPackSpec = spec): File =
        IconPackApkBuilder().build(pack, temp.root.resolve("signing"), temp.root.resolve(name))

    @Test
    fun signedArchiveContainsDistinctPngsAndMatchingComponentMappings() {
        val mappings = listOf(
            "ComponentInfo{com.example.mail/com.example.mail.Inbox}" to "com_example_mail",
            "ComponentInfo{com.example.mail/com.example.mail.Compose}" to "com_example_mail_2",
            "ComponentInfo{org.test/org.test.Main}" to "com_example_mail_3",
            "ComponentInfo{org.test/org.test.Other}" to "ic_123_me",
            "ComponentInfo{org.test/org.test.Alias}" to "iconmask_2",
            "ComponentInfo{org.test/org.test.Empty}" to "icon"
        )
        val expectedPngs = mapOf(
            "ic_pack_launcher" to spec.launcherIconPng,
            "iconback" to requireNotNull(spec.iconBackPng),
            "iconmask" to requireNotNull(spec.iconMaskPng),
            "iconupon" to requireNotNull(spec.iconUponPng)
        ) + mappings.mapIndexed { i, (_, name) -> name to spec.entries[i].pngBytes }

        val apk = build()
        ZipFile(apk).use { zip ->
            val entries = zip.entries().asSequence().toList()
            val paths = entries.map { it.name }
            assertEquals("Duplicate ZIP entries", paths.size, paths.distinct().size)
            for (path in listOf(
                "AndroidManifest.xml", "resources.arsc", "res/xml/appfilter.xml",
                "res/xml/drawable.xml", "assets/appfilter.xml", "assets/drawable.xml"
            )) {
                assertTrue("Missing or empty $path", (zip.getEntry(path)?.size ?: 0L) > 0)
            }
            val pngs = expectedPngs.mapKeys { (name, _) -> "res/drawable-nodpi-v4/$name.png" }
            assertEquals(pngs.keys, paths.filter { it.endsWith(".png") }.toSet())
            for ((path, bytes) in pngs) {
                zip.getInputStream(zip.getEntry(path)).use { assertArrayEquals(path, bytes, it.readBytes()) }
            }
            assertStoredAndAligned(apk, entries)

            fun asset(name: String) = zip.getInputStream(zip.getEntry("assets/$name.xml")).use {
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it)
            }
            val filter = asset("appfilter")
            for (layer in listOf("iconback", "iconmask", "iconupon")) {
                assertEquals(layer, (filter.getElementsByTagName(layer).item(0) as Element).getAttribute("img1"))
            }
            assertEquals("0.75", (filter.getElementsByTagName("scale").item(0) as Element).getAttribute("factor"))
            val items = filter.getElementsByTagName("item")
            assertEquals(mappings, List(items.length) { i ->
                val item = items.item(i) as Element
                item.getAttribute("component") to item.getAttribute("drawable")
            })
            val drawables = asset("drawable").getElementsByTagName("item")
            assertEquals(mappings.map { it.second }, List(drawables.length) { i ->
                (drawables.item(i) as Element).getAttribute("drawable")
            })
        }
    }

    // The signing block precedes the central directory. Only the local header includes
    // the actual lengths to skip before the payload, including alignment padding.
    private fun assertStoredAndAligned(apk: File, entries: List<ZipEntry>) {
        val bytes = apk.readBytes()
        val zip = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun u16(at: Int) = zip.getShort(at).toInt() and 0xffff
        val end = bytes.size - 22 // Classic ZIP with no archive comment.
        assertEquals(0x06054b50, zip.getInt(end))
        assertEquals(entries.size, u16(end + 10))
        var central = zip.getInt(end + 16)
        for (entry in entries) {
            assertEquals(0x02014b50, zip.getInt(central))
            val local = zip.getInt(central + 42)
            central += 46 + u16(central + 28) + u16(central + 30) + u16(central + 32)
            val path = entry.name
            if (path != "resources.arsc" && !path.endsWith(".png")) continue
            assertEquals(path, ZipEntry.STORED, entry.method)
            assertEquals(path, 0x04034b50, zip.getInt(local))
            assertEquals(path, ZipEntry.STORED, u16(local + 8))
            val nameLength = u16(local + 26)
            assertEquals(path, String(bytes, local + 30, nameLength, Charsets.UTF_8))
            val dataOffset = local + 30 + nameLength + u16(local + 28)
            assertEquals("$path at offset $dataOffset", 0, dataOffset % 4)
        }
    }

    @Test
    fun rejectsInvalidPackageAndComponentInsteadOfRewritingTheirIdentity() {
        assertThrows(IllegalArgumentException::class.java) {
            build(pack = spec.copy(packageName = "com.bad-name"))
        }
        val invalid = spec.entries.first().copy(componentName = "ComponentInfo{bad-name/.Main}")
        assertThrows(IllegalArgumentException::class.java) {
            build(pack = spec.copy(entries = listOf(invalid)))
        }
    }

    @Test
    fun sameSigningDirectoryPreservesCertificateAcrossBuilds() {
        fun fingerprint(apk: File): ByteArray {
            val result = ApkVerifier.Builder(apk).build().verify()
            assertTrue(result.allErrors.toString(), result.isVerified)
            return MessageDigest.getInstance("SHA-256").digest(result.signerCertificates.single().encoded)
        }
        val first = fingerprint(build("first.apk"))
        val second = fingerprint(build("second.apk", spec.copy(versionCode = spec.versionCode + 1)))
        assertArrayEquals(first, second)
    }

    @Test
    fun v2SignatureVerifiesIndependentlyOfV3() {
        // The default verifier can select v3 for minSdk 29. Check the v2 block in isolation.
        val result = ApkVerifier.Builder(build())
            .setMinCheckedPlatformVersion(24)
            .setMaxCheckedPlatformVersion(27)
            .build()
            .verify()
        assertTrue(result.allErrors.toString(), result.isVerified)
        assertTrue(result.isVerifiedUsingV2Scheme)
    }

    @Test
    fun aapt2ReadsPackageManifestFilterAndResources() {
        val aapt2 = buildTools.resolve("aapt2")
        assumeTrue("Missing $aapt2", aapt2.isFile)
        val apk = build().absolutePath
        val badging = runTool(aapt2, "dump", "badging", apk)
        assertTrue(badging, "package: name='${spec.packageName}'" in badging)
        val manifest = runTool(aapt2, "dump", "xmltree", apk, "--file", "AndroidManifest.xml")
        assertTrue(manifest, "org.adw.launcher.THEMES" in manifest)
        val filter = runTool(aapt2, "dump", "xmltree", apk, "--file", "res/xml/appfilter.xml")
        assertTrue(filter, "ComponentInfo" in filter)
        runTool(aapt2, "dump", "resources", apk)
    }

    @Test
    fun apksignerVerifiesV2AndV3Signatures() {
        val signer = buildTools.resolve("apksigner")
        assumeTrue("Missing $signer", signer.isFile)
        val output = runTool(signer, "verify", "--verbose", "--min-sdk-version", "24", build().absolutePath)
        assertTrue(output, "Verified using v2 scheme (APK Signature Scheme v2): true" in output)
        assertTrue(output, "Verified using v3 scheme (APK Signature Scheme v3): true" in output)
    }

    private fun runTool(tool: File, vararg args: String): String {
        val log = temp.newFile()
        val command = ProcessBuilder(tool.absolutePath, *args).redirectErrorStream(true).redirectOutput(log)
        val javaHome = File("/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home")
        if (tool.name == "apksigner" && javaHome.isDirectory) {
            command.environment()["JAVA_HOME"] = javaHome.absolutePath
        }
        val process = command.start()
        try {
            assertTrue("Timed out: ${command.command()}", process.waitFor(30, TimeUnit.SECONDS))
            val output = log.readText()
            assertEquals("${command.command()}\n$output", 0, process.exitValue())
            return output
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }
}
