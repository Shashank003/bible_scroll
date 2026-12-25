package com.coderustlers.stillword

import android.app.Application

class StillwordApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Subscriptions.configure(this)
    }
}
