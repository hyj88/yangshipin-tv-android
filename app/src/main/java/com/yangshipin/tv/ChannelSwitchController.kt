package com.yangshipin.tv

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * 选台切换控制器：
 * - 上下选中其他频道后若不按确定键，开启 30 秒倒计时，倒计时结束自动切换；期间继续上下选台会重置为新频道的 30 秒倒计时。
 * - 按确定键则取消倒计时并立即切换。
 * - 焦点回到当前正在播放的频道或按返回键取消选台时，自动取消待切换倒计时。
 */
class ChannelSwitchController(
    private val autoSwitchDelayMs: Long = AUTO_SWITCH_DELAY_MS,
    private val onExecuteSwitch: (TvChannel) -> Unit,
    private val onCountdownTick: (pendingChannel: TvChannel, remainingSeconds: Int) -> Unit,
    private val onCountdownCleared: () -> Unit
) {
    companion object {
        const val AUTO_SWITCH_DELAY_MS = 30_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var scheduledSwitchAtMs: Long = 0L

    var currentChannel: TvChannel = DefaultChannels.DEFAULT_CHANNEL
        private set

    var pendingChannel: TvChannel? = null
        private set

    private val tickRunnable = object : Runnable {
        override fun run() {
            val target = pendingChannel ?: return
            val now = SystemClock.elapsedRealtime()
            val remainingMs = scheduledSwitchAtMs - now
            if (remainingMs <= 0L) {
                pendingChannel = null
                onCountdownCleared()
                executeNow(target)
            } else {
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                onCountdownTick(target, remainingSec)
                handler.postDelayed(this, 500L)
            }
        }
    }

    /**
     * 遥控器上下聚焦到某个频道时调用：若与当前播放频道不同，则开始（或重置）30 秒自动换台倒计时。
     */
    fun scheduleAutoSwitch(target: TvChannel) {
        if (isSameChannel(target, currentChannel)) {
            cancelPending()
            return
        }
        val alreadyTargetingSame = pendingChannel?.let { isSameChannel(it, target) } == true
        if (alreadyTargetingSame) return

        pendingChannel = target
        scheduledSwitchAtMs = SystemClock.elapsedRealtime() + autoSwitchDelayMs

        handler.removeCallbacks(tickRunnable)
        val initialSec = ((autoSwitchDelayMs + 999L) / 1000L).toInt()
        onCountdownTick(target, initialSec)
        handler.postDelayed(tickRunnable, 500L)
    }

    /**
     * 按确定键时调用：立即切换频道并清除任何待切换倒计时。
     */
    fun switchImmediately(target: TvChannel) {
        cancelPending()
        if (isSameChannel(target, currentChannel)) {
            return
        }
        executeNow(target)
    }

    private fun executeNow(target: TvChannel) {
        currentChannel = target
        onExecuteSwitch(target)
    }

    fun cancelPending() {
        val hadPending = pendingChannel != null
        pendingChannel = null
        handler.removeCallbacks(tickRunnable)
        if (hadPending) {
            onCountdownCleared()
        }
    }

    private fun isSameChannel(a: TvChannel, b: TvChannel): Boolean {
        return a.name.equals(b.name, ignoreCase = true) && a.category == b.category
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
    }
}
