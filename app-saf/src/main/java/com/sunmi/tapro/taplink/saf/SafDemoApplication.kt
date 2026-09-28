package com.sunmi.tapro.taplink.saf

import android.app.Application
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.service.SafCallback
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.demo.service.SafOperationError
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.util.SafPreferences
import com.sunmi.tapro.taplink.demo.util.TaplinkSdkInitializer
import com.sunmi.tapro.taplink.saf.di.SafDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SafDemoApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        try {
            DependencyProvider.init(this)
            SafDependencies.init(this)
            configureDefaultSafMode()
            TaplinkSdkInitializer.initFromPreferences(this)
            DependencyProvider.safResultCoordinator.start()
            observeConnectionAndEnableSaf()
            DependencyProvider.connectionManager.connect()
            TLog.Log(TAG, "SAF demo initialized and connection started")
        } catch (error: Exception) {
            TLog.LogE(TAG, "Failed to initialize SAF demo", error)
        }
    }

    override fun onTerminate() {
        if (DependencyProvider.isInitialized()) {
            DependencyProvider.safResultCoordinator.close()
            DependencyProvider.connectionManager.disconnect()
        }
        applicationScope.cancel()
        super.onTerminate()
    }

    private fun observeConnectionAndEnableSaf() {
        applicationScope.launch {
            DependencyProvider.connectionManager.connectionState.collect { state ->
                if (state is ConnectionState.Connected) {
                    enableOfflineMode()
                }
            }
        }
    }

    private fun configureDefaultSafMode() {
        val preferences = getSharedPreferences(APP_PREFERENCES, MODE_PRIVATE)
        if (!preferences.getBoolean(KEY_SAF_DEFAULT_INITIALIZED, false)) {
            SafPreferences.setSaleMode(this, SafModeOption.OFFLINE_ONLY)
            preferences.edit()
                .putBoolean(KEY_SAF_DEFAULT_INITIALIZED, true)
                .apply()
        }
    }

    private fun enableOfflineMode() {
        DependencyProvider.paymentService.setOfflineMode(
            enabled = true,
            callback = object : SafCallback<Boolean> {
                override fun onSuccess(result: Boolean) {
                    TLog.Log(TAG, "Terminal SAF offline mode enabled=$result")
                }

                override fun onFailure(error: SafOperationError) {
                    TLog.LogE(
                        TAG,
                        "Failed to enable terminal SAF mode: ${error.code} ${error.message}"
                    )
                }
            },
        )
    }

    private companion object {
        const val TAG = "SafDemoApp"
        const val APP_PREFERENCES = "taplink_saf_app"
        const val KEY_SAF_DEFAULT_INITIALIZED = "saf_default_initialized"
    }
}
