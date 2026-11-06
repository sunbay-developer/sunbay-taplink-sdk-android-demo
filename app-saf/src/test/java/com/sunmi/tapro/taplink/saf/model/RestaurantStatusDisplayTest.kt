package com.sunmi.tapro.taplink.saf.model

import com.google.gson.Gson
import com.sunmi.tapro.taplink.demo.service.PaymentResult
import com.sunmi.tapro.taplink.demo.service.SafStatusOption
import com.sunmi.tapro.taplink.demo.service.SafUploadSummary
import com.sunmi.tapro.taplink.saf.ui.screens.detail.SafTransactionDetailState
import com.sunmi.tapro.taplink.saf.ui.screens.detail.displayPaymentResult
import com.sunmi.tapro.taplink.saf.ui.screens.detail.isApprovedTransaction
import com.sunmi.tapro.taplink.saf.ui.screens.detail.isPendingSaf
import com.sunmi.tapro.taplink.saf.ui.screens.detail.originalPaymentMetadata
import com.sunmi.tapro.taplink.saf.ui.screens.detail.statusDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestaurantStatusDisplayTest {
    private val pending = SafUploadSummary("original", SafStatusOption.APPROVED)

    @Test fun finalSuccessChangesListAndDetailToOnlineApprovalWithoutAnActiveSafBadge() {
        val localOrder = mergeRestaurantSafResult(null, pending)
        val final = pending.copy(transactionStatus = "SUCCESS", transactionResultCode = "00")
        val approved = mergeRestaurantSafResult(localOrder, final)
        val list = restaurantStatusDisplay(approved.status, approved.safStatus)
        val detail = SafTransactionDetailState(transaction = final, restaurantOrder = localOrder)

        assertEquals("Approved online", list.title)
        assertEquals(list, detail.statusDisplay)
        assertNull(list.safBadge)
        assertNull(list.guidance)
        assertFalse(detail.isPendingSaf)
        assertTrue(detail.isApprovedTransaction)
        assertEquals(SafStatusOption.APPROVED, approved.safStatus)
        assertEquals("SUCCESS", final.transactionStatus)
    }

    @Test fun finalDeclineHidesTheLocalSafBadgeAndKeepsTheReturnedFailure() {
        val final = pending.copy(transactionStatus = "FAILED", transactionResultCode = "D01")
        val order = mergeRestaurantSafResult(mergeRestaurantSafResult(null, pending), final)
        val detail = SafTransactionDetailState(transaction = final, restaurantOrder = order)
        assertEquals("Declined", detail.statusDisplay.title)
        assertNull(detail.statusDisplay.safBadge)
        assertFalse(detail.isPendingSaf)
        assertFalse(detail.isApprovedTransaction)
        assertEquals("D01", order.resultCode)
    }

    @Test fun stalePendingSnapshotCannotRestoreUploadActionAfterConfirmedApprovalOrRestart() {
        val final = pending.copy(transactionStatus = "SUCCESS")
        val approved = mergeRestaurantSafResult(mergeRestaurantSafResult(null, pending), final)
        val merged = mergeRestaurantSafResult(approved, pending)
        val restored = Gson().fromJson(Gson().toJson(merged), RestaurantOrderRecord::class.java)
        val detail = SafTransactionDetailState(transaction = pending, restaurantOrder = restored)
        assertEquals("Approved online", detail.statusDisplay.title)
        assertNull(detail.statusDisplay.safBadge)
        assertFalse(detail.isPendingSaf)
        assertTrue(detail.isApprovedTransaction)
    }

    @Test fun finalSnapshotSupersedesEarlierQueryStatusAmountsAndReferences() {
        val earlier = Gson().fromJson(
            """{"code":"100","message":"Locally accepted","transactionRequestId":"original",
                "safStatus":"APPROVED","transactionStatus":"PROCESSING"}""",
            PaymentResult::class.java,
        )
        val state = SafTransactionDetailState(
            transaction = pending,
            latestPaymentResult = earlier,
        )
        assertEquals(earlier, state.displayPaymentResult)
        val final = state.copy(transaction = pending.copy(transactionStatus = "SUCCESS", transactionId = "online-id"))
        assertNull(final.displayPaymentResult)
        assertEquals("Approved online", final.statusDisplay.title)
        assertEquals("online-id", final.transaction?.transactionId)
    }

    @Test fun localAcceptanceAndLocalVoidRetainTheirActualSafBadges() {
        val local = SafTransactionDetailState(transaction = pending)
        assertEquals(RestaurantPaymentStatus.LOCALLY_ACCEPTED, local.statusDisplay.status)
        assertEquals(SafStatusOption.APPROVED, local.statusDisplay.safBadge)
        assertTrue(local.isPendingSaf)
        assertFalse(local.isApprovedTransaction)

        val voided = local.copy(transaction = pending.copy(safStatus = SafStatusOption.VOIDED))
        assertEquals("Voided", voided.statusDisplay.title)
        assertEquals(SafStatusOption.VOIDED, voided.statusDisplay.safBadge)
        assertFalse(voided.isPendingSaf)
        assertFalse(voided.isApprovedTransaction)
    }

    @Test fun confirmedLocalAcceptanceRestoresActionsAfterAnUnknownOriginalCallback() {
        listOf(RestaurantPaymentStatus.NEEDS_REVIEW, RestaurantPaymentStatus.PROCESSING).forEach { oldStatus ->
            val order = mergeRestaurantSafResult(null, pending).copy(status = oldStatus)
            val detail = SafTransactionDetailState(transaction = pending, restaurantOrder = order)
            assertEquals(RestaurantPaymentStatus.LOCALLY_ACCEPTED, detail.statusDisplay.status)
            assertEquals(SafStatusOption.APPROVED, detail.statusDisplay.safBadge)
            assertTrue(detail.isPendingSaf)
            assertFalse(detail.isApprovedTransaction)
        }
    }

    @Test fun finalQueryPreservesOriginalCardMetadataWithoutReplacingFinalSummaryFields() {
        val query = Gson().fromJson(
            """{"code":"100","message":"Success","transactionRequestId":"original",
                "transactionType":"SALE","transactionStatus":"SUCCESS",
                "cardInfo":{"cardNetworkType":"CREDIT","entryMode":"CHIP"}}""",
            PaymentResult::class.java,
        )
        val state = SafTransactionDetailState(
            transaction = pending.copy(transactionStatus = "SUCCESS"),
            latestPaymentResult = query,
        )
        assertNull(state.displayPaymentResult)
        assertEquals("SALE", state.originalPaymentMetadata?.transactionType)
        assertEquals("CREDIT", state.originalPaymentMetadata?.cardInfo?.cardNetworkType)
        assertEquals("CHIP", state.originalPaymentMetadata?.cardInfo?.entryMode)
        assertNull(state.copy(latestPaymentResult = query.copy(transactionRequestId = "refund"))
            .originalPaymentMetadata)
    }

    @Test fun onlineVoidDoesNotRestoreTheOldLocalApprovalBadge() {
        val display = restaurantStatusDisplay(
            RestaurantPaymentStatus.VOIDED, SafStatusOption.APPROVED, "SUCCESS",
        )
        assertEquals("Voided", display.title)
        assertNull(display.safBadge)
    }

    @Test fun processingHistorySupersedesLocalAcceptanceAndDisablesLocalActions() {
        val localOrder = mergeRestaurantSafResult(null, pending)
        val processing = pending.copy(transactionStatus = "PROCESSING")
        val order = mergeRestaurantSafResult(localOrder, processing)
        val detail = SafTransactionDetailState(transaction = processing, restaurantOrder = localOrder)
        assertEquals(RestaurantPaymentStatus.PROCESSING, order.status)
        assertEquals(RestaurantPaymentStatus.PROCESSING, detail.statusDisplay.status)
        assertNull(detail.statusDisplay.safBadge)
        assertFalse(detail.isPendingSaf)
        assertFalse(detail.isApprovedTransaction)
    }
}
