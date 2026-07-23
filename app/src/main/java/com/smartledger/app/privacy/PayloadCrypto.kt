package com.smartledger.app.privacy

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:本地 AES-GCM 加密原始采集数据；送大模型前脱敏并做传输编码
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.4.0      新增本地加密与传输保护
 */
@Singleton
class PayloadCrypto @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("payload_crypto", Context.MODE_PRIVATE)
    private val keyBytes: ByteArray by lazy { loadOrCreateKey() }

    /**
     * 方法描述:AES-GCM 加密明文（落库用，前缀 ENC1:）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.String
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun encryptAtRest(plain: String): String {
        if (plain.startsWith(PREFIX)) return plain
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(iv.size + encrypted.size).put(iv).put(encrypted).array()
        return PREFIX + Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    /**
     * 方法描述:解密落库密文；非密文原样返回
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.String
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun decryptAtRest(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        val packed = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
        val buf = ByteBuffer.wrap(packed)
        val iv = ByteArray(12)
        buf.get(iv)
        val encrypted = ByteArray(buf.remaining())
        buf.get(encrypted)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    /**
     * 方法描述:送大模型前：脱敏 + Base64 传输编码（避免明文直出日志/中间层）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.String
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun protectForLlm(plain: String): String {
        val redacted = PrivacyRedactor.redact(plain)
        return Base64.encodeToString(redacted.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun loadOrCreateKey(): ByteArray {
        val existing = prefs.getString(KEY, null)
        if (existing != null) return Base64.decode(existing, Base64.NO_WRAP)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val seed = (contextInstallId() + System.nanoTime()).toCharArray()
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(seed, salt, 12000, 256)
        val key = factory.generateSecret(spec).encoded.copyOf(16)
        prefs.edit()
            .putString(KEY, Base64.encodeToString(key, Base64.NO_WRAP))
            .putString(SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .apply()
        return key
    }

    private fun contextInstallId(): String {
        return prefs.getString(INSTALL, null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString(INSTALL, it).apply()
        }
    }

    companion object {
        private const val PREFIX = "ENC1:"
        private const val KEY = "aes_key"
        private const val SALT = "aes_salt"
        private const val INSTALL = "install_id"
    }
}
