package com.nessunafiore.meisplayer

import android.app.Application

class MeisApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.get(this).sync
    }
}
