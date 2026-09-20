package com.sunmi.tapro.taplink.saf

import android.app.Application
import android.util.Log
import com.sunmi.tapro.taplink.saf.di.SafDependencies

/**
 * Application entry point for the standalone SAF demo.
 *
 * Initializes the minimal dependency provider (which in turn initializes the Taplink
 * SDK wrapper). Connection is established interactively from the connection screen.
 */
class SafDemoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            SafDependencies.init(this)
            Log.d(TAG, "SAF demo dependencies initialized")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SAF demo dependencies", e)
        }
    }

    private companion object {
        const val TAG = "SafDemoApp"
    }
}
