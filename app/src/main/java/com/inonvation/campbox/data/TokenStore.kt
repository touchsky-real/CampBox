package com.inonvation.campbox.data

import android.content.Context

class TokenStore(context: Context) {
    private val prefs = openEncryptedPrefs(context, "secure_token")

    fun readToken(): String? = prefs.getString(KEY_TOKEN, null)

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_TOKEN).apply()
    }

    fun readPhone(): String? = prefs.getString(KEY_PHONE, null)

    fun savePhone(phone: String) {
        prefs.edit().putString(KEY_PHONE, phone).apply()
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_PHONE = "phone"
    }
}
