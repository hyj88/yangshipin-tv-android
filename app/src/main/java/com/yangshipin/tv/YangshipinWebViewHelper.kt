package com.yangshipin.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

object YangshipinWebViewHelper {

    const val TARGET_URL = "https://www.yangshipin.cn/tv/home"

    const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private var cachedBridgeJs: String? = null

    fun desktopHeaders(): Map<String, String> = mapOf(
        "X-Requested-With" to "",
        "Referer" to "https://www.yangshipin.cn/",
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
        "Accept-Language" to "zh-CN,zh;q=0.9,en;q=0.8",
        "Sec-Fetch-Dest" to "document",
        "Sec-Fetch-Mode" to "navigate",
        "Sec-Fetch-Site" to "same-origin"
    )

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView) {
        webView.setBackgroundColor(Color.BLACK)
        // Hardware layer is required for smooth video/WebGL decoding on Android TV
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        webView.isHorizontalScrollBarEnabled = false
        webView.isVerticalScrollBarEnabled = false

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.userAgentString = DESKTOP_CHROME_UA
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false

        // Prevent X-Requested-With header so yangshipin.cn does not redirect to m.yangshipin.cn
        clearRequestedWithHeader(settings)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)
    }

    private fun clearRequestedWithHeader(settings: WebSettings) {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
            }
        } catch (_: Throwable) {
            // Fallback to reflection below
        }

        try {
            val field = settings.javaClass.getDeclaredField("mRequestedWithHeader")
            field.isAccessible = true
            field.set(settings, "")
        } catch (_: Throwable) {
            // Best-effort only
        }
    }

    fun loadBridgeScript(context: Context): String {
        cachedBridgeJs?.let { return it }
        val script = context.assets.open("yangshipin_bridge.js")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        cachedBridgeJs = script
        return script
    }
}
