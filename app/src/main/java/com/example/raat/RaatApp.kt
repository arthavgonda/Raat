package com.example.raat

import android.app.Application

class RaatApp : Application() {
    val repo by lazy { Repo(this) }

    override fun onCreate() {
        super.onCreate()
        Notifier(this).createChannels(stringsFor(repo.state.value.lang))
    }
}
