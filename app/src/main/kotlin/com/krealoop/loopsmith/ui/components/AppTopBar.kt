package com.krealoop.loopsmith.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krealoop.loopsmith.R
import com.krealoop.loopsmith.ui.design.Wordmark
import com.krealoop.loopsmith.ui.home.creditLabel
import com.krealoop.loopsmith.ui.home.formatCredits
import com.krealoop.loopsmith.ui.theme.KreaPalette
import com.krealoop.loopsmith.ui.theme.KreaType
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * The top bar shared by each tab: word mark (APP name) + points capsule + gear entrance.
 *
 * Color/size according to the design draft: word mark TabSelected, capsule bottom #231F1C, gear round bottom TabSelected + GearInk.
 */
@Composable
fun AppTopBar(
    credits: Double,
    onOpenProfile: () -> Unit,
    onOpenCredits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Wordmark(
            size = 40.sp,
            color = KreaPalette.TabSelected,
        )
        Spacer(Modifier.weight(1f))
        CreditsPill(credits = credits, onClick = onOpenCredits)
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(KreaPalette.TabSelected)
                .clickable(onClick = onOpenProfile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Profile",
                tint = KreaPalette.GearInk,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CreditsPill(credits: Double, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(34.5.dp)
            .clip(RoundedCornerShape(17.25.dp))
            .background(KreaPalette.PillSurface)
            .clickable(onClick = onClick)
            .padding(start = 7.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(KreaPalette.BadgeInk),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = formatCredits(credits),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = KreaPalette.Cream,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = creditLabel(credits),
            style = KreaType.eyebrow(9.5.sp, 1.1.sp, KreaPalette.TabSelected),
        )
    }
}

@Preview(name = "AppTopBar", widthDp = 390, heightDp = 64, showBackground = true, backgroundColor = 0xFF161310)
@Composable
private fun AppTopBarPreview() {
    KreaLoopTheme {
        Box(Modifier.fillMaxWidth().background(KreaPalette.Ink)) {
            AppTopBar(credits = 500.0, onOpenProfile = {}, onOpenCredits = {})
        }
    }
}