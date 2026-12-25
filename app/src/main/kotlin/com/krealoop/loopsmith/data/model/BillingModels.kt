package com.krealoop.loopsmith.data.model

/** One purchasable credit bundle from `/pnclxnvaira`. */
data class CreditPackage(
    val id: Long,
    val credits: Double,
    val discountPercent: Double,
    val originalPrice: Double,
    val price: Double,
) {
    val hasDiscount: Boolean get() = discountPercent > 0.0 && originalPrice > price
    val discountLabel: String get() = "${discountPercent.toInt()}% OFF"
}

/** Payment channel from `/cakwgmzbtvz` (0 = Google Pay, 2 = card checkout). */
data class PaymentChannel(
    val type: Long,
    val name: String,
    val logoUrl: String = "",
    val currency: String = "USD",
) {
    val isGoogle: Boolean get() = name.contains("google", ignoreCase = true)
    val isExternalCheckout: Boolean get() = name.contains("card", ignoreCase = true)
}

/** Result of `/xprubyaxrpa` when a purchase is started. */
data class CreatedOrder(
    val orderNumber: String,
    val amount: Double,
    /** Channel-specific payload: an external checkout URL/JSON, or a Google Play product id. */
    val paymentPayload: String = "",
)

/** Recharge order status from `/xprubyaxrpa` (2 = paid, 3 = cancelled/closed). */
data class RechargeOrderState(
    val status: Long,
    val credits: Double = 0.0,
)

enum class LedgerKind { PURCHASE, BONUS, REFUND, RENDER, USAGE }

/** One row of `/gnvdthpgygd` (fund history) rendered by the ledger page. */
data class LedgerEntry(
    val id: Long,
    val title: String,
    val timestampMillis: Long,
    val delta: Double,
    val unit: String,
    val kind: LedgerKind,
    /** Refund / fund-change record id carried by complaint and push notices; 0 when unknown. */
    val refundId: Long = 0L,
) {
    val isCredit: Boolean get() = delta >= 0
    val badge: String? get() = if (kind == LedgerKind.BONUS) "Welcome" else null
}

enum class LedgerFilter(val label: String) {
    ALL("All History"),
    CREDITS("Credits Added"),
    USAGE("Usage"),
}

/** Sample content used when the billing endpoints are unavailable (for example, before sign-in). */
object BillingFallback {

    val packages: List<CreditPackage> = listOf(
        CreditPackage(id = -1, credits = 21.0, discountPercent = 50.0, originalPrice = 1.00, price = 0.99),
        CreditPackage(id = -2, credits = 50.0, discountPercent = 50.0, originalPrice = 5.00, price = 4.99),
        CreditPackage(id = -3, credits = 95.0, discountPercent = 60.0, originalPrice = 12.00, price = 9.99),
        CreditPackage(id = -4, credits = 220.0, discountPercent = 70.0, originalPrice = 50.00, price = 39.99),
        CreditPackage(id = -5, credits = 520.0, discountPercent = 80.0, originalPrice = 50.00, price = 39.99),
        CreditPackage(id = -6, credits = 1200.0, discountPercent = 80.0, originalPrice = 50.00, price = 39.99),
    )

    val channels: List<PaymentChannel> = listOf(
        PaymentChannel(type = 0, name = "GooglePay"),
        PaymentChannel(type = 2, name = "Card"),
    )

    fun ledger(now: Long = System.currentTimeMillis()): List<LedgerEntry> = listOf(
        LedgerEntry(1, "Purchase", now - 2 * DAY, 500.0, "CREDITS", LedgerKind.PURCHASE),
        LedgerEntry(2, "Sign Up", now - 8 * DAY, 10.0, "CREDITS", LedgerKind.BONUS),
        LedgerEntry(3, "Generation Failed Refund", now - 20 * DAY, 100.0, "REFUND", LedgerKind.REFUND),
        LedgerEntry(4, "Image Generation", now - 21 * DAY, -20.0, "RENDER", LedgerKind.RENDER),
    )

    private const val DAY = 24L * 60L * 60L * 1000L
}
