package de.clio.core.data.backup

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import de.clio.core.logging.api.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.AppScope
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@SingleIn(AppScope::class)
@Inject
public class CloudSecretCipher {

  public fun encrypt(plainText: String): String {
    if (plainText.isEmpty()) return ""
    if (plainText.startsWith(PREFIX)) return plainText
    return runCatching {
      val key = getOrCreateSecretKey() ?: return plainText
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, key)
      val iv = cipher.iv
      val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
      val combined = ByteArray(iv.size + encrypted.size)
      System.arraycopy(iv, 0, combined, 0, iv.size)
      System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
      PREFIX + Base64.getEncoder().encodeToString(combined)
    }.getOrElse { error ->
      Logger.w(error, "Keystore encryption unavailable; falling back to private app storage")
      plainText
    }
  }

  public fun decrypt(storedValue: String): String {
    if (storedValue.isEmpty()) return ""
    if (!storedValue.startsWith(PREFIX)) return storedValue
    return runCatching {
      val key = getOrCreateSecretKey() ?: return ""
      val raw = Base64.getDecoder().decode(storedValue.removePrefix(PREFIX))
      if (raw.size <= GCM_IV_LENGTH) return ""
      val iv = raw.copyOfRange(0, GCM_IV_LENGTH)
      val ciphertext = raw.copyOfRange(GCM_IV_LENGTH, raw.size)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
      String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrElse { error ->
      Logger.w(error, "Failed to decrypt stored cloud secret")
      ""
    }
  }

  private fun getOrCreateSecretKey(): SecretKey? {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
    keyStore.load(null)
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .build()
    generator.init(spec)
    return generator.generateKey()
  }

  private companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "tingyu_cloud_sync_aes_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "enc:v1:"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
  }
}
