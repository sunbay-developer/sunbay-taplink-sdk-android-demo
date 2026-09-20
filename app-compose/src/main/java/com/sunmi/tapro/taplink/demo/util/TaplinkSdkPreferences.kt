package com.sunmi.tapro.taplink.demo.util

import android.content.Context
import androidx.core.content.edit

/**
 * Persisted Taplink SDK credentials/config.
 *
 * Stored in SharedPreferences so it survives app restarts.
 */
object TaplinkSdkPreferences {
    private const val PREFS_NAME = "taplink_sdk"

    private const val KEY_APP_ID = "app_id"
    private const val KEY_MERCHANT_ID = "merchant_id"
    private const val KEY_SECRET_KEY = "secret_key"
    private const val KEY_TIMEOUT = "timeout"

    /** Default request/callback timeout in seconds, aligned with TaplinkConfig default. */
    const val DEFAULT_TIMEOUT_SECONDS = 180

    data class SdkConfig(
        val appId: String,
        val merchantId: String,
        val secretKey: String,
        val timeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getConfig(context: Context, defaultConfig: SdkConfig): SdkConfig {
        val p = prefs(context)

        val appId =
            if (p.contains(KEY_APP_ID)) p.getString(KEY_APP_ID, "") ?: "" else defaultConfig.appId
        val merchantId =
            if (p.contains(KEY_MERCHANT_ID)) p.getString(KEY_MERCHANT_ID, "") ?: "" else defaultConfig.merchantId
        val secretKey =
            if (p.contains(KEY_SECRET_KEY)) p.getString(KEY_SECRET_KEY, "") ?: "" else defaultConfig.secretKey
        val timeoutSeconds =
            if (p.contains(KEY_TIMEOUT)) p.getInt(KEY_TIMEOUT, defaultConfig.timeoutSeconds) else defaultConfig.timeoutSeconds

        return SdkConfig(
            appId = appId,
            merchantId = merchantId,
            secretKey = secretKey,
            timeoutSeconds = timeoutSeconds
        )
    }

    fun saveConfig(context: Context, config: SdkConfig) {
        prefs(context).edit {
            putString(KEY_APP_ID, config.appId)
            putString(KEY_MERCHANT_ID, config.merchantId)
            putString(KEY_SECRET_KEY, config.secretKey)
            putInt(KEY_TIMEOUT, config.timeoutSeconds)
        }
    }
}

