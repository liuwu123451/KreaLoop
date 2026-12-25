package com.krealoop.loopsmith

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.krealoop.loopsmith.billing.CheckoutReturnBus
import com.krealoop.loopsmith.ui.KreaRoot
import com.krealoop.loopsmith.ui.theme.KreaLoopTheme

/**
 * Single Activity + Compose. Portrait screen, edge-to-edge, the rest of the pages are Compose tabs.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Drop the system splash as soon as this window has drawn. Holding that view
            // covers the player, so the opening video never produces a first frame.
            // SplashScreen keeps the same logo on top of the video until that frame.
            splashScreen.setOnExitAnimationListener { view -> view.remove() }
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val transparent = Color.Transparent.toArgb()
        val barColor = 0xFF161310.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(barColor),
            navigationBarStyle = SystemBarStyle.dark(barColor),
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = transparent
        @Suppress("DEPRECATION")
        window.navigationBarColor = transparent
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            KreaLoopTheme {
                KreaRoot()
            }
        }
        handleCheckoutIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCheckoutIntent(intent)
    }

    private fun handleCheckoutIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        intent.data?.let { CheckoutReturnBus.publish(it.toString()) }
    }
}