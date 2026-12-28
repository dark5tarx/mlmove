package com.mlmove.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Observer
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.mlmove.app.data.AppConfig
import com.mlmove.app.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    data class UiState(
        val baseUrl: String = "",
        val token: String = "",
        val notificationsEnabled: Boolean = true,
        val syncing: Boolean = false,
        val lastSyncAt: Long? = null,
        val lastDate: String? = null,
        val lastError: String? = null,
        val lastSavedPath: String? = null,
        val lastCount: Long? = null,
    )

    private val config = AppConfig(application)
    private val _uiState = MutableStateFlow(readState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val workObserver = Observer<List<WorkInfo>> { infos ->
        val info = infos.firstOrNull()
        val syncing = info != null && (
            info.state == WorkInfo.State.ENQUEUED ||
                info.state == WorkInfo.State.RUNNING ||
                info.state == WorkInfo.State.BLOCKED
            )
        _uiState.update { readState().copy(syncing = syncing) }
    }

    init {
        WorkManager.getInstance(application)
            .getWorkInfosForUniqueWorkLiveData(SyncScheduler.NOW_WORK)
            .observeForever(workObserver)
    }

    override fun onCleared() {
        WorkManager.getInstance(getApplication())
            .getWorkInfosForUniqueWorkLiveData(SyncScheduler.NOW_WORK)
            .removeObserver(workObserver)
        super.onCleared()
    }

    private fun readState(): UiState {
        val settings = config.settings()
        return UiState(
            baseUrl = settings.baseUrl,
            token = settings.token,
            notificationsEnabled = settings.notificationsEnabled,
            lastSyncAt = config.lastSyncAt(),
            lastDate = config.lastDate(),
            lastError = config.lastError(),
            lastSavedPath = config.lastSavedPath(),
            lastCount = config.lastCount(),
        )
    }

    fun saveSettings(baseUrl: String, token: String, notificationsEnabled: Boolean) {
        config.saveSettings(baseUrl, token, notificationsEnabled)
        _uiState.update { readState().copy(syncing = it.syncing) }
    }

    fun syncNow() {
        _uiState.update { it.copy(syncing = true) }
        SyncScheduler.runNow(getApplication())
    }

    fun refresh() {
        _uiState.update { readState().copy(syncing = it.syncing) }
    }
}
