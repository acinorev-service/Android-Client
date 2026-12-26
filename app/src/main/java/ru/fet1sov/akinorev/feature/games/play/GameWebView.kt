package ru.fet1sov.akinorev.feature.games.play

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewCompat
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.ui.system.LocalHolidaySnowflakesSuppression
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GameWebView(
    url: String,
    modifier: Modifier = Modifier,
    platformBridge: GamePlatformBridge? = null,
    onPageStarted: () -> Unit = {},
    onPageFinished: () -> Unit = {},
    onError: () -> Unit = {},
) {
    val context = LocalContext.current
    val snowflakesSuppression = LocalHolidaySnowflakesSuppression.current
    DisposableEffect(snowflakesSuppression) {
        snowflakesSuppression.acquire()
        onDispose { snowflakesSuppression.release() }
    }
    var orientation by remember(context) { mutableStateOf(readDeviceOrientation(context)) }

    DisposableEffect(context) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val targetDisplayId = runCatching { context.display?.displayId }.getOrNull()
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (targetDisplayId == null || displayId == targetDisplayId) {
                    orientation = readDeviceOrientation(context)
                }
            }
        }
        displayManager?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        orientation = readDeviceOrientation(context)
        onDispose {
            displayManager?.unregisterDisplayListener(listener)
        }
    }

    val orientationBridge = remember(context) { OrientationBridge(orientation) }
    val callbacks = rememberUpdatedState(WebViewCallbacks(onPageStarted, onPageFinished, onError))
    val fullscreenHost = remember(context) { FullscreenHost(context) }
    val lastLoadedUrl = remember { arrayOf("") }

    val webView = remember(context) {
        buildGameWebView(
            context = context,
            callbacks = { callbacks.value },
            fullscreenHost = fullscreenHost,
            orientationBridge = orientationBridge,
            platformBridge = platformBridge,
        )
    }

    LaunchedEffect(webView, orientation) {
        orientationBridge.value = orientation
        webView.evaluateJavascript(OrientationRefreshScript, null)
    }

    AndroidView(
        factory = { webView },
        modifier = modifier,
        update = { view ->
            if (lastLoadedUrl[0] != url) {
                lastLoadedUrl[0] = url
                view.loadUrl(url)
            }
        },
    )

    DisposableEffect(context) {
        onDispose {
            platformBridge?.detach()
            fullscreenHost.hide()
            webView.stopLoading()
            webView.loadUrl(AboutBlank)
            webView.destroy()
        }
    }
}

private data class WebViewCallbacks(
    val onPageStarted: () -> Unit,
    val onPageFinished: () -> Unit,
    val onError: () -> Unit,
)

private fun buildGameWebView(
    context: Context,
    callbacks: () -> WebViewCallbacks,
    fullscreenHost: FullscreenHost,
    orientationBridge: OrientationBridge,
    platformBridge: GamePlatformBridge?,
): WebView {
    val webView = WebView(context)
    val cookieManager = CookieManager.getInstance().apply { setAcceptCookie(true) }
    cookieManager.setAcceptThirdPartyCookies(webView, true)

    return webView.apply {
    layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
    )
    setBackgroundColor(Color.BLACK)
    isLongClickable = false
    setOnLongClickListener { true }
    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
    addJavascriptInterface(orientationBridge, OrientationBridgeName)
    runCatching {
        WebViewCompat.addDocumentStartJavaScript(this, OrientationScript, setOf("*"))
    }
    if (platformBridge != null) {
        addJavascriptInterface(platformBridge, PlatformHostName)
        runCatching {
            WebViewCompat.addDocumentStartJavaScript(this, PlatformBridgeScript, setOf("*"))
        }
        platformBridge.attach { payload ->
            post {
                evaluateJavascript(
                    "window.__MTPlatformDeliver && window.__MTPlatformDeliver(${quoteJs(payload)});",
                    null,
                )
            }
        }
    }

    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        mediaPlaybackRequiresUserGesture = false
        useWideViewPort = true
        loadWithOverviewMode = true
        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        cacheMode = WebSettings.LOAD_DEFAULT
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
        textZoom = 100
        allowFileAccess = false
        allowContentAccess = false
        javaScriptCanOpenWindowsAutomatically = false
        userAgentString = userAgentString.replace("; wv", "")
    }

    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val response = bootRedirectResponse(request.url)
            if (response != null) {
                Log.d(LogTag, "boot intercepted: ${request.url}")
            }
            return response ?: super.shouldInterceptRequest(view, request)
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val target = request.url
            when (target.scheme?.lowercase()) {
                "http", "https", "about", "blob", "data", "javascript" -> return false
            }
            openExternally(context, target)
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
            if (url != AboutBlank) {
                Log.d(LogTag, "page started: $url")
                callbacks().onPageStarted()
            }
            super.onPageStarted(view, url, favicon)
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (url != AboutBlank) {
                Log.d(LogTag, "page finished: $url")
                view.evaluateJavascript(OrientationRefreshScript, null)
                callbacks().onPageFinished()
            }
            super.onPageFinished(view, url)
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: android.webkit.WebResourceError,
        ) {
            if (request.isForMainFrame) {
                Log.e(LogTag, "main frame error ${error.errorCode} ${error.description}: ${request.url}")
                callbacks().onError()
            }
            super.onReceivedError(view, request, error)
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: android.webkit.WebResourceResponse,
        ) {
            if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                Log.e(LogTag, "main frame http ${errorResponse.statusCode}: ${request.url}")
                callbacks().onError()
            }
            super.onReceivedHttpError(view, request, errorResponse)
        }
    }

    webChromeClient = object : WebChromeClient() {
        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view == null) return
            fullscreenHost.show(view, callback)
        }

        override fun onHideCustomView() {
            fullscreenHost.hide()
        }
    }
    }
}

// CDN отдаёт игру через boot-страницу облачных сохранений, которая ждёт ответа
// родительского окна до 5 секунд. В WebView родителя нет: сразу уводим браузер
// на index.html игры, сохраняя параметры комнаты и облачной сессии.
private fun bootRedirectResponse(url: Uri): WebResourceResponse? {
    val path = url.path ?: return null
    if (!path.endsWith(BootSuffix)) return null

    val gameId = url.getQueryParameter("game").orEmpty()
    if (gameId.isBlank()) return null

    val redirect = StringBuilder()
        .append(resolveGameOrigin(url))
        .append(path.removeSuffix(BootSuffix))
        .append("/index.html?mt_game=")
        .append(Uri.encode(gameId))
    url.getQueryParameter("room")?.takeIf { it.isNotBlank() }?.let {
        redirect.append("&room=").append(Uri.encode(it))
    }
    if (url.getQueryParameter("online") == "1") {
        redirect.append("&online=1")
    }

    val html = """
        <!doctype html>
        <html><head><meta charset="utf-8"></head>
        <body><script>location.replace(${quoteJs(redirect.toString())});</script></body></html>
    """.trimIndent()

    return WebResourceResponse(
        "text/html",
        "UTF-8",
        ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)),
    )
}

private fun resolveGameOrigin(url: Uri): String {
    val host = url.host.orEmpty()
    if (host.isNotBlank() && !isLoopbackHost(host)) {
        return buildOrigin(url.scheme, host, url.port)
    }

    val cdn = runCatching { Uri.parse(BuildConfig.CDN_BASE_URL) }.getOrNull()
    val cdnHost = cdn?.host
    val useCdnHost = !cdnHost.isNullOrBlank() && !isLoopbackHost(cdnHost)
    val fallbackHost = if (useCdnHost) {
        cdnHost!!
    } else {
        runCatching { Uri.parse(BuildConfig.API_BASE_URL).host }.getOrNull() ?: host
    }
    val cdnPort = cdn?.port ?: -1
    val fallbackPort = when {
        cdnPort > 0 -> cdnPort
        useCdnHost -> 0
        else -> url.port.takeIf { it > 0 } ?: DefaultCdnPort
    }
    val scheme = cdn?.scheme?.takeIf { it.isNotBlank() } ?: url.scheme ?: "http"

    return buildOrigin(scheme, fallbackHost, fallbackPort)
}

private fun buildOrigin(scheme: String?, host: String, port: Int): String {
    val resolvedScheme = scheme?.takeIf { it.isNotBlank() } ?: "http"
    val portPart = if (port > 0) ":$port" else ""
    return "$resolvedScheme://$host$portPart"
}

private fun isLoopbackHost(host: String): Boolean {
    val normalized = host.lowercase().removePrefix("[").removeSuffix("]")
    return normalized == "localhost" ||
        normalized == "127.0.0.1" ||
        normalized == "0.0.0.0" ||
        normalized == "::1"
}

private fun quoteJs(value: String): String = buildString {
    append('"')
    value.forEach { char ->
        when (char) {
            '"', '\\' -> append('\\').append(char)
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(char)
        }
    }
    append('"')
}

private fun openExternally(context: Context, target: Uri) {
    when (target.scheme?.lowercase()) {
        "http", "https", "about", "blob", "data", "javascript", null -> return
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private class FullscreenHost(private val context: Context) {
    private var dialog: Dialog? = null
    private var callback: WebChromeClient.CustomViewCallback? = null

    fun show(view: View, customViewCallback: WebChromeClient.CustomViewCallback?) {
        hide()

        val container = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
            setContentView(container)
            window?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.TRANSPARENT
            }
            setOnDismissListener {
                (view.parent as? ViewGroup)?.removeView(view)
                callback?.onCustomViewHidden()
                callback = null
            }
            show()
        }
        callback = customViewCallback
    }

    fun hide() {
        dialog?.dismiss()
        dialog = null
    }
}

private data class DeviceOrientation(
    val isLandscape: Boolean,
    val angle: Int,
) {
    val name: String = if (isLandscape) "landscape" else "portrait"
}

private class OrientationBridge(initial: DeviceOrientation) {
    @Volatile
    var value: DeviceOrientation = initial

    @JavascriptInterface
    fun orientation(): String = value.name

    @JavascriptInterface
    fun angle(): Int = value.angle
}

private fun readDeviceOrientation(context: Context): DeviceOrientation {
    val display = runCatching { context.display }.getOrNull() ?: return DeviceOrientation(false, 0)
    val metrics = DisplayMetrics()
    @Suppress("DEPRECATION")
    display.getRealMetrics(metrics)
    return DeviceOrientation(
        isLandscape = metrics.widthPixels > metrics.heightPixels,
        angle = rotationAngle(display.rotation),
    )
}

private fun rotationAngle(rotation: Int): Int = when (rotation) {
    Surface.ROTATION_90 -> 90
    Surface.ROTATION_180 -> 180
    Surface.ROTATION_270 -> 270
    else -> 0
}

private const val OrientationBridgeName = "__MTNativeOrientation"
private const val OrientationRefreshScript =
    "window.__MTRefreshOrientation && window.__MTRefreshOrientation();"
private const val OrientationScript = """(function(){
  function publish(){
    var bridge = window.__MTNativeOrientation;
    var name = 'portrait';
    var angle = 0;
    try {
      if (bridge) {
        name = String(bridge.orientation());
        angle = Number(bridge.angle()) || 0;
      }
    } catch (e) {}
    if (name !== 'landscape') name = 'portrait';
    var landscape = name === 'landscape';
    var detail = {
      type: name,
      orientation: name,
      portrait: !landscape,
      landscape: landscape,
      angle: angle
    };
    window.__MT_ORIENTATION__ = name;
    window.__MT_ORIENTATION_ANGLE__ = angle;
    window.__MT_IS_LANDSCAPE__ = landscape;
    window.__MT_IS_PORTRAIT__ = !landscape;
    window.__MT = window.__MT || {};
    window.__MT.orientation = {
      current: function(){ return name; },
      type: function(){ return name; },
      angle: function(){ return angle; },
      isPortrait: function(){ return !landscape; },
      isLandscape: function(){ return landscape; }
    };
    try {
      var root = document.documentElement;
      if (root) {
        root.setAttribute('data-mt-orientation', name);
        root.classList.toggle('mt-orientation-landscape', landscape);
        root.classList.toggle('mt-orientation-portrait', !landscape);
      }
      window.dispatchEvent(new CustomEvent('mt:orientation', { detail: detail }));
    } catch (e) {}
  }
  window.__MTRefreshOrientation = publish;
  publish();
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', publish, { once: true });
  }
})();"""

private const val PlatformHostName = "__MTNativeHost"
private const val PlatformBridgeScript = """(function(){
  if (window.__mtPlatformHostInstalled) return;
  window.__mtPlatformHostInstalled = true;
  var channel = new MessageChannel();
  var port = channel.port1;
  port.postMessage = function(message){
    try {
      var host = window.__MTNativeHost;
      var payload = typeof message === 'string' ? message : JSON.stringify(message);
      if (host && typeof host.postMessage === 'function') host.postMessage(payload);
    } catch (err) {}
  };
  try {
    Object.defineProperty(window, 'parent', {
      configurable: true,
      get: function(){ return port; }
    });
  } catch (err) {}
  window.__MTPlatformDeliver = function(raw){
    try {
      var data = typeof raw === 'string' ? JSON.parse(raw) : raw;
      window.dispatchEvent(new MessageEvent('message', {
        data: data,
        origin: window.location.origin,
        source: port
      }));
    } catch (err) {}
  };
})();"""

private const val AboutBlank = "about:blank"
private const val BootSuffix = "/__acinorev/boot.html"
private const val LogTag = "GameWebView"
private const val DefaultCdnPort = 8090
