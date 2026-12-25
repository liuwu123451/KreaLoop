package com.krealoop.loopsmith.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.ProductDetailsResponseListener
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.google.gson.JsonElement
import com.google.gson.JsonParser

/**
 * Google Play one-time product purchases, mirroring the reference app's billing manager:
 * query product, launch the Play sheet, deliver purchases, consume/acknowledge and recover
 * unconsumed purchases after a process death.
 */
class GooglePlayBillingManager(
    context: Context,
    private val onPurchase: (Purchase) -> Unit,
    private val onMessage: (String) -> Unit,
    private val onPending: (Purchase) -> Unit = {},
    private val onPaymentFailed: (String, String) -> Unit = { _, _ -> },
) : PurchasesUpdatedListener {

    private fun fail(type: String, message: String, detail: String? = null) {
        val extra = detail?.trim().orEmpty()
        val tracked = if (
            extra.isBlank() ||
            extra.equals(message, ignoreCase = true) ||
            message.contains(extra)
        ) {
            message
        } else {
            "$message: $extra"
        }
        onPaymentFailed(type, tracked)
        onMessage(message)
    }

    /** Reason from the last [launch] that returned false before contacting Google Play. */
    private var rejectedProductReason: String? = null

    /** Billing setup failure for the in-flight connection, read only when reporting `pf`. */
    private var setupFailureDetail: String? = null

    fun consumeRejectedProductReason(): String? =
        rejectedProductReason.also { rejectedProductReason = null }

    private fun billingDetail(result: BillingResult): String {
        val debug = result.debugMessage.trim()
        return if (debug.isBlank()) {
            "response ${result.responseCode}"
        } else {
            "$debug (response ${result.responseCode})"
        }
    }

    private val billingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
        )
        .enableAutoServiceReconnection()
        .build()

    fun launch(activity: Activity, channelData: String, orderId: String = ""): Boolean {
        rejectedProductReason = null
        if (channelData.length > MAX_PAYLOAD_CHARS) {
            fail("f4", "This Google Play product configuration is invalid.")
            return false
        }
        val product = PlayProduct.from(channelData)
        if (product == null) {
            rejectedProductReason = PlayProduct.rejection(channelData)
            return false
        }
        ensureConnected(
            onReady = { queryAndLaunch(product, activity, orderId) },
            onFailed = {
                fail(
                    "f2",
                    "Google Play is unavailable. Please try again.",
                    setupFailureDetail,
                )
            },
        )
        return true
    }

    private fun queryAndLaunch(product: PlayProduct, activity: Activity, orderId: String) {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(product.id)
                        .setProductType(product.type)
                        .build(),
                ),
            )
            .build()
        val query = runCatching {
            billingClient.queryProductDetailsAsync(
                params,
                ProductDetailsResponseListener { result, response ->
                    val details = response.productDetailsList.firstOrNull()
                    if (result.responseCode != BillingClient.BillingResponseCode.OK ||
                        details == null
                    ) {
                        fail(
                            "f1",
                            "This Google Play product is unavailable.",
                            billingDetail(result),
                        )
                        return@ProductDetailsResponseListener
                    }
                    val offerToken = (product.offerToken ?: details.defaultOfferToken(product.type))
                        ?.takeIf { it.length <= MAX_OFFER_TOKEN_CHARS }
                    if (product.type == BillingClient.ProductType.SUBS &&
                        offerToken.isNullOrBlank()
                    ) {
                        fail("f1", "No eligible Google Play offer is available.")
                        return@ProductDetailsResponseListener
                    }
                    val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                    // One-time products do not require an offer token. Avoid forwarding an
                    // oversized server-provided token into the Play Store process.
                    if (product.type == BillingClient.ProductType.SUBS) {
                        productParams.setOfferToken(offerToken.orEmpty())
                    }
                    val flowBuilder = BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(listOf(productParams.build()))
                    orderId.trim().take(64).takeIf { it.isNotBlank() }?.let {
                        flowBuilder.setObfuscatedAccountId(it)
                    }
                    val launchAttempt = runCatching {
                        billingClient.launchBillingFlow(activity, flowBuilder.build())
                    }
                    val launchResult = launchAttempt.getOrNull()
                    if (launchResult == null) {
                        fail(
                            "f3",
                            "Google Play could not start the purchase. Please try again.",
                            launchAttempt.exceptionOrNull()?.message,
                        )
                        return@ProductDetailsResponseListener
                    }
                    if (launchResult.responseCode ==
                        BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED
                    ) {
                        deliverOwnedPurchase(product.id)
                    } else if (
                        launchResult.responseCode != BillingClient.BillingResponseCode.OK &&
                        launchResult.responseCode != BillingClient.BillingResponseCode.USER_CANCELED
                    ) {
                        fail(
                            "f3",
                            "Google Play could not start the purchase. Please try again.",
                            billingDetail(launchResult),
                        )
                    }
                },
            )
        }
        if (query.isFailure) {
            fail(
                "f3",
                "Google Play could not start the purchase. Please try again.",
                query.exceptionOrNull()?.message,
            )
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            // A recognised result can also carry a delayed payment: Play reports OK with a pending
            // purchase, so forward it instead of silently dropping it.
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) return
                purchases.forEach(::handlePurchase)
            }

            BillingClient.BillingResponseCode.USER_CANCELED ->
                onPaymentFailed("c", "cancelled")
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                val owned = purchases.orEmpty().filter {
                    it.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                val pending = purchases.orEmpty().filter {
                    it.purchaseState == Purchase.PurchaseState.PENDING
                }
                when {
                    owned.isNotEmpty() -> owned.forEach(::handlePurchase)
                    // The product is already owned by a delayed payment that has not cleared yet.
                    pending.isNotEmpty() -> pending.forEach(::handlePurchase)
                    else -> fail("f", "This item is already owned. Please try again in a moment.")
                }
            }

            else -> fail(
                "f3",
                result.debugMessage.ifBlank { "Google Play purchase failed. Please try again." },
            )
        }
    }

    /** Paid and delayed one-time purchases currently owned, so a restart can still report them. */
    fun queryPendingPurchases(onResult: (List<Purchase>) -> Unit) {
        queryAllPurchases(
            onResult = { purchases ->
                onResult(purchases.filter { it.purchaseState == Purchase.PurchaseState.PENDING })
            },
            onFailed = { onResult(emptyList()) },
        )
    }

    private fun deliverOwnedPurchase(productId: String) {
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ) { result, response ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync
            response.filter { purchase ->
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                    purchase.products.any { it.equals(productId, ignoreCase = true) }
            }.forEach(::handlePurchase)
        }
    }

    /** Returns paid and pending one-time purchases; pending ones are re-queried until settled. */
    fun queryAllPurchases(
        onResult: (List<Purchase>) -> Unit,
        onFailed: () -> Unit = {},
    ) {
        ensureConnected(
            onReady = {
                billingClient.queryPurchasesAsync(
                    QueryPurchasesParams.newBuilder()
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ) { result, response ->
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        onResult(response)
                    } else {
                        onFailed()
                    }
                }
            },
            onFailed = onFailed,
        )
    }

    /** Restores purchases that were paid but never delivered (app killed mid-flow). */
    fun findUnconsumedPurchases(onResult: (List<Purchase>) -> Unit) {
        ensureConnected(
            onReady = {
                billingClient.queryPurchasesAsync(
                    QueryPurchasesParams.newBuilder()
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ) { result, response ->
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        onResult(response.filter {
                            it.purchaseState == Purchase.PurchaseState.PURCHASED
                        })
                    } else {
                        onResult(emptyList())
                    }
                }
            },
            onFailed = { onResult(emptyList()) },
        )
    }

    private fun handlePurchase(purchase: Purchase) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> onPurchase(purchase)
            Purchase.PurchaseState.PENDING -> onPending(purchase)
        }
    }

    fun finalizePurchase(
        purchase: Purchase,
        consumable: Boolean = true,
        onComplete: () -> Unit = {},
    ) {
        if (consumable) {
            billingClient.consumeAsync(
                ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
            ) { _, _ -> onComplete() }
        } else if (!purchase.isAcknowledged) {
            billingClient.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build(),
            ) { onComplete() }
        } else {
            onComplete()
        }
    }

    private var connectionInFlight = false
    private val pendingReady = mutableListOf<() -> Unit>()
    private val pendingFailed = mutableListOf<(() -> Unit)?>()

    private fun ensureConnected(onReady: () -> Unit, onFailed: (() -> Unit)? = null) {
        if (billingClient.isReady) {
            onReady()
            return
        }
        synchronized(pendingReady) {
            pendingReady += onReady
            pendingFailed += onFailed
            if (connectionInFlight) return
            connectionInFlight = true
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                val ready: List<() -> Unit>
                val failed: List<(() -> Unit)?>
                synchronized(pendingReady) {
                    connectionInFlight = false
                    ready = pendingReady.toList()
                    failed = pendingFailed.toList()
                    pendingReady.clear()
                    pendingFailed.clear()
                }
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    setupFailureDetail = null
                    ready.forEach { it() }
                } else {
                    setupFailureDetail = billingDetail(result)
                    failed.forEach { it?.invoke() }
                }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    fun close() = billingClient.endConnection()

    private companion object {
        const val MAX_PAYLOAD_CHARS = 32_768
        const val MAX_PRODUCT_ID_CHARS = 200
        const val MAX_OFFER_TOKEN_CHARS = 4_096
    }

    private data class PlayProduct(
        val id: String,
        val type: String,
        val offerToken: String?,
    ) {
        companion object {
            private fun validProductId(id: String): Boolean {
                return id.length in 1..MAX_PRODUCT_ID_CHARS &&
                    !id.contains("://") &&
                    id.none { it.isWhitespace() }
            }

            /** Why [from] would return null. Used only as the `pf` message. */
            fun rejection(channelData: String): String {
                val trimmed = channelData.trim()
                if (trimmed.isBlank()) return "Product payload is empty."
                if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                    return "Product id is invalid."
                }
                val root = runCatching { JsonParser.parseString(trimmed) }.getOrNull()
                    ?: return "Product payload is not valid JSON."
                if (root.isJsonPrimitive && root.asJsonPrimitive.isString) {
                    return "Product id is invalid."
                }
                if (root.findString("productId", "product_id", "sku") == null) {
                    return "Product payload has no product id."
                }
                return "Product id is invalid."
            }

            fun from(channelData: String): PlayProduct? {
                val trimmed = channelData.trim()
                if (trimmed.isBlank()) return null
                if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                    val id = trimmed.removeSurrounding("\"").trim()
                    if (!validProductId(id)) return null
                    return PlayProduct(id, BillingClient.ProductType.INAPP, null)
                }
                val root = runCatching { JsonParser.parseString(trimmed) }.getOrNull() ?: return null
                if (root.isJsonPrimitive && root.asJsonPrimitive.isString) {
                    val id = root.asString.trim()
                    if (!validProductId(id)) return null
                    return PlayProduct(id, BillingClient.ProductType.INAPP, null)
                }
                val id = root.findString("productId", "product_id", "sku") ?: return null
                if (!validProductId(id)) return null
                val rawType = root.findString("productType", "product_type", "type").orEmpty()
                val type = if (rawType.equals("subs", true) || rawType.equals("subscription", true)) {
                    BillingClient.ProductType.SUBS
                } else {
                    BillingClient.ProductType.INAPP
                }
                val offerToken = root.findString("offerToken", "offer_token")
                    ?.takeIf { it.length <= MAX_OFFER_TOKEN_CHARS }
                return PlayProduct(id, type, offerToken)
            }
        }
    }
}

private fun JsonElement.findString(vararg names: String): String? = when {
    isJsonObject -> {
        names.firstNotNullOfOrNull { name ->
            asJsonObject.get(name)
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.takeIf(String::isNotBlank)
        } ?: asJsonObject.entrySet().firstNotNullOfOrNull { (_, value) ->
            value.findString(*names)
        }
    }

    isJsonArray -> asJsonArray.firstNotNullOfOrNull { it.findString(*names) }
    else -> null
}

private fun ProductDetails.defaultOfferToken(productType: String): String? = when (productType) {
    BillingClient.ProductType.SUBS -> subscriptionOfferDetails?.firstOrNull()?.offerToken
    else -> oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        ?: oneTimePurchaseOfferDetails?.offerToken
}
