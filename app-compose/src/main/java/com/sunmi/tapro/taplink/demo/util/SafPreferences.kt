package com.sunmi.tapro.taplink.demo.util

import android.content.Context
import androidx.core.content.edit
import com.sunmi.tapro.taplink.demo.service.SafModeOption

object SafPreferences {
    private const val PREFS_NAME = "saf_preferences"
    private const val KEY_SALE_MODE = "sale_mode"

    fun getSaleMode(context: Context): SafModeOption {
        val storedValue = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SALE_MODE, null)
        return storedValue
            ?.let { value -> SafModeOption.entries.firstOrNull { it.name == value } }
            ?: SafModeOption.DEFAULT
    }

    fun setSaleMode(context: Context, mode: SafModeOption) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_SALE_MODE, mode.name)
        }
    }
}
