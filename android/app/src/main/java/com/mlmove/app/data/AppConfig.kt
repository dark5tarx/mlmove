package com.mlmove.app.data

import android.content.Context

class AppConfig(context: Context) {
    data class Settings(
        val baseUrl: String,
        val token: String,
        val notificationsEnabled: Boolean,
    )

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun settings(): Settings = Settings(
        baseUrl = prefs.getString(KEY_BASE_URL, "") ?: "",
        token = prefs.getString(KEY_TOKEN, "") ?: "",
        notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, true),
    )

    fun saveSettings(baseUrl: String, token: String, notificationsEnabled: Boolean) {
        prefs.edit()
            .putString(KEY_BASE_URL, baseUrl.trim().trimEnd('/'))
            .putString(KEY_TOKEN, token.trim())
            .putBoolean(KEY_NOTIFICATIONS, notificationsEnabled)
            .apply()
    }

    fun saveTreeUri(): String? = prefs.getString(KEY_SAVE_TREE_URI, null)

    fun saveFolderLabel(): String =
        prefs.getString(KEY_SAVE_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_FOLDER_LABEL

    fun setSaveFolder(uri: String?, label: String) {
        val editor = prefs.edit()
        if (uri == null) {
            editor.remove(KEY_SAVE_TREE_URI)
        } else {
            editor.putString(KEY_SAVE_TREE_URI, uri)
        }
        editor.putString(KEY_SAVE_FOLDER_LABEL, label)
        editor.apply()
    }

    fun lastSyncAt(): Long? = prefs.getLong(KEY_LAST_SYNC_AT, -1L).takeIf { it > 0 }

    fun lastDate(): String? = prefs.getString(KEY_LAST_DATE, null)

    fun lastError(): String? = prefs.getString(KEY_LAST_ERROR, null)

    fun lastSavedPath(): String? = prefs.getString(KEY_LAST_PATH, null)

    fun lastCount(): Long? = prefs.getLong(KEY_LAST_COUNT, -1L).takeIf { it >= 0 }

    fun recordSuccess(date: String, path: String, count: Long) {
        prefs.edit()
            .putLong(KEY_LAST_SYNC_AT, System.currentTimeMillis())
            .putString(KEY_LAST_DATE, date)
            .putString(KEY_LAST_PATH, path)
            .putLong(KEY_LAST_COUNT, count)
            .remove(KEY_LAST_ERROR)
            .apply()
    }

    fun recordError(message: String) {
        prefs.edit()
            .putLong(KEY_LAST_SYNC_AT, System.currentTimeMillis())
            .putString(KEY_LAST_ERROR, message)
            .apply()
    }

    companion object {
        const val DEFAULT_FOLDER_LABEL = "Download/MLmove"

        private const val PREFS_NAME = "mlmove_prefs"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_TOKEN = "token"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        private const val KEY_LAST_DATE = "last_date"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_LAST_PATH = "last_path"
        private const val KEY_LAST_COUNT = "last_count"
        private const val KEY_SAVE_TREE_URI = "save_tree_uri"
        private const val KEY_SAVE_FOLDER_LABEL = "save_folder_label"
    }
}
