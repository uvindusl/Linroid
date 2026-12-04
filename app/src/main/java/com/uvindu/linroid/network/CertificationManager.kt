package com.uvindu.linroid.network

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object CertificationManager {
    private const val PREFS_NAME = "linroid_certs"
    private const val KEY_PRIVATE = "private_key_b64"
    private const val KEY_CERT = "certificate_b64"

    /**
     * Loads the phone's RSA private key and X.509 certificate from SharedPreferences,
     * or generates and saves a new 2048-bit RSA identity on first launch.
     */
    fun getOrCreateIdentity(context: Context): Pair<PrivateKey, X509Certificate> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val privB64 = prefs.getString(KEY_PRIVATE, null)
        val certB64 = prefs.getString(KEY_CERT, null)

        if (!privB64.isNullOrBlank() && !certB64.isNullOrBlank()) {
            try {
                val privBytes = Base64.decode(privB64, Base64.NO_WRAP)
                val certBytes = Base64.decode(certB64, Base64.NO_WRAP)
                val privateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(PKCS8EncodedKeySpec(privBytes))
                val cert = CertificateFactory.getInstance("X.509")
                    .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
                return privateKey to cert
            } catch (_: Exception) {
                // Regenerate if corrupted
            }
        }

        val keyPair = KeyPairGenerator.getInstance("RSA").apply {
            initialize(2048)
        }.generateKeyPair()

        val deviceId = DeviceIdentity.getDeviceId(context)
        val cert = generateSelfSignedX509(keyPair.private, keyPair.public.encoded, deviceId)

        prefs.edit {
            putString(KEY_PRIVATE, Base64.encodeToString(keyPair.private.encoded, Base64.NO_WRAP))
            putString(KEY_CERT, Base64.encodeToString(cert.encoded, Base64.NO_WRAP))
        }

        return keyPair.private to cert
    }

    /**
     * Builds an SSLContext for TLS connections using our own certificate and key.
     * If [expectedPeerCert] is provided (paired device), verifies the Linux PC's cert matches;
     * otherwise accepts the cert and passes its bytes to [onPeerCert].
     */
    fun createSslContext(
        context: Context,
        expectedPeerCert: ByteArray? = null,
        onPeerCert: (ByteArray) -> Unit = {}
    ): SSLContext {
        val (privateKey, cert) = getOrCreateIdentity(context)

        val keyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setKeyEntry("linroid", privateKey, charArrayOf(), arrayOf(cert))
        }

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, charArrayOf())
        }

        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                verifyPeer(chain)
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                verifyPeer(chain)
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

            private fun verifyPeer(chain: Array<out X509Certificate>?) {
                val peerCert = chain?.firstOrNull()?.encoded
                    ?: throw SecurityException("Peer presented no certificate")
                if (expectedPeerCert != null && !peerCert.contentEquals(expectedPeerCert)) {
                    throw SecurityException("Peer certificate mismatch")
                }
                onPeerCert(peerCert)
            }
        }

        return SSLContext.getInstance("TLSv1.2").apply {
            init(kmf.keyManagers, arrayOf<TrustManager>(trustManager), null)
        }
    }

    /**
     * Builds and signs a minimal ASN.1 DER X.509 v3 self-signed certificate
     * with Common Name (CN) set to [commonName] (our KDE Connect deviceId).
     */
    private fun generateSelfSignedX509(
        privateKey: PrivateKey,
        subjectPublicKeyInfo: ByteArray,
        commonName: String
    ): X509Certificate {
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 86_400_000L) // -1 day
        val notAfter = Date(now + 10L * 365 * 86_400_000L) // +10 years

        val sha256RsaAlgId = derSeq(
            byteArrayOf(
                0x06, 0x09, 0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B, // 1.2.840.113549.1.1.11
                0x05, 0x00 // NULL
            )
        )

        val cnBytes = commonName.toByteArray(Charsets.UTF_8)
        val rdnSeq = derSeq(
            derSet(
                derSeq(
                    byteArrayOf(0x06, 0x03, 0x55, 0x04, 0x03) + // OID 2.5.4.3 (CN)
                            derTag(0x0C, cnBytes) // UTF8String
                )
            )
        )

        val validity = derSeq(
            derUtcTime(notBefore) + derUtcTime(notAfter)
        )

        val serial = BigInteger.valueOf(now).toByteArray()
        val tbs = derSeq(
            byteArrayOf(0xA0.toByte(), 0x03, 0x02, 0x01, 0x02) + // version v3
                    derTag(0x02, serial) +
                    sha256RsaAlgId +
                    rdnSeq +
                    validity +
                    rdnSeq +
                    subjectPublicKeyInfo
        )

        val sigBytes = Signature.getInstance("SHA256withRSA").run {
            initSign(privateKey)
            update(tbs)
            sign()
        }

        val fullCertDer = derSeq(
            tbs + sha256RsaAlgId + derTag(0x03, byteArrayOf(0x00) + sigBytes)
        )

        return CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(fullCertDer)) as X509Certificate
    }

    /** Encodes a Date as an ASN.1 DER UTCTime field (yyMMddHHmmssZ). */
    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derTag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    /** Wraps bytes in an ASN.1 DER SEQUENCE (tag 0x30). */
    private fun derSeq(content: ByteArray) = derTag(0x30, content)

    /** Wraps bytes in an ASN.1 DER SET (tag 0x31). */
    private fun derSet(content: ByteArray) = derTag(0x31, content)

    /** Encodes a TLV (Tag-Length-Value) block in ASN.1 DER format. */
    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> out.write(len)
            len < 256 -> {
                out.write(0x81)
                out.write(len)
            }
            else -> {
                out.write(0x82)
                out.write((len shr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }
}