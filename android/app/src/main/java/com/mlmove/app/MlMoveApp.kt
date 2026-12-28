package com.mlmove.app

import android.app.Application
import com.mlmove.app.sync.Notifier
import com.mlmove.app.sync.SyncScheduler

class MlMoveApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier(this).createChannels()
        SyncScheduler.scheduleDaily(this)
    }
}
