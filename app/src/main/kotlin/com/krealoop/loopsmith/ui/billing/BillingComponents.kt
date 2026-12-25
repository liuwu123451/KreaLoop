package com.krealoop.loopsmith.ui.billing

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.theme.KreaPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Shared header for the billing pages (back circle + title). */
@Composable
fun BillingHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackCircle(onClick = onBack)
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Cream,
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Static credit coin: dark radial disc with the app sparkle logo (no infinite animation). */
@Composable
fun CreditCoin(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF4A331F), Color(0xFF1B130D)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(size * 0.78f),
        )
    }
}

fun formatPrice(value: Double): String = String.format(Locale.US, "\$%.2f", value)

fun formatLedgerDate(millis: Long): String {
    if (millis <= 0L) return ""
    val format = SimpleDateFormat("HH:mm:ss MM-dd-yyyy", Locale.US)
    return format.format(Date(millis))
}

fun seasonStatement(): String {
    val calendar = Calendar.getInstance()
    val season = when (calendar.get(Calendar.MONTH)) {
        in 2..4 -> "Spring"
        in 5..7 -> "Summer"
        in 8..10 -> "Autumn"
        else -> "Winter"
    }
    return "$season ${calendar.get(Calendar.YEAR)} Statement"
}
