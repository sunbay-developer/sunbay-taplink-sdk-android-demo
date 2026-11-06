package com.sunmi.tapro.taplink.saf.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sunmi.tapro.taplink.saf.util.RestaurantAmount
import java.math.BigDecimal

/** Custom products are stored in cents, independently of the sample menu. */
internal object RestaurantMenuCatalog {
    private const val MAX_PRICE_CENTS = 99_999_999_999L
    private val gson = Gson()
    private data class StoredItem(
        val id: String?, val name: String?, val priceCents: Long?, val category: String?,
    )

    fun acceptsPrice(price: BigDecimal): Boolean =
        RestaurantAmount.parseUsdToCents(price.toPlainString())?.let { it in 1..MAX_PRICE_CENTS } == true

    fun create(id: String, name: String, price: BigDecimal, category: RestaurantMenuCategory): RestaurantMenuItem? {
        if (!id.startsWith("custom-") || name.isBlank() || !acceptsPrice(price)) return null
        val productCategory = when (category) {
            RestaurantMenuCategory.ALL, RestaurantMenuCategory.FAVORITES -> RestaurantMenuCategory.ENTREES
            else -> category
        }
        return RestaurantMenuItem(id, name.trim(),
            requireNotNull(RestaurantAmount.parseUsdToCents(price.toPlainString())), productCategory, "")
    }

    fun encode(items: List<RestaurantMenuItem>): String = gson.toJson(items
        .filter { it.id.startsWith("custom-") }
        .map { StoredItem(it.id, it.name, it.priceCents, it.category.name) })

    fun decode(json: String?): List<RestaurantMenuItem> = runCatching {
        val stored: List<StoredItem?> = gson.fromJson(json,
            object : TypeToken<List<StoredItem?>>() {}.type) ?: emptyList()
        stored.mapNotNull { item ->
            val id = item?.id ?: return@mapNotNull null
            val name = item.name ?: return@mapNotNull null
            val cents = item.priceCents ?: return@mapNotNull null
            val category = RestaurantMenuCategory.entries.firstOrNull { it.name == item.category }
                ?: return@mapNotNull null
            create(id, name, BigDecimal.valueOf(cents, 2), category)
        }.distinctBy { it.id }
    }.getOrDefault(emptyList())
}
