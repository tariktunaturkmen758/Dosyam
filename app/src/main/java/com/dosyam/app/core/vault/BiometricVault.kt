package com.dosyam.app.core.vault

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Parmak iziyle açma: ana anahtar, Android Keystore'da yalnız güçlü biyometriyle kullanılabilen bir anahtarla
 * ikinci kez sarılır ve uygulamanın özel ayarlarında tutulur. PIN her zaman geçerli kalır.
 * Yeni parmak izi eklenirse Keystore anahtarı geçersizleşir → özellik kapanır, PIN istenir.
 */
class BiometricVault(private val context: Context) {
    private val prefs = context.getSharedPreferences("kasa_biyometri", Context.MODE_PRIVATE)

    fun isAvailable(): Boolean =
        context.getSystemService(BiometricManager::class.java)?.canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    fun isEnabled(): Boolean = prefs.contains(KEY_DATA)

    fun disable() {
        prefs.edit().clear().apply()
        runCatching { keyStore().deleteEntry(ALIAS) }
    }

    /** Parmak izi doğrulanınca [key]'i saklar. */
    fun enable(key: VaultKey, onDone: (String?) -> Unit) {
        val cipher = try {
            Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, newKey()) }
        } catch (e: Exception) {
            onDone(str(R.string.bio_unavailable, e.message))
            return
        }
        prompt(str(R.string.bio_enable), cipher, onDone) { c ->
            val sealed = c.doFinal(key.bytes)
            prefs.edit()
                .putString(KEY_IV, Base64.encodeToString(c.iv, Base64.NO_WRAP))
                .putString(KEY_DATA, Base64.encodeToString(sealed, Base64.NO_WRAP))
                .apply()
            onDone(null)
        }
    }

    /** Parmak iziyle kasayı açar; iptalde [onFail] null, hatada mesaj alır. */
    fun unlock(onKey: (VaultKey) -> Unit, onFail: (String?) -> Unit) {
        val iv = prefs.getString(KEY_IV, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        val data = prefs.getString(KEY_DATA, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        val secret = runCatching { keyStore().getKey(ALIAS, null) as? SecretKey }.getOrNull()
        if (iv == null || data == null || secret == null) {
            disable()
            onFail(str(R.string.bio_no_record))
            return
        }
        val cipher = try {
            Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, iv)) }
        } catch (e: KeyPermanentlyInvalidatedException) {
            disable()
            onFail(str(R.string.bio_changed))
            return
        } catch (e: Exception) {
            onFail(str(R.string.bio_unavailable, e.message))
            return
        }
        prompt(str(R.string.vault_unlock), cipher, onFail) { c -> onKey(VaultKey(c.doFinal(data))) }
    }

    private fun prompt(title: String, cipher: Cipher, onFail: (String?) -> Unit, onSuccess: (Cipher) -> Unit) {
        val executor = context.mainExecutor
        BiometricPrompt.Builder(context)
            .setTitle(title)
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButton(str(R.string.bio_use_pin), executor) { _, _ -> onFail(null) }
            .build()
            .authenticate(BiometricPrompt.CryptoObject(cipher), CancellationSignal(), executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val c = result.cryptoObject?.cipher ?: return onFail(str(R.string.bio_failed))
                    try {
                        onSuccess(c)
                    } catch (e: Exception) {
                        onFail(str(R.string.bio_failed))
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val cancelled = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    onFail(if (cancelled) null else errString.toString())
                }
            })
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun newKey(): SecretKey {
        runCatching { keyStore().deleteEntry(ALIAS) }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                .setInvalidatedByBiometricEnrollment(true)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val ALIAS = "dosyam_kasa_biyometri"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val KEY_IV = "iv"
        const val KEY_DATA = "anahtar"
    }
}
