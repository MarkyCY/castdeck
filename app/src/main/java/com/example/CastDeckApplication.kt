package com.example

import android.app.Application
import com.example.di.AppContainer

class CastDeckApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.playbackController.initialize()
    }

    override fun onTerminate() {
        container.localHttpServer.stop()
        container.playbackController.release()
        super.onTerminate()
    }
}
