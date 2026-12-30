package com.mlmove.app.sync

import android.content.Context
import com.mlmove.app.data.ApiClient
import com.mlmove.app.data.AppConfig
import com.mlmove.app.data.JsonSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SyncRunner {
    data class Outcome(
        val success: Boolean,
        val retryable: Boolean,
        val date: String? = null,
        val count: Long? = null,
        val savedPath: String? = null,
        val error: String? = null,
    )

    suspend fun run(context: Context): Outcome = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val config = AppConfig(appContext)
        val settings = config.settings()

        if (settings.baseUrl.isBlank() || settings.token.isBlank()) {
            val message = "Server URL or token not set"
            config.recordError(message)
            return@withContext Outcome(success = false, retryable = false, error = message)
        }

        try {
            val result = ApiClient(settings.baseUrl, settings.token).fetchLatest()
            val path = JsonSaver.save(
                context = appContext,
                date = result.date,
                body = result.body,
                treeUriString = config.saveTreeUri(),
            )
            config.recordSuccess(result.date, path, result.count)
            Notifier(appContext).notifySuccess(
                date = result.date,
                count = result.count,
                path = path,
                enabled = settings.notificationsEnabled,
            )
            Outcome(
                success = true,
                retryable = false,
                date = result.date,
                count = result.count,
                savedPath = path,
            )
        } catch (e: Exception) {
            val message = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            config.recordError(message)
            Notifier(appContext).notifyError(
                message = message,
                enabled = settings.notificationsEnabled,
            )
            Outcome(success = false, retryable = true, error = message)
        }
    }
}
