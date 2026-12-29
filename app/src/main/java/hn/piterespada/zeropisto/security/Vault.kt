package hn.piterespada.zeropisto.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import hn.piterespada.zeropisto.data.FinanceDatabase
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A random database passphrase wrapped by a non-exportable Android Keystore key. */
class Vault(private val context: Context) {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)
    private val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val alias = "zeropisto-db-wrapper-v1"

    @Synchronized fun passphrase(): ByteArray {
        val encrypted = prefs.getString("wrapped", null)
        val key = store.getKey(alias, null) as? SecretKey
        if (encrypted != null) {
            checkNotNull(key) { "Vault key unavailable" }
            val bytes = Base64.decode(encrypted, Base64.NO_WRAP)
            require(bytes.size == 12 + 32 + 16)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            return cipher.doFinal(bytes.copyOfRange(12, bytes.size))
        }
        // Never replace a missing key in the presence of an existing encrypted database.
        check(!context.getDatabasePath(FinanceDatabase.NAME).exists()) { "Existing vault cannot be opened" }
        val wrappingKey = key ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
        val secret = ByteArray(32).also { SecureRandom().nextBytes(it) }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
            check(cipher.iv.size == 12)
            val wrapped = cipher.iv + cipher.doFinal(secret)
            check(prefs.edit().putString("wrapped", Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit())
            return secret
        } catch (e: Exception) {
            secret.fill(0)
            throw e
        }
    }
}
