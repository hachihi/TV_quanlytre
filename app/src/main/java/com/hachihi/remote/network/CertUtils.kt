package com.hachihi.remote.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Generates and stores self-signed X.509 v3 RSA client certificates for Android TV Remote v2 TLS.
 * Private keys and certificates are encrypted at rest with AES-256-GCM backed by Android Keystore.
 */
object CertUtils {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val WRAP_KEY_ALIAS = "hachihi_cert_wrap_key"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128

    data class ClientIdentity(
        val cert: X509Certificate,
        val privateKey: PrivateKey
    )

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(WRAP_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        kg.init(
            KeyGenParameterSpec.Builder(
                WRAP_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return kg.generateKey()
    }

    private fun encryptBytes(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val enc = cipher.doFinal(plain)
        return ByteArray(iv.size + enc.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(enc, 0, this, iv.size, enc.size)
        }
    }

    private fun decryptBytes(blob: ByteArray): ByteArray {
        require(blob.size > GCM_IV_LEN) { "Encrypted blob too short" }
        val iv = blob.copyOfRange(0, GCM_IV_LEN)
        val enc = blob.copyOfRange(GCM_IV_LEN, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(enc)
    }

    fun loadOrCreateIdentity(context: Context, ip: String): ClientIdentity {
        val dir = File(context.filesDir, "certs/$ip").apply { mkdirs() }
        val certEnc = File(dir, "cert.enc")
        val keyEnc = File(dir, "key.enc")
        val legacyCert = File(dir, "cert.der")
        val legacyKey = File(dir, "key.der")

        // Migrate any legacy plaintext DER files into Android Keystore encrypted storage
        if (legacyCert.exists() && legacyKey.exists() && (!certEnc.exists() || !keyEnc.exists())) {
            runCatching {
                certEnc.writeBytes(encryptBytes(legacyCert.readBytes()))
                keyEnc.writeBytes(encryptBytes(legacyKey.readBytes()))
            }
            legacyCert.delete()
            legacyKey.delete()
        }

        if (certEnc.exists() && keyEnc.exists()) {
            try {
                val cf = CertificateFactory.getInstance("X.509")
                val cert = cf.generateCertificate(ByteArrayInputStream(decryptBytes(certEnc.readBytes()))) as X509Certificate
                val keySpec = PKCS8EncodedKeySpec(decryptBytes(keyEnc.readBytes()))
                val priv = KeyFactory.getInstance("RSA").generatePrivate(keySpec)
                return ClientIdentity(cert, priv)
            } catch (_: Exception) {
                // Regenerate corrupted or invalidated identity
            }
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val kp = kpg.generateKeyPair()
        val certBytes = buildSelfSignedX509Der(kp, "HACHIHI Smart Remote")
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate

        certEnc.writeBytes(encryptBytes(certBytes))
        keyEnc.writeBytes(encryptBytes(kp.private.encoded))
        legacyCert.delete()
        legacyKey.delete()
        return ClientIdentity(cert, kp.private)
    }

    fun copyIdentity(context: Context, fromIp: String, toIp: String): Boolean {
        val src = File(context.filesDir, "certs/$fromIp")
        val dst = File(context.filesDir, "certs/$toIp")
        val sc = File(src, "cert.enc")
        val sk = File(src, "key.enc")
        if (!sc.exists() || !sk.exists()) return false
        dst.mkdirs()
        sc.copyTo(File(dst, "cert.enc"), overwrite = true)
        sk.copyTo(File(dst, "key.enc"), overwrite = true)
        return true
    }

    fun createSslContext(identity: ClientIdentity): Pair<SSLContext, Array<X509Certificate?>> {
        val serverCertHolder = arrayOfNulls<X509Certificate>(1)
        val ks = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setKeyEntry("client", identity.privateKey, charArrayOf(), arrayOf(identity.cert))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(ks, charArrayOf())
        }
        // LAN-only self-signed TV certificates: capture peer cert for Polo SHA-256 PIN verification.
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                if (chain.isNotEmpty()) serverCertHolder[0] = chain[0]
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        // Android mặc định chỉ gửi chứng chỉ máy khách khi "issuer" khớp danh sách CA của TV -> chứng chỉ tự ký
        // có thể không bao giờ được gửi. Luôn gửi chứng chỉ của mình như các client Remote v2 khác.
        val base = kmf.keyManagers.filterIsInstance<javax.net.ssl.X509KeyManager>().first()
        val alwaysClient = object : javax.net.ssl.X509ExtendedKeyManager() {
            override fun chooseClientAlias(keyType: Array<String>?, issuers: Array<java.security.Principal>?, socket: java.net.Socket?): String? = "client"
            override fun chooseEngineClientAlias(keyType: Array<String>?, issuers: Array<java.security.Principal>?, engine: javax.net.ssl.SSLEngine?): String? = "client"
            override fun getClientAliases(keyType: String?, issuers: Array<java.security.Principal>?): Array<String>? = arrayOf("client")
            override fun getServerAliases(keyType: String?, issuers: Array<java.security.Principal>?): Array<String>? = null
            override fun chooseServerAlias(keyType: String?, issuers: Array<java.security.Principal>?, socket: java.net.Socket?): String? = null
            override fun getCertificateChain(alias: String?): Array<X509Certificate>? = base.getCertificateChain(alias)
            override fun getPrivateKey(alias: String?): PrivateKey? = base.getPrivateKey(alias)
        }
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(arrayOf<javax.net.ssl.KeyManager>(alwaysClient), trustAll, SecureRandom())
        return ctx to serverCertHolder
    }

    // ---- Minimal ASN.1 DER encoder ----
    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 0x80 -> out.write(len)
            len <= 0xFF -> { out.write(0x81); out.write(len) }
            len <= 0xFFFF -> { out.write(0x82); out.write((len ushr 8) and 0xFF); out.write(len and 0xFF) }
            else -> {
                out.write(0x83)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun derSeq(vararg items: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        items.forEach { out.write(it) }
        return derTag(0x30, out.toByteArray())
    }

    private fun derSet(vararg items: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        items.forEach { out.write(it) }
        return derTag(0x31, out.toByteArray())
    }

    private fun derInt(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())

    private fun derBitString(bytes: ByteArray): ByteArray {
        val wrapped = ByteArray(bytes.size + 1)
        wrapped[0] = 0
        System.arraycopy(bytes, 0, wrapped, 1, bytes.size)
        return derTag(0x03, wrapped)
    }

    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)

    private fun derOid(vararg arcs: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val enc = mutableListOf<Int>()
            enc.add(v and 0x7F)
            v = v ushr 7
            while (v > 0) {
                enc.add((v and 0x7F) or 0x80)
                v = v ushr 7
            }
            for (j in enc.indices.reversed()) out.write(enc[j])
        }
        return derTag(0x06, out.toByteArray())
    }

    private fun derUtcTime(date: Date): ByteArray {
        val sdf = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return derTag(0x17, sdf.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun buildSelfSignedX509Der(kp: KeyPair, commonName: String): ByteArray {
        val serial = BigInteger(63, SecureRandom()).abs().add(BigInteger.ONE)
        val sha256WithRsa = derSeq(derOid(1, 2, 840, 113549, 1, 1, 11), derNull())
        val cnAttr = derSeq(
            derOid(2, 5, 4, 3),
            derTag(0x0C, commonName.toByteArray(Charsets.UTF_8))
        )
        val name = derSeq(derSet(cnAttr))

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val notBefore = cal.time
        cal.add(Calendar.YEAR, 10)
        val notAfter = cal.time
        val validity = derSeq(derUtcTime(notBefore), derUtcTime(notAfter))

        val version = derTag(0xA0, derInt(BigInteger.valueOf(2)))
        val spki = kp.public.encoded
        val tbs = derSeq(version, derInt(serial), sha256WithRsa, name, validity, name, spki)

        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(kp.private)
        signer.update(tbs)
        val sigBytes = signer.sign()

        return derSeq(tbs, sha256WithRsa, derBitString(sigBytes))
    }
}
