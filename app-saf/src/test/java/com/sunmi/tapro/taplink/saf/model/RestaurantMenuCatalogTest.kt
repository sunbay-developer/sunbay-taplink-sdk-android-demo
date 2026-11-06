package com.sunmi.tapro.taplink.saf.model

import com.sunmi.tapro.taplink.saf.ui.screens.checkout.RestaurantCheckoutState
import com.sunmi.tapro.taplink.saf.ui.screens.checkout.defaultRestaurantMenu
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class RestaurantMenuCatalogTest {
    @Test fun customProductUsesExactCentsAndSelectedCategory() {
        val item = requireNotNull(RestaurantMenuCatalog.create("custom-one", "  Iced coffee  ", BigDecimal("3.25"), RestaurantMenuCategory.DRINKS))
        assertEquals("Iced coffee", item.name)
        assertEquals(325L, item.priceCents)
        assertEquals(RestaurantMenuCategory.DRINKS, item.category)
        val state = RestaurantCheckoutState(menuItems = defaultRestaurantMenu + item,
            quantities = mapOf("custom-one" to 3), selectedCategory = RestaurantMenuCategory.DRINKS)
        assertEquals(975L, state.subtotalCents)
        assertTrue(item in state.visibleMenuItems)
    }

    @Test fun invalidNameOrPriceNeverCreatesAProduct() {
        for (price in listOf("0", "-1", "1.001", "1000000000.00", "99999999999999999999")) {
            assertNull(RestaurantMenuCatalog.create("custom-one", "Coffee", BigDecimal(price), RestaurantMenuCategory.DRINKS))
        }
        assertNull(RestaurantMenuCatalog.create("custom-one", "  ", BigDecimal("1"), RestaurantMenuCategory.DRINKS))
        assertNull(RestaurantMenuCatalog.create("burger", "Coffee", BigDecimal("1"), RestaurantMenuCategory.DRINKS))
    }

    @Test fun aggregateCategoryCreatesAVisibleEntree() {
        for (category in listOf(RestaurantMenuCategory.ALL, RestaurantMenuCategory.FAVORITES)) {
            assertEquals(RestaurantMenuCategory.ENTREES,
                RestaurantMenuCatalog.create("custom-one", "Soup", BigDecimal("5.00"), category)?.category)
        }
    }

    @Test fun savedCatalogRoundTripRestoresOnlyCustomProducts() {
        val item = requireNotNull(RestaurantMenuCatalog.create("custom-one", "Soup", BigDecimal("5.00"), RestaurantMenuCategory.SIDES))
        val restored = RestaurantMenuCatalog.decode(RestaurantMenuCatalog.encode(defaultRestaurantMenu + item))
        assertEquals(listOf(item), restored)
    }

    @Test fun damagedOrMissingStorageFallsBackToSampleCatalog() {
        assertTrue(RestaurantMenuCatalog.decode(null).isEmpty())
        assertTrue(RestaurantMenuCatalog.decode("not json").isEmpty())
        assertTrue(RestaurantMenuCatalog.decode("[null,{}, {\"id\":\"burger\",\"name\":\"Bad\",\"priceCents\":100,\"category\":\"SIDES\"}]").isEmpty())
    }
}
