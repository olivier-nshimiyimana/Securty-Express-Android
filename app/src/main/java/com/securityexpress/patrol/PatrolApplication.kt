package com.securityexpress.patrol

import android.app.Application

class PatrolApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AlertNotifications.ensureChannel(this)
    }
}
