package com.inonvation.campbox.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore

/**
 * 打开加密 SharedPreferences；当系统升级、换机恢复或锁屏重置导致 Keystore 密钥损坏时，
 * 清理损坏文件并重建，避免 App 卡死在启动闪退循环中。
 */
internal fun openEncryptedPrefs(context: Context, name: String): SharedPreferences {
    val appContext = context.applicationContext
    return try {
        createEncryptedPrefs(appContext, name)
    } catch (e: Exception) {
        Log.w("SecurePrefs", "加密存储 $name 打开失败，尝试清理后重建: ${e.javaClass.simpleName}: ${e.message}")
        runCatching { appContext.deleteSharedPreferences(name) }
        runCatching {
            createEncryptedPrefs(appContext, name)
        }.getOrElse { second ->
            // 主密钥本身损坏时清除主密钥后最后重试一次，仍失败则降级普通私有存储防启动崩死
            Log.w("SecurePrefs", "重建 $name 仍失败，重置 MasterKey 后重试: ${second.javaClass.simpleName}")
            runCatching {
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                appContext.deleteSharedPreferences(name)
            }
            runCatching { createEncryptedPrefs(appContext, name) }
                .getOrElse { appContext.getSharedPreferences("${name}_fallback", Context.MODE_PRIVATE) }
        }
    }
}

private fun createEncryptedPrefs(context: Context, name: String): SharedPreferences =
    EncryptedSharedPreferences.create(
        context,
        name,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
