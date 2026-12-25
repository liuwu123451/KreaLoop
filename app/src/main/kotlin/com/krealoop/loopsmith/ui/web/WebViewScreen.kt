package com.krealoop.loopsmith.ui.web

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.krealoop.loopsmith.ui.billing.BillingHeader
import com.krealoop.loopsmith.ui.design.BackCircle
import com.krealoop.loopsmith.ui.design.PillButton
import com.krealoop.loopsmith.ui.theme.KreaPalette
import kotlinx.coroutines.delay

/**
 * In-app policy / FAQ / external checkout page. Checkout pages get extra failure detection because
 * payment providers render their own error screens with HTTP 200 and JavaScript.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onResult: ((Boolean) -> Unit)? = null,
    blockSystemBack: Boolean = false,
    /** Checkout page failed to load. Caller still closes the page; this only carries the reason. */
    onFailedClose: ((String) -> Unit)? = null,
) {
    val checkoutMode = onResult != null
    var progress by remember(url) { mutableIntStateOf(0) }
    var loading by remember(url) { mutableStateOf(url.isNotBlank()) }
    var failed by remember(url) { mutableStateOf(url.isBlank()) }
    var pageError by remember(url) { mutableStateOf(false) }
    var loaded by remember(url) { mutableStateOf(false) }
    var contentReady by remember(url) { mutableStateOf(false) }
    var networkFailed by remember(url) { mutableStateOf(false) }
    var terminalPage by remember(url) { mutableStateOf(false) }
    var resultReported by remember(url) { mutableStateOf(false) }
    var failureDetail by remember(url) {
        mutableStateOf(if (url.isBlank()) "Checkout URL is empty." else null as String?)
    }
    // Normal checkout is immersive. The title bar returns only when the page or network
    // reports a problem, so a blank/failed checkout still has a visible way back.
    val showTitleBar = !checkoutMode || failed || pageError || networkFailed || terminalPage
    val context = LocalContext.current
    val localView = LocalView.current
    val hostActivity = localView.context.findActivity()
    DisposableEffect(hostActivity, showTitleBar) {
        val activity = hostActivity
        if (activity == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(activity.window, localView)
            val previous = controller.isAppearanceLightStatusBars
            controller.isAppearanceLightStatusBars = !showTitleBar
            onDispose { controller.isAppearanceLightStatusBars = previous }
        }
    }

    fun reportResult(value: Boolean) {
        if (onResult == null || resultReported) return
        resultReported = true
        onResult(value)
    }

    fun reportCheckoutResult(target: String?): Boolean {
        if (onResult == null || resultReported || target.isNullOrBlank()) return false
        val outcome = checkoutOutcome(target) ?: return false
        reportResult(outcome)
        return true
    }

    fun checkPageError(view: WebView?) {
        if (view == null || !checkoutMode || failed || pageError) return
        view.evaluateJavascript(PAGE_CHECK_SCRIPT) { result ->
            val raw = result.orEmpty().trim().trim('"')
            when {
                raw == "error" || raw.startsWith("error:") -> {
                    pageError = true
                    val detail = raw.removePrefix("error").removePrefix(":").trim()
                    if (detail.isNotBlank() && failureDetail.isNullOrBlank()) {
                        failureDetail = detail
                    }
                }
                raw == "done" -> terminalPage = true
                raw == "ready" -> contentReady = true
            }
        }
    }

    fun closeCheckout() {
        val failedPage = failed || pageError || networkFailed || url.isBlank()
        val report = onFailedClose
        if (!failedPage || report == null) {
            onBack()
            return
        }
        val message = failureDetail?.takeIf { it.isNotBlank() }
            ?: when {
                url.isBlank() -> "Checkout URL is empty."
                pageError -> "Something went wrong with this payment page."
                networkFailed -> "No internet connection."
                else -> "Unable to load this page."
            }
        report(message)
    }

    val webView = remember(url) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            setBackgroundColor(
                if (checkoutMode) android.graphics.Color.WHITE else android.graphics.Color.TRANSPARENT,
            )
            if (checkoutMode) {
                val host = this
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onSuccess() {
                            host.post { reportResult(true) }
                        }

                        @JavascriptInterface
                        fun onCancel() {
                            host.post { reportResult(false) }
                        }
                    },
                    "AndroidBridge",
                )
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    progress = 0
                    loading = true
                    failed = false
                    pageError = false
                    terminalPage = false
                    contentReady = false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (checkoutMode) view?.setBackgroundColor(android.graphics.Color.WHITE)
                    progress = 100
                    loading = false
                    reportCheckoutResult(url)
                    checkPageError(view)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    super.onReceivedError(view, request, error)
                    if (request == null || request.isForMainFrame) {
                        loading = false
                        failed = true
                        val description = error?.description?.toString()?.trim().orEmpty()
                        if (description.isNotBlank()) failureDetail = description
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                        loading = false
                        failed = true
                        val status = errorResponse?.statusCode ?: 0
                        val reason = errorResponse?.reasonPhrase?.trim().orEmpty()
                        failureDetail = if (reason.isBlank()) "HTTP $status" else "HTTP $status $reason"
                    }
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    handler?.cancel()
                    loading = false
                    failed = true
                    failureDetail = "SSL error ${error?.primaryError ?: ""}".trim()
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    loading = false
                    failed = true
                    failureDetail = "Checkout page process ended."
                    return true
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val target = request?.url ?: return false
                    if (reportCheckoutResult(target.toString())) return true
                    val scheme = target.scheme.orEmpty()
                    if (scheme == "http" || scheme == "https") return false
                    runCatching {
                        view?.context?.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(target.toString())),
                        )
                    }
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    super.onProgressChanged(view, newProgress)
                    progress = newProgress
                }
            }
        }
    }

    // A checkout must never spin forever on a blank, expired or never-answered page.
    LaunchedEffect(url, checkoutMode) {
        if (url.isBlank() || !checkoutMode) return@LaunchedEffect
        delay(20_000)
        if (!contentReady && !failed && !pageError) {
            webView.stopLoading()
            loading = false
            failed = true
            if (failureDetail.isNullOrBlank()) failureDetail = "Checkout page timed out."
        }
    }

    // Keep the title bar available for real connectivity loss. Two failed checks avoid a
    // transient network-validation flip hiding the page behind a false error overlay.
    LaunchedEffect(url, checkoutMode) {
        if (url.isBlank() || !checkoutMode) return@LaunchedEffect
        var failures = 0
        while (true) {
            if (hasInternet(context)) {
                failures = 0
                if (contentReady && !failed && !pageError) networkFailed = false
            } else {
                failures += 1
                if (failures >= 2) {
                    networkFailed = true
                    if (failureDetail.isNullOrBlank()) failureDetail = "No internet connection."
                }
            }
            if (!failed && !pageError) checkPageError(webView)
            delay(2_000)
        }
    }

    DisposableEffect(url) {
        onDispose {
            webView.stopLoading()
            runCatching { webView.removeJavascriptInterface("AndroidBridge") }
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    BackHandler {
        when {
            // Terminal provider pages (error / payment complete) return straight to recharge.
            terminalPage -> onBack()
            failed || pageError -> closeCheckout()
            // Child pages (privacy, terms, etc.) go back inside the WebView first.
            webView.canGoBack() -> webView.goBack()
            // The checkout landing page itself must not be dismissed with system back.
            blockSystemBack -> Unit
            else -> onBack()
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(if (showTitleBar) KreaPalette.Ink else Color.White)
            .then(if (showTitleBar) Modifier else Modifier.statusBarsPadding()),
    ) {
        if (showTitleBar) {
            BillingHeader(
                title = title,
                onBack = {
                    if (checkoutMode && (failed || pageError || networkFailed || url.isBlank())) {
                        closeCheckout()
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.statusBarsPadding(),
            )
        }

        if (!failed && !pageError && progress in 0..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = KreaPalette.Peach,
                trackColor = KreaPalette.SurfaceSoft,
            )
        }

        Box(Modifier.fillMaxSize()) {
            if (url.isNotBlank()) {
                AndroidView(
                    factory = {
                        webView.apply {
                            if (!loaded) {
                                loaded = true
                                loadUrl(url)
                            }
                        }
                    },
                    update = {},
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                )
            }

            if (failed || pageError || url.isBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(KreaPalette.Ink.copy(alpha = 0.97f))
                        .navigationBarsPadding()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = KreaPalette.Peach,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = when {
                            url.isBlank() -> "This page is not available yet."
                            pageError -> "Something went wrong with this payment page."
                            else -> "Unable to load this page."
                        },
                        modifier = Modifier.padding(top = 14.dp),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp),
                        color = KreaPalette.Cream,
                        textAlign = TextAlign.Center,
                    )
                    if (url.isNotBlank()) {
                        Text(
                            text = "Check your connection and try again, or choose another payment method.",
                            modifier = Modifier.padding(top = 7.dp),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = KreaPalette.CreamMuted,
                            textAlign = TextAlign.Center,
                        )
                        PillButton(
                            text = "Retry",
                            onClick = {
                                failed = false
                                pageError = false
                                terminalPage = false
                                contentReady = false
                                loading = true
                                progress = 0
                                webView.loadUrl(url)
                            },
                            modifier = Modifier.padding(top = 16.dp),
                            container = KreaPalette.Tan,
                            contentColor = Color(0xFF1A0B2E),
                            height = 48.dp,
                        )
                    }
                }
            }
        }
    }
}

/** True when the device has a validated network path, so an empty checkout is a failure. */
private fun hasInternet(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** External checkout returns to a success/cancel URL; map it to the checkout result. */
private fun checkoutOutcome(raw: String): Boolean? {
    val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
    val path = uri.path.orEmpty().trimEnd('/').lowercase()
    val status = uri.getQueryParameter("status").orEmpty().lowercase()
    return when {
        path.endsWith("success") || path.endsWith("succeeded") || status == "success" -> true
        path.endsWith("cancel") || path.endsWith("cancelled") || status == "cancel" -> false
        else -> null
    }
}

/** Detects provider error pages that still return HTTP 200. */
private const val PAGE_CHECK_SCRIPT = """
(function () {
  try {
    var href = (location.href || '').toLowerCase();
    if (href.indexOf('chrome-error') >= 0 || href.indexOf('neterror') >= 0) return 'error:chrome-error';
    var title = (document.title || '').toLowerCase();
    var text = (title + ' ' + (document.body ? document.body.innerText : '')).toLowerCase();
    if (text.indexOf('webpage not available') >= 0) return 'error:webpage not available';
    if (text.indexOf('net::err_') >= 0) return 'error:net error';
    if (text.indexOf('err_name_not_resolved') >= 0) return 'error:err_name_not_resolved';
    if (text.indexOf('err_internet_disconnected') >= 0) return 'error:err_internet_disconnected';
    if (text.indexOf('err_connection') >= 0) return 'error:err_connection';
    var controls = document.querySelectorAll('input, select, button, form').length;
    if (text.indexOf('something went wrong') >= 0) return 'error:something went wrong';
    if (text.indexOf("you're all done here") >= 0 ||
        text.indexOf('you’re all done here') >= 0 ||
        text.indexOf('payment complete') >= 0 ||
        text.indexOf('payment successful') >= 0 ||
        text.indexOf('thanks for your payment') >= 0) return 'done';
    var bodyText = document.body ? (document.body.innerText || '') : '';
    if (bodyText.trim().length > 20) return 'ready';
    return 'loading';
  } catch (e) {
    return 'ok';
  }
})()
"""

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
