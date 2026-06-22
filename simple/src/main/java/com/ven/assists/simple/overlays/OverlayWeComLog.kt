package com.ven.assists.simple.overlays

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.blankj.utilcode.util.ScreenUtils
import com.ven.assists.service.AssistsService
import com.ven.assists.service.AssistsServiceListener
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.simple.databinding.WecomLogOverlayBinding
import com.ven.assists.utils.CoroutineWrapper
import com.ven.assists.window.AssistsWindowManager
import com.ven.assists.window.AssistsWindowWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@SuppressLint("StaticFieldLeak")
object OverlayWeComLog : AssistsServiceListener {

    private var runAutoScrollListJob: Job? = null
    private var logCollectJob: Job? = null

    // ── 触摸监听：手动触摸时暂停自动滚动，抬手后恢复 ────────────────────────
    @SuppressLint("ClickableViewAccessibility")
    private val scrollableTouchListener = View.OnTouchListener { _, event ->
        when (event.action) {
            MotionEvent.ACTION_MOVE -> {
                runAutoScrollListJob?.cancel()
                runAutoScrollListJob = null
            }
            MotionEvent.ACTION_UP -> runAutoScrollList()
        }
        false
    }

    // ── ViewBinding（懒加载，与 OverlayLog 保持相同模式）───────────────────
    @SuppressLint("ClickableViewAccessibility")
    var viewBinding: WecomLogOverlayBinding? = null
        private set
        get() {
            if (field == null) {
                field = WecomLogOverlayBinding.inflate(LayoutInflater.from(AssistsService.instance)).apply {
                    scrollView.isNestedScrollingEnabled = true
                    scrollView.setOnTouchListener(scrollableTouchListener)

                    btnClear.setOnClickListener {
                        CoroutineWrapper.launch { LogWrapper.clearLog() }
                    }
                    btnBack.setOnClickListener {
                        hide()
                        OverlayWeCom.show()
                    }
                }
            }
            return field
        }

    // ── Window wrapper（与 OverlayLog 保持相同尺寸）──────────────────────────
    var assistWindowWrapper: AssistsWindowWrapper? = null
        private set
        get() {
            viewBinding?.let {
                if (field == null) {
                    field = AssistsWindowWrapper(
                        it.root,
                        wmLayoutParams = AssistsWindowManager.createLayoutParams().apply {
                            width  = (ScreenUtils.getScreenWidth() * 0.8).toInt()
                            height = (ScreenUtils.getScreenHeight() * 0.5).toInt()
                        },
                        onClose = { hide() }
                    ).apply {
                        minWidth  = (ScreenUtils.getScreenWidth() * 0.6).toInt()
                        minHeight = (ScreenUtils.getScreenHeight() * 0.4).toInt()
                        initialCenter = true
                        viewBinding.tvTitle.text = "企业微信日志"
                    }
                }
            }
            return field
        }

    val showed: Boolean
        get() {
            assistWindowWrapper?.let {
                return AssistsWindowManager.isVisible(it.getView())
            } ?: return false
            return false
        }

    // ── 显示 / 隐藏 ──────────────────────────────────────────────────────────

    fun show() {
        if (!AssistsService.listeners.contains(this)) {
            AssistsService.listeners.add(this)
        }
        if (!AssistsWindowManager.contains(assistWindowWrapper?.getView())) {
            AssistsWindowManager.add(assistWindowWrapper)
            initLogCollect()
            runAutoScrollList(delay = 0)
        }
    }

    fun hide() {
        AssistsWindowManager.removeView(assistWindowWrapper?.getView())
        logCollectJob?.cancel()
        logCollectJob = null
        runAutoScrollListJob?.cancel()
        runAutoScrollListJob = null
    }

    // ── 日志收集（订阅 LogWrapper.logAppendValue Flow，与 OverlayLog 完全一致）─
    private fun initLogCollect() {
        logCollectJob?.cancel()
        logCollectJob = CoroutineWrapper.launch {
            withContext(Dispatchers.Main) {
                viewBinding?.tvLog?.text = LogWrapper.logCache
            }
            LogWrapper.logAppendValue.collect {
                withContext(Dispatchers.Main) {
                    viewBinding?.tvLog?.text = LogWrapper.logCache
                }
            }
        }
    }

    // ── 自动滚动到底部（与 OverlayLog 完全一致：每 250ms 滚一次）────────────
    private fun runAutoScrollList(delay: Long = 5000) {
        runAutoScrollListJob?.cancel()
        runAutoScrollListJob = CoroutineWrapper.launch {
            delay(delay)
            while (true) {
                withContext(Dispatchers.Main) {
                    viewBinding?.scrollView?.smoothScrollBy(
                        0,
                        viewBinding?.scrollView?.getChildAt(0)?.height ?: 0
                    )
                }
                delay(250)
            }
        }
    }

    // ── 生命周期 ──────────────────────────────────────────────────────────────

    /**
     * 进入/退出透明穿透模式。
     * transparent=true：alpha→0、窗口不可触摸，让底层 App 的 UI 和 gestureClick 不受遮挡。
     * transparent=false：恢复正常显示与交互。
     */
    fun setTransparent(transparent: Boolean) {
        CoroutineWrapper.launch {
            withContext(Dispatchers.Main) {
                viewBinding?.root?.alpha = if (transparent) 0f else 1f
                val view = assistWindowWrapper?.getView() ?: return@withContext
                val params = view.layoutParams as? WindowManager.LayoutParams ?: return@withContext
                if (transparent) {
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                @Suppress("DEPRECATION")
                (AssistsService.instance?.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                    ?.updateViewLayout(view, params)
            }
        }
    }

    override fun onUnbind() {
        viewBinding = null
        assistWindowWrapper = null
        logCollectJob?.cancel()
        logCollectJob = null
        runAutoScrollListJob?.cancel()
        runAutoScrollListJob = null
    }
}
