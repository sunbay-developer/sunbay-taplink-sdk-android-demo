package com.sunmi.tapro.taplink.demo.service

import android.content.Context

/** The Sale adjustment switch is independent of tip collection and Cloud configuration. */
object LocalSaleTipPreferences {
    private const val PREFS_NAME = "local_sale_tip"
    private const val KEY_ALLOW_ADJUSTMENT = "allow_tip_adjustment"

    fun isAdjustmentAllowed(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ALLOW_ADJUSTMENT, false)

    fun setAdjustmentAllowed(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ALLOW_ADJUSTMENT, enabled).apply()
    }
}
