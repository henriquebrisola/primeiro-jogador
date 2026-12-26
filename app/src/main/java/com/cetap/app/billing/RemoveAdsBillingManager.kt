package com.cetap.app.billing

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BillingMessage {
    PURCHASE_SUCCESS,
    PURCHASE_PENDING,
    RESTORE_SUCCESS,
    RESTORE_NOT_FOUND,
    PRODUCT_UNAVAILABLE,
    BILLING_UNAVAILABLE,
    PURCHASE_ERROR
}

data class BillingUiState(
    val adsRemoved: Boolean = false,
    val formattedPrice: String? = null,
    val isLoadingProduct: Boolean = false,
    val isPurchasing: Boolean = false,
    val isRestoring: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val statusMessage: BillingMessage? = null
)

/**
 * Pure resolution result derived from Google Play purchase records for
 * [RemoveAdsBillingManager.REMOVE_ADS_PRODUCT_ID].
 */
data class PurchaseEntitlementResult(
    val isPurchased: Boolean,
    val isPending: Boolean,
    val unacknowledgedTokens: List<String>
)

data class PurchaseSnapshot(
    val productIds: List<String>,
    val isPurchased: Boolean,
    val isPending: Boolean,
    val isAcknowledged: Boolean,
    val purchaseToken: String
)

internal object RemoveAdsEntitlementEvaluator {
    fun evaluate(
        purchases: List<Purchase>,
        productId: String = RemoveAdsBillingManager.REMOVE_ADS_PRODUCT_ID
    ): PurchaseEntitlementResult {
        val snapshots = purchases.map { purchase ->
            PurchaseSnapshot(
                productIds = purchase.productsList.map { it.productId },
                isPurchased = purchase.purchaseState == Purchase.PurchaseState.PURCHASED,
                isPending = purchase.purchaseState == Purchase.PurchaseState.PENDING,
                isAcknowledged = purchase.isAcknowledged,
                purchaseToken = purchase.purchaseToken
            )
        }
        return evaluateSnapshots(snapshots, productId)
    }

    fun evaluateSnapshots(
        snapshots: List<PurchaseSnapshot>,
        productId: String = RemoveAdsBillingManager.REMOVE_ADS_PRODUCT_ID
    ): PurchaseEntitlementResult {
        val matchingPurchases = snapshots.filter { snapshot ->
            productId in snapshot.productIds
        }

        val purchased = matchingPurchases.filter { it.isPurchased }
        val hasPending = matchingPurchases.any { it.isPending }
        val tokensToAcknowledge = purchased
            .filter { !it.isAcknowledged }
            .map { it.purchaseToken }

        return PurchaseEntitlementResult(
            isPurchased = purchased.isNotEmpty(),
            isPending = hasPending && purchased.isEmpty(),
            unacknowledgedTokens = tokensToAcknowledge
        )
    }
}

/**
 * Manages the one-time "Remove Ads" Google Play Billing purchase flow,
 * automatic acknowledgment, purchase restoration, and local entitlement caching.
 */
class RemoveAdsBillingManager(context: Context) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        BillingUiState(
            adsRemoved = prefs.getBoolean(KEY_ADS_REMOVED, false)
        )
    )
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedProductDetails: ProductDetails? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryExistingPurchases(showRestoreFeedback = false)
            return
        }

        _uiState.update { it.copy(isLoadingProduct = true) }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        queryProductDetails()
                        queryExistingPurchases(showRestoreFeedback = false)
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoadingProduct = false,
                                statusMessage = if (
                                    billingResult.responseCode ==
                                    BillingClient.BillingResponseCode.BILLING_UNAVAILABLE
                                ) {
                                    BillingMessage.BILLING_UNAVAILABLE
                                } else {
                                    it.statusMessage
                                }
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    // Auto-reconnection is enabled via enableAutoServiceReconnection().
                }
            }
        )
    }

    fun refreshPurchases() {
        if (billingClient.isReady) {
            queryExistingPurchases(showRestoreFeedback = false)
        }
    }

    fun restorePurchases() {
        _uiState.update { it.copy(isRestoring = true, statusMessage = null) }
        if (!billingClient.isReady) {
            start()
            _uiState.update {
                it.copy(
                    isRestoring = false,
                    statusMessage = BillingMessage.BILLING_UNAVAILABLE
                )
            }
            return
        }
        queryExistingPurchases(showRestoreFeedback = true)
    }

    fun launchPurchaseFlow(activity: Activity) {
        val productDetails = cachedProductDetails
        if (productDetails == null) {
            _uiState.update {
                it.copy(
                    statusMessage = if (billingClient.isReady) {
                        BillingMessage.PRODUCT_UNAVAILABLE
                    } else {
                        BillingMessage.BILLING_UNAVAILABLE
                    }
                )
            }
            if (billingClient.isReady) {
                queryProductDetails()
            } else {
                start()
            }
            return
        }

        val productDetailsParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)

        val offerToken = productDetails.oneTimePurchaseOfferDetailsList
            ?.firstOrNull()
            ?.offerToken
        if (!offerToken.isNullOrEmpty()) {
            productDetailsParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParamsBuilder.build()))
            .build()

        _uiState.update { it.copy(isPurchasing = true, statusMessage = null) }
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.update {
                it.copy(
                    isPurchasing = false,
                    statusMessage = mapErrorToMessage(result.responseCode)
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun destroy() {
        billingClient.endConnection()
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?
    ) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val evaluation = RemoveAdsEntitlementEvaluator.evaluate(purchases.orEmpty())
                acknowledgeAll(evaluation.unacknowledgedTokens)

                when {
                    evaluation.isPurchased -> {
                        setAdsRemoved(true)
                        _uiState.update {
                            it.copy(
                                adsRemoved = true,
                                isPurchasing = false,
                                isPendingPurchase = false,
                                statusMessage = BillingMessage.PURCHASE_SUCCESS
                            )
                        }
                    }

                    evaluation.isPending -> {
                        _uiState.update {
                            it.copy(
                                isPurchasing = false,
                                isPendingPurchase = true,
                                statusMessage = BillingMessage.PURCHASE_PENDING
                            )
                        }
                    }

                    else -> {
                        _uiState.update { it.copy(isPurchasing = false) }
                    }
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _uiState.update { it.copy(isPurchasing = false) }
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _uiState.update { it.copy(isPurchasing = false) }
                queryExistingPurchases(showRestoreFeedback = true)
            }

            else -> {
                _uiState.update {
                    it.copy(
                        isPurchasing = false,
                        statusMessage = mapErrorToMessage(billingResult.responseCode)
                    )
                }
            }
        }
    }

    private fun queryProductDetails() {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(REMOVE_ADS_PRODUCT_ID)
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        _uiState.update { it.copy(isLoadingProduct = true) }
        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = queryProductDetailsResult.productDetailsList.firstOrNull {
                    it.productId == REMOVE_ADS_PRODUCT_ID
                }
                cachedProductDetails = details
                val price = details?.oneTimePurchaseOfferDetailsList
                    ?.firstOrNull()
                    ?.formattedPrice
                    ?: details?.oneTimePurchaseOfferDetails?.formattedPrice

                _uiState.update {
                    it.copy(
                        formattedPrice = price,
                        isLoadingProduct = false
                    )
                }
            } else {
                _uiState.update { it.copy(isLoadingProduct = false) }
            }
        }
    }

    private fun queryExistingPurchases(showRestoreFeedback: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                _uiState.update {
                    it.copy(
                        isRestoring = false,
                        statusMessage = if (showRestoreFeedback) {
                            mapErrorToMessage(billingResult.responseCode)
                        } else {
                            it.statusMessage
                        }
                    )
                }
                return@queryPurchasesAsync
            }

            val evaluation = RemoveAdsEntitlementEvaluator.evaluate(purchases)
            acknowledgeAll(evaluation.unacknowledgedTokens)
            setAdsRemoved(evaluation.isPurchased)

            _uiState.update { current ->
                val message = when {
                    evaluation.isPurchased && showRestoreFeedback -> BillingMessage.RESTORE_SUCCESS
                    evaluation.isPending && showRestoreFeedback -> BillingMessage.PURCHASE_PENDING
                    !evaluation.isPurchased && showRestoreFeedback -> BillingMessage.RESTORE_NOT_FOUND
                    else -> current.statusMessage
                }
                current.copy(
                    adsRemoved = evaluation.isPurchased,
                    isPendingPurchase = evaluation.isPending,
                    isRestoring = false,
                    statusMessage = message
                )
            }
        }
    }

    private fun acknowledgeAll(tokens: List<String>) {
        for (token in tokens) {
            val acknowledgeParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(token)
                .build()
            billingClient.acknowledgePurchase(acknowledgeParams) { _ ->
                // Play Store retries unacknowledged queries on next launch/resume if transient.
            }
        }
    }

    private fun setAdsRemoved(removed: Boolean) {
        prefs.edit { putBoolean(KEY_ADS_REMOVED, removed) }
    }

    private fun mapErrorToMessage(responseCode: Int): BillingMessage {
        return when (responseCode) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED -> {
                BillingMessage.BILLING_UNAVAILABLE
            }

            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> {
                BillingMessage.PRODUCT_UNAVAILABLE
            }

            else -> BillingMessage.PURCHASE_ERROR
        }
    }

    companion object {
        /**
         * Product ID configured in Google Play Console under
         * Monetize -> Products -> One-time products.
         */
        const val REMOVE_ADS_PRODUCT_ID = "remove_ads"

        private const val PREFS_NAME = "cetap_billing_prefs"
        private const val KEY_ADS_REMOVED = "ads_removed"
    }
}
