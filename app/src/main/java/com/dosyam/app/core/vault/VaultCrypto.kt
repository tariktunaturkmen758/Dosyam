package com.dosyam.app.core.vault

import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.subtle.AesGcmHkdfStreaming
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Kasanın açık oturumu: 32 baytlık ana anahtar. Kilitlenince bırakılır. */
class VaultKey(internal val bytes: ByteArray) {
    /** İçerik dosyaları için akış şifreleme (1 MB dilimler: büyük videolar belleğe alınmaz). */
    val streaming: StreamingAead by lazy { AesGcmHkdfStreaming(bytes, "HmacSha256", 32, 1 shl 20, 0) }
}

/** Kasanın şifreleme yapı taşları; Android'e bağlı değil (birim testleriyle denenir). */
object VaultCrypto {
    private const val GCM_IV = 12
    private const val GCM_TAG_BITS = 128
    private val random = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also(random::nextBytes)

    /** PIN'den sarma anahtarı türetir (PBKDF2-HMAC-SHA256). */
    fun deriveKek(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** AES-256-GCM: çıktı = iv || şifreli metin+etiket. [aad] ayrı bağlamların karışmasını önler. */
    fun seal(key: ByteArray, plain: ByteArray, aad: ByteArray): ByteArray {
        val iv = randomBytes(GCM_IV)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        c.updateAAD(aad)
        return iv + c.doFinal(plain)
    }

    /** [seal]'in tersi; anahtar yanlışsa ya da veri bozuksa null. */
    fun open(key: ByteArray, sealed: ByteArray, aad: ByteArray): ByteArray? {
        if (sealed.size < GCM_IV + GCM_TAG_BITS / 8) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, sealed, 0, GCM_IV))
        c.updateAAD(aad)
        return try {
            c.doFinal(sealed, GCM_IV, sealed.size - GCM_IV)
        } catch (e: AEADBadTagException) {
            null
        }
    }
}
