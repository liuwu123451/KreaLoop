package com.krealoop.loopsmith.data.model

/** One message in the customer-service conversation. */
data class ComplaintMessage(
    val id: Long,
    val content: String,
    val isSupport: Boolean,
    val timestampMillis: Long,
    val attachments: List<String>,
)

/** One option returned by the complaint configuration endpoint. */
data class ComplaintReason(
    val type: Long,
    val label: String,
)

/** Whether an order has already been complained about, and the copy to show. */
data class OrderComplaintStatus(
    val status: Long,
    val message: String,
    val buttonText: String,
    val refundId: Long,
) {
    val alreadyComplained: Boolean get() = status != 0L
}