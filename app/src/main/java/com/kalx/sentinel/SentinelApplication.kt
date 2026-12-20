package com.kalx.sentinel

import android.app.Application
import com.kalx.sentinel.di.AppContainer

class SentinelApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
