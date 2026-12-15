package com.samur005.rwxadmin

import android.app.Application
import android.content.Context
import com.samur005.rwxadmin.data.AppSettings
import com.samur005.rwxadmin.data.PanelStore
import com.samur005.rwxadmin.data.Repo
import com.samur005.rwxadmin.net.ApiClient
import com.samur005.rwxadmin.work.MonitorWorker
import com.samur005.rwxadmin.work.Notifications

class App : Application() {
    lateinit var container: Container
        private set

    override fun onCreate() {
        super.onCreate()
        com.samur005.rwxadmin.util.CrashLog.install(this)
        container = Container(this)
        Notifications.createChannels(this)
        MonitorWorker.schedule(this)
    }
}

class Container(context: Context) {
    val store = PanelStore(context)
    val settings = AppSettings(context)
    val api = ApiClient(context)
    val repo = Repo(api, store)
}

val Context.container: Container get() = (applicationContext as App).container
