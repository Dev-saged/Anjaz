package com.anjaz.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AnjazApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var updates: com.anjaz.app.update.UpdateManager
    @Inject lateinit var downloads: com.anjaz.app.downloads.DownloadCenter

    override fun onCreate() {
        super.onCreate()
        com.anjaz.app.core.CrashLog.install(this)
        com.anjaz.app.push.Notifications.createChannels(this)
        com.anjaz.app.data.ChatSeen.load(this, System.currentTimeMillis())
        com.anjaz.app.update.UpdateCheckWorker.schedule(this)
        com.anjaz.app.pack.PackPrefetchWorker.schedule(this)
        downloads.startNotifier()
        Thread { runCatching { updates.restore() } }.start()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
