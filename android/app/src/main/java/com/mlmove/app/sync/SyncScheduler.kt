package com.mlmove.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mlmove.app.data.AppConfig
import com.mlmove.app.data.JsonSaver
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

object SyncScheduler {
    const val PERIODIC_WORK = "mlmove-daily"
    const val NOW_WORK = "mlmove-now"

    private val DAILY_RUN_TIME: LocalTime = LocalTime.of(0, 10)
    private val CATCH_UP_AFTER: LocalTime = LocalTime.of(0, 10)

    fun scheduleDaily(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(
            24,
            TimeUnit.HOURS,
            15,
            TimeUnit.MINUTES,
        )
            .setInitialDelay(initialDelayMs(), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(NOW_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun catchUpIfNeeded(context: Context) {
        val appContext = context.applicationContext
        val now = Instant.now().atZone(ZoneOffset.UTC)
        val today = now.toLocalDate().toString()
        if (now.toLocalTime().isBefore(CATCH_UP_AFTER)) return

        val config = AppConfig(appContext)
        val lastDate = config.lastDate()
        if (lastDate == today && JsonSaver.exists(appContext, today, config.saveTreeUri())) return

        runNow(appContext)
    }

    fun initialDelayMs(nowMs: Long = System.currentTimeMillis()): Long {
        val now = Instant.ofEpochMilli(nowMs).atZone(ZoneOffset.UTC)
        var next = now.toLocalDate().atTime(DAILY_RUN_TIME).atZone(ZoneOffset.UTC)
        if (!next.isAfter(now)) {
            next = next.plusDays(1)
        }
        return Duration.between(now, next).toMillis()
    }
}
