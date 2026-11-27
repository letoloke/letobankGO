package com.letobank.companion

import android.content.Context
import androidx.core.content.edit

/** Small key/value store for the server address, token and cached metadata. */
class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("letobank", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = sp.getString(KEY_URL, "").orEmpty()
        set(value) {
            sp.edit { putString(KEY_URL, value.trim().trimEnd('/')) }
        }

    var token: String
        get() = sp.getString(KEY_TOKEN, "").orEmpty()
        set(value) {
            sp.edit { putString(KEY_TOKEN, value.trim()) }
        }

    var metaJson: String
        get() = sp.getString(KEY_META, "").orEmpty()
        set(value) {
            sp.edit { putString(KEY_META, value) }
        }

    val meta: Meta
        get() = Meta.parse(metaJson) ?: Meta.EMPTY

    var lastSync: Long
        get() = sp.getLong(KEY_LAST_SYNC, 0L)
        set(value) {
            sp.edit { putLong(KEY_LAST_SYNC, value) }
        }

    /** Last sync failure, empty when the last attempt succeeded. */
    var lastError: String
        get() = sp.getString(KEY_LAST_ERROR, "").orEmpty()
        set(value) {
            sp.edit { putString(KEY_LAST_ERROR, value) }
        }

    val configured: Boolean
        get() = serverUrl.isNotBlank() && token.isNotBlank()

    private companion object {
        const val KEY_URL = "server_url"
        const val KEY_TOKEN = "token"
        const val KEY_META = "meta_json"
        const val KEY_LAST_SYNC = "last_sync"
        const val KEY_LAST_ERROR = "last_error"
    }
}
