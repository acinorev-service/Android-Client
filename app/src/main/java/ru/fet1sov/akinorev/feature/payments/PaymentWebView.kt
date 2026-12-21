package ru.fet1sov.akinorev.feature.payments

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private const val AboutBlank = "about:blank"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PaymentWebView(
    url: String,
    modifier: Modifier = Modifier,
    reloadKey: Int = 0,
    onReturnToApp: (String) -> Unit,
    onPageStarted: () -> Unit = {},
    onPageFinished: () -> Unit = {},
    onError: () -> Unit = {},
) {
    val context = LocalContext.current
    val callbacks = rememberUpdatedState(
        PaymentWebViewCallbacks(
            onReturnToApp = onReturnToApp,
            onPageStarted = onPageStarted,
            onPageFinished = onPageFinished,
            onError = onError,
        ),
    )
    val lastUrl = remember { arrayOf("") }
    val lastReload = remember { arrayOf(-1) }
    val webView = remember(context) {
        buildPaymentWebView(context = context, callbacks = { callbacks.value })
    }

    AndroidView(
        factory = { webView },
        modifier = modifier,
        update = { view ->
            if (lastUrl[0] != url || lastReload[0] != reloadKey) {
                lastUrl[0] = url
                lastReload[0] = reloadKey
                view.loadUrl(url)
            }
        },
    )

    DisposableEffect(context) {
        onDispose {
            webView.stopLoading()
            webView.loadUrl(AboutBlank)
            webView.destroy()
        }
    }
}

private data class PaymentWebViewCallbacks(
    val onReturnToApp: (String) -> Unit,
    val onPageStarted: () -> Unit,
    val onPageFinished: () -> Unit,
    val onError: () -> Unit,
)

private fun buildPaymentWebView(
    context: Context,
    callbacks: () -> PaymentWebViewCallbacks,
): WebView {
    val webView = WebView(context)
    val cookieManager = CookieManager.getInstance().apply { setAcceptCookie(true) }
    cookieManager.setAcceptThirdPartyCookies(webView, true)

    return webView.apply {
        setBackgroundColor(Color.WHITE)

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                if (isPaymentReturnUrl(target)) {
                    callbacks().onReturnToApp(target.toString())
                    return true
                }
                return when (target.scheme?.lowercase()) {
                    "http", "https", "about", "blob", "data", "javascript" -> false
                    else -> {
                        openExternally(context, target)
                        true
                    }
                }
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                if (isPaymentReturnUrl(Uri.parse(url))) {
                    callbacks().onReturnToApp(url)
                    return
                }
                if (url != AboutBlank) callbacks().onPageStarted()
                super.onPageStarted(view, url, favicon)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (!isPaymentReturnUrl(Uri.parse(url))) callbacks().onPageFinished()
                super.onPageFinished(view, url)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) {
                    if (isPaymentReturnUrl(request.url)) {
                        callbacks().onReturnToApp(request.url.toString())
                    } else {
                        callbacks().onError()
                    }
                }
                super.onReceivedError(view, request, error)
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                    if (isPaymentReturnUrl(request.url)) {
                        callbacks().onReturnToApp(request.url.toString())
                    } else {
                        callbacks().onError()
                    }
                }
                super.onReceivedHttpError(view, request, errorResponse)
            }
        }
    }
}

private fun isPaymentReturnUrl(uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    if (uri.getQueryParameter("payment") == "success") return true
    val host = uri.host?.lowercase() ?: return false
    return (host == "localhost" || host == "127.0.0.1") && uri.port == 5173
}

private fun openExternally(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Нет приложения, поддерживающего схему — остаёмся в WebView.
    }
}
