package com.sunmi.tapro.taplink.saf.repository

import android.content.Context
import androidx.core.content.edit
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCatalog
import com.sunmi.tapro.taplink.saf.model.RestaurantMenuItem

internal class RestaurantMenuPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("restaurant_menu", Context.MODE_PRIVATE)

    fun load(): List<RestaurantMenuItem> = RestaurantMenuCatalog.decode(preferences.getString("custom_items", null))

    fun save(items: List<RestaurantMenuItem>) {
        preferences.edit { putString("custom_items", RestaurantMenuCatalog.encode(items)) }
    }
}
