package com.nicolastorreio.logme

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.nicolastorreio.logme.di.AppContainer

class LogmeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) = container.session.onAppBackgrounded()
                override fun onStart(owner: LifecycleOwner) = container.session.onAppForegrounded()
            },
        )
    }
}
