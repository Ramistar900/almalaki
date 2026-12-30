package com.almalaki.cafe

import android.app.Application

class AlmalakiRemoteIconApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RemoteAppIconSync.initialize(this)
    }
}
