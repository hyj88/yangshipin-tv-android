package com.yangshipin.tv

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.yangshipin.tv.databinding.ActivityMainBinding
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var channelAdapter: ChannelAdapter
    private lateinit var switchController: ChannelSwitchController

    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentCategory: ChannelCategory = ChannelCategory.CCTV
    private var cctvChannels: List<TvChannel> = DefaultChannels.cctvList
    private var weishiChannels: List<TvChannel> = DefaultChannels.weishiList

    private var isMenuVisible = false
    private var isRewardPopupVisible = false
    private var redirectRetryCount = 0
    private var lastBackPressMs = 0L

    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val showRewardPopupRunnable = Runnable { showRewardPopup() }
    private val autoHideMenuRunnable = Runnable { hideChannelMenu() }
    private val autoHideOsdRunnable = Runnable {
        binding.channelOsd.animate()
            .alpha(0f)
            .setDuration(220L)
            .withEndAction { binding.channelOsd.visibility = View.GONE }
            .start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enableImmersiveFullscreen()

        setupSwitchController()
        setupChannelMenu()
        setupWebView()
        loadYangshipinHome()
        mainHandler.postDelayed(showRewardPopupRunnable, REWARD_POPUP_DELAY_MS)
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun setupSwitchController() {
        switchController = ChannelSwitchController(
            onExecuteSwitch = { channel ->
                hideChannelMenu()
                executeInPageChannelSwitch(channel)
                showOsd(channel.displayTitle, "正在切换…")
                channelAdapter.updateStatus(
                    playingName = switchController.currentChannel.name,
                    pendingName = null
                )
            },
            onCountdownTick = { pendingChannel, remainingSeconds ->
                binding.cooldownBadge.visibility = View.VISIBLE
                binding.cooldownBadge.text =
                    "已选 ${pendingChannel.name} · ${remainingSeconds}秒后自动换台（按确定立即切换）"
            },
            onCountdownCleared = {
                binding.cooldownBadge.visibility = View.GONE
            }
        )
    }

    private fun setupChannelMenu() {
        channelAdapter = ChannelAdapter(
            onChannelSelected = { channel ->
                hideChannelMenu()
                switchController.switchImmediately(channel)
            },
            onItemFocused = { position ->
                resetMenuAutoHideTimer()
                if (isMenuVisible) {
                    channelAdapter.getItemAt(position)?.let { focusedChannel ->
                        switchController.scheduleAutoSwitch(focusedChannel)
                    }
                }
            }
        )

        binding.channelRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = channelAdapter
            itemAnimator = null // Disable item animations for crisp D-Pad navigation
        }

        binding.tabCctv.setOnClickListener { switchMenuCategory(ChannelCategory.CCTV) }
        binding.tabWeishi.setOnClickListener { switchMenuCategory(ChannelCategory.WEISHI) }

        refreshCategoryUi()
    }

    @SuppressLint("JavascriptInterface")
    private fun setupWebView() {
        YangshipinWebViewHelper.configure(binding.webView)
        binding.webView.addJavascriptInterface(YangshipinJsBridge(), "YangshipinAndroid")

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun getDefaultVideoPoster(): Bitmap {
                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.BLACK)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                customFullscreenView?.let { binding.fullscreenContainer.removeView(it) }
                customFullscreenView = view
                customViewCallback = callback
                binding.fullscreenContainer.addView(view)
                binding.fullscreenContainer.visibility = View.VISIBLE
            }

            override fun onHideCustomView() {
                customFullscreenView?.let { binding.fullscreenContainer.removeView(it) }
                customFullscreenView = null
                binding.fullscreenContainer.visibility = View.GONE
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
            }
        }

        binding.webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.contains("m.yangshipin.cn")) {
                    if (redirectRetryCount < 3) {
                        redirectRetryCount++
                        mainHandler.post { loadYangshipinHome() }
                    }
                    return true
                }
                return false
            }

            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                super.onPageStarted(view, url, favicon)
                if (url != null && url.contains("m.yangshipin.cn") && redirectRetryCount < 3) {
                    redirectRetryCount++
                    mainHandler.post { loadYangshipinHome() }
                    return
                }
                injectBridgeScript()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null && url.contains("m.yangshipin.cn") && redirectRetryCount < 3) {
                    redirectRetryCount++
                    mainHandler.post { loadYangshipinHome() }
                    return
                }
                redirectRetryCount = 0
                injectBridgeScript()
                // Fallback: reveal WebView after 10s if playback ready callback hasn't fired
                mainHandler.postDelayed({
                    revealVideoSurface()
                }, 10000L)
            }

            @SuppressLint("WebViewClientOnReceivedSslError")
            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                // Allow date-only SSL errors (common on Android TV boxes / emulator snapshots with stale clocks)
                val isDateIssue = error?.primaryError == SslError.SSL_NOTYETVALID ||
                    error?.primaryError == SslError.SSL_EXPIRED
                if (isDateIssue) {
                    handler?.proceed()
                } else {
                    handler?.cancel()
                }
            }
        }
    }

    private fun loadYangshipinHome() {
        binding.webView.alpha = 0f
        binding.loadingOverlay.alpha = 1f
        binding.loadingOverlay.visibility = View.VISIBLE
        binding.webView.loadUrl(
            YangshipinWebViewHelper.TARGET_URL,
            YangshipinWebViewHelper.desktopHeaders()
        )
    }

    private fun revealVideoSurface() {
        if (binding.loadingOverlay.visibility != View.VISIBLE && binding.webView.alpha == 1f) return
        binding.webView.animate().alpha(1f).setDuration(220L).start()
        binding.loadingOverlay.animate()
            .alpha(0f)
            .setDuration(220L)
            .withEndAction { binding.loadingOverlay.visibility = View.GONE }
            .start()
    }

    private fun injectBridgeScript() {
        val script = YangshipinWebViewHelper.loadBridgeScript(this)
        binding.webView.evaluateJavascript(script, null)
    }

    private fun executeInPageChannelSwitch(channel: TvChannel) {
        val safeCategory = JSONObject.quote(channel.category.label)
        val safeName = JSONObject.quote(channel.name)
        val js = "window.__yspTV && window.__yspTV.switchChannel($safeCategory, $safeName);"
        binding.webView.evaluateJavascript(js, null)
    }

    private fun showChannelMenu() {
        if (isMenuVisible) {
            resetMenuAutoHideTimer()
            return
        }
        isMenuVisible = true
        currentCategory = switchController.currentChannel.category
        refreshCategoryUi()

        binding.channelMenuContainer.apply {
            visibility = View.VISIBLE
            translationX = if (width > 0) -width.toFloat() else -320f
            alpha = 0.2f
            animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(180L)
                .start()
        }

        focusCurrentChannelInList()
        resetMenuAutoHideTimer()
    }

    private fun hideChannelMenu() {
        if (!isMenuVisible) return
        isMenuVisible = false
        mainHandler.removeCallbacks(autoHideMenuRunnable)

        binding.channelMenuContainer.animate()
            .translationX(-binding.channelMenuContainer.width.toFloat().coerceAtLeast(284f))
            .alpha(0f)
            .setDuration(160L)
            .withEndAction {
                binding.channelMenuContainer.visibility = View.GONE
            }
            .start()
    }

    private fun resetMenuAutoHideTimer() {
        mainHandler.removeCallbacks(autoHideMenuRunnable)
        mainHandler.postDelayed(autoHideMenuRunnable, MENU_AUTO_HIDE_MS)
    }

    private fun switchMenuCategory(category: ChannelCategory) {
        if (currentCategory == category) return
        currentCategory = category
        refreshCategoryUi()
        focusCurrentChannelInList()
        resetMenuAutoHideTimer()
    }

    private fun refreshCategoryUi() {
        val isCctv = currentCategory == ChannelCategory.CCTV
        binding.tabCctv.setTextColor(
            ContextCompat.getColor(
                this,
                if (isCctv) R.color.accent_red else R.color.text_secondary
            )
        )
        binding.tabWeishi.setTextColor(
            ContextCompat.getColor(
                this,
                if (!isCctv) R.color.accent_red else R.color.text_secondary
            )
        )
        binding.tabIndicatorCctv.setBackgroundColor(
            ContextCompat.getColor(
                this,
                if (isCctv) R.color.accent_red else android.R.color.transparent
            )
        )
        binding.tabIndicatorWeishi.setBackgroundColor(
            ContextCompat.getColor(
                this,
                if (!isCctv) R.color.accent_red else android.R.color.transparent
            )
        )

        val list = if (isCctv) cctvChannels else weishiChannels
        channelAdapter.submitList(
            newChannels = list,
            playingName = switchController.currentChannel.name,
            pendingName = switchController.pendingChannel?.name
        )
    }

    private fun focusCurrentChannelInList() {
        val targetName = switchController.pendingChannel?.name ?: switchController.currentChannel.name
        val targetIndex = channelAdapter.indexOfChannel(targetName)
        binding.channelRecyclerView.scrollToPosition(targetIndex)
        binding.channelRecyclerView.post {
            val holder = binding.channelRecyclerView.findViewHolderForAdapterPosition(targetIndex)
            holder?.itemView?.requestFocus()
        }
    }

    private fun showOsd(title: String, status: String) {
        mainHandler.removeCallbacks(autoHideOsdRunnable)
        binding.osdChannelName.text = title
        binding.osdStatus.text = status
        binding.channelOsd.alpha = 1f
        binding.channelOsd.visibility = View.VISIBLE
        mainHandler.postDelayed(autoHideOsdRunnable, OSD_AUTO_HIDE_MS)
    }

    private fun showRewardPopup() {
        if (isFinishing || isDestroyed || isRewardPopupVisible) return
        if (isMenuVisible) {
            hideChannelMenu()
        }
        isRewardPopupVisible = true
        binding.rewardPopupOverlay.apply {
            alpha = 0f
            visibility = View.VISIBLE
            animate().alpha(1f).setDuration(200L).start()
        }
    }

    private fun hideRewardPopup() {
        if (!isRewardPopupVisible) return
        isRewardPopupVisible = false
        binding.rewardPopupOverlay.animate()
            .alpha(0f)
            .setDuration(180L)
            .withEndAction { binding.rewardPopupOverlay.visibility = View.GONE }
            .start()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isRewardPopupVisible) {
            if (event.action == KeyEvent.ACTION_DOWN &&
                (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE)
            ) {
                hideRewardPopup()
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (!isMenuVisible) {
                        showChannelMenu()
                        return true
                    }
                    resetMenuAutoHideTimer()
                }

                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_CHANNEL_UP,
                KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    if (!isMenuVisible) {
                        showChannelMenu()
                        return true
                    }
                    resetMenuAutoHideTimer()
                }

                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (isMenuVisible) {
                        if (currentCategory == ChannelCategory.WEISHI) {
                            switchMenuCategory(ChannelCategory.CCTV)
                        } else {
                            switchController.cancelPending()
                            hideChannelMenu()
                        }
                        return true
                    }
                }

                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (isMenuVisible) {
                        if (currentCategory == ChannelCategory.CCTV) {
                            switchMenuCategory(ChannelCategory.WEISHI)
                        }
                        return true
                    }
                }

                KeyEvent.KEYCODE_BACK -> {
                    if (isMenuVisible) {
                        switchController.cancelPending()
                        hideChannelMenu()
                        return true
                    }
                    if (switchController.pendingChannel != null) {
                        switchController.cancelPending()
                        return true
                    }
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastBackPressMs < 2000L) {
                        finish()
                    } else {
                        lastBackPressMs = now
                        Toast.makeText(this, R.string.exit_confirm, Toast.LENGTH_SHORT).show()
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    inner class YangshipinJsBridge {
        @JavascriptInterface
        fun onPlaybackReady() {
            mainHandler.post {
                revealVideoSurface()
                showOsd(switchController.currentChannel.displayTitle, "正在播放")
            }
        }

        @JavascriptInterface
        fun onChannelsSynced(json: String) {
            val syncedCctv = mutableListOf<TvChannel>()
            val syncedWeishi = mutableListOf<TvChannel>()
            try {
                val arr = JSONArray(json)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name").trim()
                    val cat = obj.optString("category").trim()
                    if (name.isEmpty()) continue
                    if (cat == "卫视") {
                        syncedWeishi.add(TvChannel(name, ChannelCategory.WEISHI))
                    } else {
                        syncedCctv.add(TvChannel(name, ChannelCategory.CCTV))
                    }
                }
            } catch (_: Throwable) {
                return
            }

            mainHandler.post {
                if (syncedCctv.size >= 5) {
                    cctvChannels = syncedCctv
                }
                if (syncedWeishi.size >= 3) {
                    weishiChannels = syncedWeishi
                }
                if (isMenuVisible) {
                    refreshCategoryUi()
                }
            }
        }

        @JavascriptInterface
        fun onSwitchResult(channelName: String, success: Boolean) {
            mainHandler.post {
                if (success) {
                    showOsd(channelName, "正在播放")
                } else {
                    showOsd(channelName, "未在当前页找到频道，正在重试")
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        binding.webView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.webView.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        switchController.release()
        binding.webView.apply {
            stopLoading()
            removeJavascriptInterface("YangshipinAndroid")
            destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val MENU_AUTO_HIDE_MS = 10_000L
        private const val OSD_AUTO_HIDE_MS = 3_000L
        private const val REWARD_POPUP_DELAY_MS = 15 * 60 * 1000L
    }
}
