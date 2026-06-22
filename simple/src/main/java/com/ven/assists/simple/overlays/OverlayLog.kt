package com.ven.assists.simple.overlays

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import com.blankj.utilcode.util.ScreenUtils
import com.blankj.utilcode.util.SizeUtils
import com.ven.assists.service.AssistsService
import com.ven.assists.service.AssistsServiceListener
import com.ven.assists.window.AssistsWindowManager
import com.ven.assists.window.AssistsWindowWrapper
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.simple.databinding.LogOverlayBinding
import com.ven.assists.simple.step.DouyinCommentFlowV2
import com.ven.assists.simple.step.DouyinFlowV2
import com.ven.assists.simple.step.DouyinStepTag
import com.ven.assists.stepper.StepManager
import com.ven.assists.utils.CoroutineWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@SuppressLint("StaticFieldLeak")
object OverlayLog : AssistsServiceListener {

    enum class FlowType { DM, COMMENT }
    var currentFlowType: FlowType = FlowType.DM

    var runAutoScrollListJob: Job? = null
    private var logCollectJob: Job? = null
    private val mainHandler = Handler(Looper.getMainLooper())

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

    @SuppressLint("ClickableViewAccessibility")
    private val nonScrollableTouchListener = View.OnTouchListener { _, _ -> true }

    var isLogScrollable = true
        set(value) {
            field = value
            applyScrollState(value)
        }

    private fun applyScrollState(scrollable: Boolean) {
        mainHandler.post {
            viewBinding?.scrollView?.apply {
                isNestedScrollingEnabled = scrollable
                setOnTouchListener(if (scrollable) scrollableTouchListener else nonScrollableTouchListener)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 私信自动化：独立控制按钮窗口
    // 日志窗口运行时设为 FLAG_NOT_TOUCHABLE（穿透到抖音），通过独立小窗口提供停止控制。
    // ─────────────────────────────────────────────────────────────────────────
    private var dmControlsWrapper: AssistsWindowWrapper? = null

    private fun createDmControlsWrapper(): AssistsWindowWrapper? {
        val context = AssistsService.instance ?: return null
        val padPx = SizeUtils.dp2px(4f)
        val buttonsView = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(padPx, 0, padPx, padPx)
            addView(Button(context).apply {
                text = "停止"
                textSize = 12f
                setOnClickListener {
                    exitDmMode()
                    LogWrapper.logAppend("========== 私信自动化已停止，日志可手动滑动，点击开始重新运行 ==========")
                }
            })
        }
        return AssistsWindowWrapper(
            buttonsView,
            wmLayoutParams = AssistsWindowManager.createLayoutParams().apply {
                width = android.view.WindowManager.LayoutParams.WRAP_CONTENT
                height = android.view.WindowManager.LayoutParams.WRAP_CONTENT
            },
            onClose = {
                dmControlsWrapper = null
                isTouchable = true
                isLogScrollable = true
            }
        ).apply {
            showOption = false
            initialCenter = false
            viewBinding.tvTitle.text = "私信控制"
        }
    }

    /** 进入私信自动化模式：日志窗口 FLAG_NOT_TOUCHABLE（穿透到抖音），显示独立停止控制窗口 */
    fun enterDmMode() {
        isTouchable = false
        isLogScrollable = false
        if (dmControlsWrapper == null) {
            dmControlsWrapper = createDmControlsWrapper()
        }
        if (!AssistsWindowManager.contains(dmControlsWrapper?.getView())) {
            AssistsWindowManager.add(dmControlsWrapper, isTouchable = true)
        }
    }

    /**
     * 用户点「停止」退出私信自动化：
     * 通知流程停止，3.5 秒后（覆盖流程内最长 Thread.sleep(3000)）检查断点。
     * 若流程内部检查点已经设置了 resumeStepTag（如发完私信的 3 秒窗口期），则使用它；
     * 否则兜底设置为 FIND_POSTS（继续在搜索结果页找下一个视频），避免从头重新开始。
     */
    fun exitDmMode() {
        StepManager.isStop = true
        dmControlsWrapper?.let { AssistsWindowManager.removeWindow(it.getView()) }
        dmControlsWrapper = null
        CoroutineWrapper.launch {
            delay(3500)
            if (DouyinFlowV2.resumeStepTag == null) {
                DouyinFlowV2.resumeStepTag = DouyinStepTag.FIND_POSTS
            }
            withContext(Dispatchers.Main) {
                isTouchable = true
                isLogScrollable = true
            }
        }
    }

    /**
     * 私信流程自然结束时调用（DM 上限、FINISH 步骤）：
     * 隐藏控制窗口、恢复日志窗口可触摸，不设 isStop（流程已自然结束）。
     * 同时清除 resumeStepTag，避免下次"开始"误用旧断点。
     */
    fun hideDmControls() {
        DouyinFlowV2.resumeStepTag = null
        dmControlsWrapper?.let { AssistsWindowManager.removeWindow(it.getView()) }
        dmControlsWrapper = null
        mainHandler.post {
            isTouchable = true
            isLogScrollable = true
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 评论自动化：独立控制按钮窗口
    // ─────────────────────────────────────────────────────────────────────────
    private var commentControlsWrapper: AssistsWindowWrapper? = null

    private fun createCommentControlsWrapper(): AssistsWindowWrapper? {
        val context = AssistsService.instance ?: return null
        val padPx = SizeUtils.dp2px(4f)
        val buttonsView = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(padPx, 0, padPx, padPx)
            addView(Button(context).apply {
                text = "停止"
                textSize = 12f
                setOnClickListener {
                    exitCommentMode()
                    LogWrapper.logAppend("========== 评论自动化已停止，日志可手动滑动，点击开始重新运行 ==========")
                }
            })
        }
        return AssistsWindowWrapper(
            buttonsView,
            wmLayoutParams = AssistsWindowManager.createLayoutParams().apply {
                width = android.view.WindowManager.LayoutParams.WRAP_CONTENT
                height = android.view.WindowManager.LayoutParams.WRAP_CONTENT
            },
            onClose = {
                commentControlsWrapper = null
                isTouchable = true
                isLogScrollable = true
            }
        ).apply {
            showOption = false
            initialCenter = false
            viewBinding.tvTitle.text = "评论控制"
        }
    }

    /** 进入评论自动化模式：日志窗口 FLAG_NOT_TOUCHABLE（穿透到抖音），显示独立停止控制窗口 */
    fun enterCommentMode() {
        isTouchable = false
        isLogScrollable = false
        if (commentControlsWrapper == null) {
            commentControlsWrapper = createCommentControlsWrapper()
        }
        if (!AssistsWindowManager.contains(commentControlsWrapper?.getView())) {
            AssistsWindowManager.add(commentControlsWrapper, isTouchable = true)
        }
    }

    /**
     * 用户点「停止」退出评论自动化：
     * 通知流程停止，2 秒后检查断点。
     * 若流程内部检查点已经设置了 resumeStepTag，则使用它；
     * 否则兜底设置为 FIND_COMMENT_TARGETS（继续在当前视频评论区找下一个评论目标），
     * 该步骤内部会自动处理「不在评论面板」的各种状态。
     */
    fun exitCommentMode() {
        StepManager.isStop = true
        commentControlsWrapper?.let { AssistsWindowManager.removeWindow(it.getView()) }
        commentControlsWrapper = null
        CoroutineWrapper.launch {
            delay(2000)
            if (DouyinCommentFlowV2.resumeStepTag == null) {
                DouyinCommentFlowV2.resumeStepTag = DouyinStepTag.FIND_COMMENT_TARGETS
            }
            withContext(Dispatchers.Main) {
                isTouchable = true
                isLogScrollable = true
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 主日志窗口
    // ─────────────────────────────────────────────────────────────────────────

    private var viewBinding: LogOverlayBinding? = null
        @SuppressLint("ClickableViewAccessibility")
        get() {
            if (field == null) {
                field = LogOverlayBinding.inflate(LayoutInflater.from(AssistsService.instance)).apply {
                    scrollView.isNestedScrollingEnabled = false
                    scrollView.setOnTouchListener(nonScrollableTouchListener)

                    btnStart.setOnClickListener {
                        StepManager.isStop = false
                        when (currentFlowType) {
                            FlowType.COMMENT -> {
                                enterCommentMode()
                                StepManager.register(DouyinCommentFlowV2::class.java.name)
                                val resumeTag = DouyinCommentFlowV2.resumeStepTag
                                if (resumeTag != null) {
                                    DouyinCommentFlowV2.resumeStepTag = null
                                    StepManager.execute(DouyinCommentFlowV2::class.java, resumeTag, begin = true)
                                    LogWrapper.logAppend("▶️ 从上次断点继续运行评论自动化")
                                } else {
                                    StepManager.execute(DouyinCommentFlowV2::class.java, DouyinStepTag.INIT_CONFIG, begin = true)
                                    LogWrapper.logAppend("========== 从日志窗口重新启动评论自动化 ==========")
                                }
                            }
                            FlowType.DM -> {
                                enterDmMode()
                                StepManager.register(DouyinFlowV2::class.java.name)
                                val resumeTag = DouyinFlowV2.resumeStepTag
                                if (resumeTag != null) {
                                    DouyinFlowV2.resumeStepTag = null
                                    StepManager.execute(DouyinFlowV2::class.java, resumeTag, begin = true)
                                    LogWrapper.logAppend("▶️ 从上次断点继续运行私信自动化")
                                } else {
                                    StepManager.execute(DouyinFlowV2::class.java, DouyinStepTag.INIT_CONFIG, begin = true)
                                    LogWrapper.logAppend("========== 从日志窗口重新启动私信自动化 ==========")
                                }
                            }
                        }
                    }
                    btnClean.setOnClickListener {
                        CoroutineWrapper.launch { LogWrapper.clearLog() }
                    }
                    btnStop.setOnClickListener {
                        // 紧急停止：两种自动化运行时窗口均为 FLAG_NOT_TOUCHABLE，此按钮在停止后才可见
                        StepManager.isStop = true
                        isTouchable = true
                        isLogScrollable = true
                        LogWrapper.logAppend("========== 已停止，日志可手动滑动，点击开始重新运行 ==========")
                    }
                }
            }
            return field
        }

    var isTouchable = true
        set(value) {
            field = value
            assistWindowWrapper?.let { wrapper ->
                val params = wrapper.wmlp
                if (value) {
                    params.flags = params.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                } else {
                    params.flags = params.flags or android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                }
                CoroutineWrapper.launch {
                    AssistsWindowManager.updateViewLayout(wrapper.getView(), params)
                }
            }
        }

    var onClose: ((parent: View) -> Unit)? = null

    var showed = false
        private set
        get() {
            field = assistWindowWrapper?.let {
                return AssistsWindowManager.isVisible(it.getView())
            } ?: return false
            return field
        }

    var assistWindowWrapper: AssistsWindowWrapper? = null
        private set
        get() {
            viewBinding?.let {
                if (field == null) {
                    field = AssistsWindowWrapper(it.root, wmLayoutParams = AssistsWindowManager.createLayoutParams().apply {
                        width = (ScreenUtils.getScreenWidth() * 0.8).toInt()
                        height = (ScreenUtils.getScreenHeight() * 0.5).toInt()
                    }, onClose = {
                        hide()
                        onClose?.invoke(it)
                    }).apply {
                        minWidth = (ScreenUtils.getScreenWidth() * 0.6).toInt()
                        minHeight = (ScreenUtils.getScreenHeight() * 0.4).toInt()
                        initialCenter = true
                        viewBinding.tvTitle.text = "日志"
                    }
                }
            }
            return field
        }

    fun show() {
        if (!AssistsService.listeners.contains(this)) {
            AssistsService.listeners.add(this)
        }
        if (!AssistsWindowManager.contains(assistWindowWrapper?.getView())) {
            AssistsWindowManager.add(assistWindowWrapper)
            initLogCollect()
            runAutoScrollList(delay = 0)
        }
        applyScrollState(isLogScrollable)
    }

    fun hide() {
        AssistsWindowManager.removeView(assistWindowWrapper?.getView())
        dmControlsWrapper?.let { AssistsWindowManager.removeWindow(it.getView()) }
        dmControlsWrapper = null
        commentControlsWrapper?.let { AssistsWindowManager.removeWindow(it.getView()) }
        commentControlsWrapper = null
        logCollectJob?.cancel()
        logCollectJob = null
        runAutoScrollListJob?.cancel()
        runAutoScrollListJob = null
    }

    override fun onUnbind() {
        viewBinding = null
        assistWindowWrapper = null
        dmControlsWrapper = null
        commentControlsWrapper = null
        logCollectJob?.cancel()
        logCollectJob = null
        runAutoScrollListJob?.cancel()
        runAutoScrollListJob = null
    }

    private fun runAutoScrollList(delay: Long = 5000) {
        runAutoScrollListJob?.cancel()
        runAutoScrollListJob = CoroutineWrapper.launch {
            delay(delay)
            while (true) {
                withContext(Dispatchers.Main) {
                    viewBinding?.scrollView?.smoothScrollBy(0, viewBinding?.scrollView?.getChildAt(0)?.height ?: 0)
                }
                delay(250)
            }
        }
    }

    private fun initLogCollect() {
        logCollectJob?.cancel()
        logCollectJob = CoroutineWrapper.launch {
            withContext(Dispatchers.Main) {
                viewBinding?.apply {
                    tvLog.text = LogWrapper.logCache
                    tvLength.text = "${tvLog.length()}"
                }
            }
            LogWrapper.logAppendValue.collect {
                withContext(Dispatchers.Main) {
                    viewBinding?.apply {
                        tvLog.text = LogWrapper.logCache
                        tvLength.text = "${tvLog.length()}"
                    }
                }
            }
        }
    }
}
