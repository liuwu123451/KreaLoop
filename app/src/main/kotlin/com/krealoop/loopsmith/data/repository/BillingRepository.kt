package com.krealoop.loopsmith.data.repository

import com.google.gson.JsonObject
import com.krealoop.loopsmith.data.model.CreatedOrder
import com.krealoop.loopsmith.data.model.CreditPackage
import com.krealoop.loopsmith.data.model.LedgerEntry
import com.krealoop.loopsmith.data.model.LedgerKind
import com.krealoop.loopsmith.data.model.PaymentChannel
import com.krealoop.loopsmith.data.model.RechargeOrderState
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.model.GetRechargeAmountConfigRequest
import com.krealoop.loopsmith.data.network.model.InitPaymentOrderRequest
import com.krealoop.loopsmith.data.network.model.QueryFundHistoryRequest
import com.krealoop.loopsmith.data.network.model.QueryRechargeOrderStatusRequest
import com.krealoop.loopsmith.data.network.model.VerifyRechargeOrderRequest
import com.krealoop.loopsmith.data.network.requireOk

/**
 * Credits: recharge packages, payment channels, purchase orders and the fund-history ledger.
 *
 * All endpoints are wrapped in [ApiResult]; the UI falls back to sample content when a call fails
 * (for example `/gnvdthpgygd` needs a signed-in session).
 */
class BillingRepository(
    private val api: ApiService,
) {

    suspend fun loadPackages(
        paymentType: Long,
        notifyNetworkError: Boolean = true,
    ): ApiResult<List<CreditPackage>> = apiCall(notifyNetworkError = notifyNetworkError) {
        val response = api.getRechargeAmountConfig(
            GetRechargeAmountConfigRequest(efbruypxxrm = paymentType),
        ).requireOk()
        val packages = response.tnvykmtxwho?.wkdcbqznldr.orEmpty()
            .filterNotNull()
            .filter { it.goxeztacaxn > 0 && it.giiikyabqgb > 0 }
            .map {
                CreditPackage(
                    id = it.goxeztacaxn,
                    credits = it.giiikyabqgb,
                    discountPercent = it.trvuskmhsln,
                    originalPrice = it.guvyldmnsku,
                    price = it.udnkgointok,
                )
            }
        packages
    }

    suspend fun loadChannels(
        notifyNetworkError: Boolean = true,
    ): ApiResult<List<PaymentChannel>> = apiCall(notifyNetworkError = notifyNetworkError) {
        val response = api.getPaymentChannels(EmptyBody()).requireOk()
        val channels = response.tnvykmtxwho.orEmpty()
            .filterNotNull()
            .map {
                PaymentChannel(
                    type = it.oddnjnozhpp,
                    name = it.hzqdyvtncfp.ifBlank { "Payment" },
                    logoUrl = it.hxzlutjrxyq,
                    currency = it.lodkfaoqhai.ifBlank { "USD" },
                )
            }
        channels
    }

    suspend fun loadHistory(page: Int = 1, size: Int = 20): ApiResult<List<LedgerEntry>> =
        loadHistoryInternal(page, size, notifyNetworkError = true)

    /**
     * Pages fetched while a notice is still looking for its record. A failed background page must not
     * interrupt the dialog, so network errors stay silent here.
     */
    suspend fun loadHistorySilently(page: Int, size: Int): ApiResult<List<LedgerEntry>> =
        loadHistoryInternal(page, size, notifyNetworkError = false)

    private suspend fun loadHistoryInternal(
        page: Int,
        size: Int,
        notifyNetworkError: Boolean,
    ): ApiResult<List<LedgerEntry>> = apiCall(notifyNetworkError = notifyNetworkError) {
        val response = api.queryFundHistory(
            QueryFundHistoryRequest(
                lgiaraljfwk = page.toLong(),
                dlovbzhqwrg = size.toLong(),
            ),
        ).requireOk()
        val entries = response.tnvykmtxwho.orEmpty().filterNotNull().mapNotNull { item ->
            val delta = parseDelta(item.pblrztyehmo)
            val title = item.aesuahrmqtd.ifBlank {
                if (delta >= 0) "Credits Added" else "Usage"
            }
            val kind = classify(title, delta)
            LedgerEntry(
                id = item.xvikdkoijro,
                title = title,
                timestampMillis = normalizeTime(item.xejlmjtlnzf),
                delta = delta,
                unit = when (kind) {
                    LedgerKind.REFUND -> "REFUND"
                    LedgerKind.RENDER, LedgerKind.USAGE -> "RENDER"
                    else -> "CREDITS"
                },
                kind = kind,
                refundId = if (kind == LedgerKind.REFUND) item.xvikdkoijro else 0L,
            )
        }.sortedByDescending { it.timestampMillis }
        entries
    }

    suspend fun createOrder(
        packageId: Long,
        successUrl: String? = null,
        cancelUrl: String? = null,
    ): ApiResult<CreatedOrder> = apiCall {
        val request = JsonObject().apply {
            addProperty("ybwzludhhue", packageId)
            if (successUrl != null || cancelUrl != null) {
                add("iofwatwrstm", JsonObject().apply {
                    addProperty("ucqzcjfgprt", successUrl.orEmpty())
                    addProperty("gevlqkosxyz", cancelUrl.orEmpty())
                })
            }
        }
        val response = api.initPaymentOrderRaw(request).requireOk()
        val data = response.tnvykmtxwho
        CreatedOrder(
            orderNumber = data?.fyhwsmmgjrn.orEmpty(),
            amount = data?.cwsnwpktwse ?: 0.0,
            paymentPayload = data?.qvadfmznnnc.orEmpty(),
        )
    }

    /** Verify a Google Play purchase JSON against the order created by [createOrder]. */
    suspend fun verifyOrder(
        orderNumber: String,
        purchaseJson: String,
        notifyNetworkError: Boolean = true,
    ): ApiResult<Boolean> = apiCall(notifyNetworkError = notifyNetworkError) {
        val response = api.verifyRechargeOrder(
            VerifyRechargeOrderRequest(
                lwgcmfshyji = orderNumber,
                ijckgyrnefd = purchaseJson,
            ),
        ).requireOk()
        response.tnvykmtxwho?.jtwtvjvxaff == 1L
    }

    /** Poll the payment gateway state for an order created by [createOrder]. */
    suspend fun queryOrderState(orderNumber: String): ApiResult<RechargeOrderState> =
        apiCall(notifyNetworkError = false) {
        val response = api.queryRechargeOrderStatus(
            QueryRechargeOrderStatusRequest(lwgcmfshyji = orderNumber),
        ).requireOk()
        RechargeOrderState(
            status = response.tnvykmtxwho?.gabipyazzjk ?: 0L,
            credits = response.tnvykmtxwho?.xfmkvliwaoc ?: 0.0,
        )
    }

    private fun parseDelta(raw: String): Double {
        val cleaned = raw.replace(",", "").filter { it.isDigit() || it == '-' || it == '.' }
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    private fun normalizeTime(value: Long): Long = if (value in 1..9_999_999_999L) value * 1000 else value

    private fun classify(title: String, delta: Double): LedgerKind {
        if (delta >= 0) {
            return when {
                title.contains("refund", ignoreCase = true) -> LedgerKind.REFUND
                listOf("sign", "welcome", "bonus", "gift").any { title.contains(it, true) } ->
                    LedgerKind.BONUS

                else -> LedgerKind.PURCHASE
            }
        }
        return when {
            listOf("render", "generation", "image", "video").any { title.contains(it, true) } ->
                LedgerKind.RENDER

            else -> LedgerKind.USAGE
        }
    }
}
