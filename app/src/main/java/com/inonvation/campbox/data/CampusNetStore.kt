package com.inonvation.campbox.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * 校园网认证账号存储（学号 + 密码，仅用于向校园网网关认证）。
 * 密码用 EncryptedSharedPreferences 落盘，与 TokenStore 同一安全标准；
 * 历史明文文件 campus_net.xml 在首次读取时迁移进加密文件后删除。
 */
class CampusNetStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = EncryptedSharedPreferences.create(
        appContext,
        "secure_campus_net",
        MasterKey.Builder(appContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    init {
        migrateLegacyPlaintext()
    }

    fun getUsername(): String = prefs.getString("username", "") ?: ""
    fun getPassword(): String = prefs.getString("password", "") ?: ""
    fun hasSaved(): Boolean = getUsername().isNotBlank() && getPassword().isNotBlank()

    fun save(username: String, password: String) {
        prefs.edit()
            .putString("username", username)
            .putString("password", password)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
        legacyPrefs()?.edit()?.clear()?.apply()
    }

    /** 旧版本明文 campus_net.xml 中有账号时迁入加密文件，迁移成功即删除明文。 */
    private fun migrateLegacyPlaintext() {
        val legacy = legacyPrefs() ?: return
        val username = legacy.getString("username", null)
        val password = legacy.getString("password", null)
        if (username.isNullOrEmpty() || password.isNullOrEmpty()) return
        prefs.edit()
            .putString("username", username)
            .putString("password", password)
            .apply()
        legacy.edit().clear().apply()
        Log.i("CampusNetStore", "校园网账号已迁移到加密存储")
    }

    private fun legacyPrefs(): SharedPreferences? = try {
        appContext.getSharedPreferences("campus_net", Context.MODE_PRIVATE)
    } catch (_: Exception) {
        null
    }
}
