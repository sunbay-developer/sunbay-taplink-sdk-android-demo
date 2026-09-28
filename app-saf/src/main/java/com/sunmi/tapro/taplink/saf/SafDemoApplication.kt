package com.sunmi.tapro.taplink.saf

import android.app.Application
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.util.TaplinkSdkInitializer
import com.sunmi.tapro.taplink.saf.di.SafDependencies

class SafDemoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            DependencyProvider.init(this)
            SafDependencies.init(this)
            TaplinkSdkInitializer.initFromPreferences(this)
            SafDependencies.safResultCoordinator.start()
            DependencyProvider.connectionManager.connect()
            TLog.Log(TAG, "SAF demo initialized and connection started")
        } catch (error: Exception) {
            TLog.LogE(TAG, "Failed to initialize SAF demo", error)
        }
    }

    override fun onTerminate() {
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
