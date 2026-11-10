package com.sunmi.tapro.taplink.saf

import android.app.Application
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.util.TaplinkSdkInitializer
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SafDemoApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        try {
            DependencyProvider.init(this)
            SafDependencies.init(this)
            TaplinkSdkInitializer.initFromPreferences(this)
            applicationScope.launch {
                val manager = DependencyProvider.connectionManager
                manager.connectionState.collect { state ->
                    if (state is ConnectionState.Connected && state.mode != ConnectionMode.CLOUD) {
                        SafDependencies.safResultCoordinator.feature.refresh(manager.connectionGeneration to state)
                    } else {
                        SafDependencies.safResultCoordinator.feature.stop()
                    }
                }
            }
            DependencyProvider.connectionManager.connect()
            TLog.Log(TAG, "SAF demo initialized and connection started")
        } catch (error: Exception) {
            TLog.LogE(TAG, "Failed to initialize SAF demo", error)
        }
    }

    override fun onTerminate() {
        applicationScope.cancel()
        if (DependencyProvider.isInitialized()) {
            SafDependencies.safResultCoordinator.close()
            DependencyProvider.connectionManager.disconnect()
        }
        super.onTerminate()
    }

    private companion object {
        const val TAG = "SafDemoApp"
    }
}
