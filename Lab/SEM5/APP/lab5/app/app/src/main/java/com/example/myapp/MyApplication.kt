
package com.example.myapp

import android.app.Application
import android.util.Log
import com.example.myapp.core.TAG
import com.example.myapp.core.notifications.NotificationHelper
import com.example.myapp.todo.worker.SyncWorkScheduler

class MyApplication : Application() {

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "init")
        container = AppContainer(this)
        container.startHealthMonitor()
        NotificationHelper.createChannel(this)
        SyncWorkScheduler.schedule(this)
    }
}
