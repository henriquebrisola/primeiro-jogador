package com.cetap.app.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoveAdsEntitlementEvaluatorTest {

    @Test
    fun emptyPurchasesMeansAdsAreNotRemoved() {
        val result = RemoveAdsEntitlementEvaluator.evaluateSnapshots(emptyList())

        assertFalse(result.isPurchased)
        assertFalse(result.isPending)
        assertTrue(result.unacknowledgedTokens.isEmpty())
    }

    @Test
    fun purchasedUnacknowledgedRemoveAdsGrantsEntitlementAndQueuesAcknowledgment() {
        val result = RemoveAdsEntitlementEvaluator.evaluateSnapshots(
            listOf(
                PurchaseSnapshot(
                    productIds = listOf(RemoveAdsBillingManager.REMOVE_ADS_PRODUCT_ID),
                    isPurchased = true,
                    isPending = false,
                    isAcknowledged = false,
                    purchaseToken = "token-123"
                )
            )
        )

        assertTrue(result.isPurchased)
        assertFalse(result.isPending)
        assertEquals(listOf("token-123"), result.unacknowledgedTokens)
    }

    @Test
    fun purchasedAlreadyAcknowledgedRemoveAdsDoesNotReAcknowledge() {
        val result = RemoveAdsEntitlementEvaluator.evaluateSnapshots(
            listOf(
                PurchaseSnapshot(
                    productIds = listOf(RemoveAdsBillingManager.REMOVE_ADS_PRODUCT_ID),
                    isPurchased = true,
                    isPending = false,
                    isAcknowledged = true,
                    purchaseToken = "token-ack"
                )
            )
        )

        assertTrue(result.isPurchased)
        assertFalse(result.isPending)
        assertTrue(result.unacknowledgedTokens.isEmpty())
    }

    @Test
    fun pendingPurchaseDoesNotGrantEntitlementYet() {
        val result = RemoveAdsEntitlementEvaluator.evaluateSnapshots(
            listOf(
                PurchaseSnapshot(
                    productIds = listOf(RemoveAdsBillingManager.REMOVE_ADS_PRODUCT_ID),
                    isPurchased = false,
                    isPending = true,
                    isAcknowledged = false,
                    purchaseToken = "token-pending"
                )
            )
        )

        assertFalse(result.isPurchased)
        assertTrue(result.isPending)
        assertTrue(result.unacknowledgedTokens.isEmpty())
    }

    @Test
    fun unrelatedProductDoesNotRemoveAds() {
        val result = RemoveAdsEntitlementEvaluator.evaluateSnapshots(
            listOf(
                PurchaseSnapshot(
                    productIds = listOf("other_product"),
                    isPurchased = true,
                    isPending = false,
                    isAcknowledged = false,
                    purchaseToken = "token-other"
                )
            )
        )

        assertFalse(result.isPurchased)
        assertFalse(result.isPending)
        assertTrue(result.unacknowledgedTokens.isEmpty())
    }
}
