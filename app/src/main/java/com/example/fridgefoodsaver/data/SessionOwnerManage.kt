package com.example.fridgefoodsaver.data

import android.content.Context

class SessionOwnerManager(context: Context) {

    private val prefs = context.getSharedPreferences("fridge_session_prefs", Context.MODE_PRIVATE)

    fun getCurrentOwnerKey(): String {
        return prefs.getString(KEY_ACTIVE_OWNER, "") ?: ""
    }

    fun setCurrentOwnerKey(ownerKey: String) {
        prefs.edit().putString(KEY_ACTIVE_OWNER, ownerKey.trim()).apply()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_ACTIVE_OWNER).apply()
    }

    companion object {
        private const val KEY_ACTIVE_OWNER = "active_owner_key"
    }
}