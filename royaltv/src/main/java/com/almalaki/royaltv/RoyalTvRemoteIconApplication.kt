package com.almalaki.royaltv

import android.app.Application

class RoyalTvRemoteIconApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RemoteAppIconSync.initialize(this)
    }
}
