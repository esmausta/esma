package com.pencere.app

import android.app.Application

class PencereApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WidgetWorker.schedule(this)
    }
}
