package com.chilltimer

import android.app.Application
import com.chilltimer.alarm.NotificationHelper

class ChillTimerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }
}
