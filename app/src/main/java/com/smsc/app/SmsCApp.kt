package com.smsc.app

import android.app.Application
import com.smsc.app.sms.Notifications

class SmsCApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}
