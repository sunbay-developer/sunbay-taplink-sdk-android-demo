package com.sunmi.tapro.taplink.demo.service

import android.content.Context
import com.sunmi.tapro.taplink.sdk.model.common.SurchargeConfig
import java.math.BigDecimal

/**
 * Sale surcharge rate mode (`SurchargeConfig`) shared by every Sale entry point of the demo.
 *
 * - [SurchargeSettings.useHostConfig] = true: Tapro applies the surcharge rate configured on the terminal.
 * - Otherwise [SurchargeSettings.rate] is sent as a percentage (`3.5` = 3.5%).
 *
 * The rate mode is mutually exclusive with `amount.surchargeAmount`; the SDK rejects a Sale carrying both.
 */
object LocalSurchargePreferences {
    private const val PREFS_NAME = "local_sale_surcharge"
    private const val KEY_ENABLED = "surcharge_rate_enabled"
    private const val KEY_USE_HOST_CONFIG = "surcharge_use_host_config"
    private const val KEY_RATE = "surcharge_rate"
    private const val KEY_POS_CONFIRMATION = "surcharge_pos_confirmation"

    data class SurchargeSettings(
        val enabled: Boolean = false,
        val useHostConfig: Boolean = false,
        val rate: String = "",
        /** Answer the Debit surcharge removal prompt on this POS as well as on the terminal. */
        val posConfirmation: Boolean = false,
    ) {
        /** Rate as entered, or null when it is not a positive decimal. */
        val parsedRate: BigDecimal? get() = rate.trim().toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

        /** Whether a request can be built from these settings. */
        val isValid: Boolean get() = !enabled || useHostConfig || parsedRate != null

        /**
         * SDK configuration for a Sale, or null when rate mode is off.
         * @throws IllegalArgumentException when a custom rate is missing or not positive
         */
        fun toSdkConfig(): SurchargeConfig? {
            if (!enabled) return null
            if (useHostConfig) return SurchargeConfig(useHostConfig = true)
            val value = requireNotNull(parsedRate) { "Surcharge rate must be a positive percentage" }
            return SurchargeConfig(useHostConfig = false, surchargeRate = value)
        }
    }

    fun get(context: Context): SurchargeSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SurchargeSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            useHostConfig = prefs.getBoolean(KEY_USE_HOST_CONFIG, false),
            rate = prefs.getString(KEY_RATE, "").orEmpty(),
            posConfirmation = prefs.getBoolean(KEY_POS_CONFIRMATION, false),
        )
    }

    fun save(context: Context, settings: SurchargeSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putBoolean(KEY_USE_HOST_CONFIG, settings.useHostConfig)
            .putString(KEY_RATE, settings.rate)
            .putBoolean(KEY_POS_CONFIRMATION, settings.posConfirmation)
            .apply()
    }
}
