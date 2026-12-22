package com.patriziopezzilli.mypantry

import android.app.Application
import com.patriziopezzilli.mypantry.core.AppDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MyPantryApplication : Application() {
    lateinit var dependencies: AppDependencies
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        dependencies = AppDependencies(this)
        appScope.launch {
            dependencies.onLaunch()
        }
    }
}
