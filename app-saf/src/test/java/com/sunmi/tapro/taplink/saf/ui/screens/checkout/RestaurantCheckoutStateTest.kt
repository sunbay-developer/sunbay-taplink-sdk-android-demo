package com.sunmi.tapro.taplink.saf.ui.screens.checkout

import com.sunmi.tapro.taplink.saf.model.RestaurantMenuCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestaurantCheckoutStateTest {

    @Test
    fun visibleMenuItems_filterByCategoryAndSearch() {
        val sides = RestaurantCheckoutState(
            selectedCategory = RestaurantMenuCategory.SIDES,
        ).visibleMenuItems
        assertEquals(setOf("salad", "fries"), sides.map { it.id }.toSet())

        val search = RestaurantCheckoutState(searchQuery = "salmon").visibleMenuItems
        assertEquals(listOf("salmon"), search.map { it.id })
    }

    @Test
    fun subtotalExcludesRemovedCartItems() {
        val state = RestaurantCheckoutState(
            quantities = mapOf("burger" to 2, "tea" to 1),
        )
        assertEquals(3_385L, state.subtotalCents)

        val afterDelete = state.copy(quantities = state.quantities - "burger")
        assertEquals(395L, afterDelete.subtotalCents)
        assertTrue("burger" !in afterDelete.quantities)
    }
}
