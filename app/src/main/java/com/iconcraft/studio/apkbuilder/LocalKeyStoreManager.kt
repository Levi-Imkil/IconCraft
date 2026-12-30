package com.iconcraft.studio.apkbuilder

import java.io.File
import java.io.RandomAccessFile
import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.security.auth.x500.X500Principal

object LocalKeyStoreManager {
    data class Identity(val privateKey: PrivateKey, val certificate: X509Certificate)

    private const val ALIAS = "iconcraft"
    private const val ALGORITHM = "SHA256withRSA"

    // PKCS#12 keeps the PKCS#8 key and certificate together. Access control relies
    // on the app-private directory because unattended signing has no user password.
    @Synchronized
    fun loadOrCreate(signingDir: File): Identity {
        Files.createDirectories(signingDir.toPath())
        val file = File(signingDir, "iconcraft.p12")
        val password = CharArray(0)
        val store = KeyStore.getInstance("PKCS12")
        RandomAccessFile(File(signingDir, "iconcraft.lock"), "rw").use { lockFile ->
            lockFile.channel.lock().use {
                if (file.exists()) {
                    file.inputStream().use { input -> store.load(input, password) }
                } else {
                    val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
                    val certificate = selfSigned(pair)
                    store.load(null, password)
                    store.setKeyEntry(ALIAS, pair.private, password, arrayOf(certificate))
                    val temp = File.createTempFile("iconcraft", ".tmp", signingDir)
                    try {
                        temp.outputStream().use { output -> store.store(output, password) }
                        Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE)
                    } finally {
                        temp.delete()
                    }
                }
            }
        }
        return Identity(
            store.getKey(ALIAS, password) as PrivateKey,
            store.getCertificate(ALIAS) as X509Certificate
        )
    }

    private fun selfSigned(pair: KeyPair): X509Certificate {
        // AlgorithmIdentifier: sha256WithRSAEncryption (1.2.840.113549.1.1.11), NULL.
        val algorithm = der(0x30, byteArrayOf(
            0x06, 0x09, 0x2a, 0x86.toByte(), 0x48, 0x86.toByte(), 0xf7.toByte(),
            0x0d, 0x01, 0x01, 0x0b, 0x05, 0x00
        ))
        val name = X500Principal("CN=IconCraft Local Pack").encoded
        val start = ZonedDateTime.now(ZoneOffset.UTC).withNano(0)
        val serial = BigInteger(159, SecureRandom()).setBit(0)
        val tbs = der(
            0x30,
            der(0xa0, der(0x02, byteArrayOf(2))), // explicit v3
            der(0x02, serial.toByteArray()),
            algorithm, name,
            der(0x30, time(start), time(start.plusYears(30))),
            name, pair.public.encoded
        )
        val signature = Signature.getInstance(ALGORITHM).run {
            initSign(pair.private)
            update(tbs)
            sign()
        }
        val encoded = der(0x30, tbs, algorithm, der(0x03, byteArrayOf(0), signature))
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(encoded.inputStream()) as X509Certificate
        certificate.verify(pair.public)
        return certificate
    }

    private fun time(date: ZonedDateTime): ByteArray {
        val utc = date.year in 1950..2049
        val format = if (utc) "yyMMddHHmmss'Z'" else "yyyyMMddHHmmss'Z'"
        val value = date.format(DateTimeFormatter.ofPattern(format, Locale.ROOT))
        return der(if (utc) 0x17 else 0x18, value.toByteArray(Charsets.US_ASCII))
    }

    private fun der(tag: Int, vararg fields: ByteArray): ByteArray {
        val size = fields.sumOf { it.size }
        val length = when {
            size < 128 -> byteArrayOf(size.toByte())
            size < 256 -> byteArrayOf(0x81.toByte(), size.toByte())
            else -> {
                require(size <= 0xffff)
                byteArrayOf(0x82.toByte(), (size ushr 8).toByte(), size.toByte())
            }
        }
        return fields.fold(byteArrayOf(tag.toByte()) + length) { bytes, field -> bytes + field }
    }
}
