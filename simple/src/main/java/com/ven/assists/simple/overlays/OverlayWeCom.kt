package com.ven.assists.simple.overlays

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ven.assists.service.AssistsService
import com.ven.assists.service.AssistsServiceListener
import com.ven.assists.simple.R
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.simple.step.WeComClearCacheFlow
import com.ven.assists.simple.step.WeComStepTag
import com.ven.assists.stepper.StepManager
import com.ven.assists.utils.CoroutineWrapper
import com.ven.assists.window.AssistsWindowManager
import com.ven.assists.window.AssistsWindowWrapper

@SuppressLint("StaticFieldLeak")
object OverlayWeCom : AssistsServiceListener {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: View? = null
    private var assistWindowWrapper: AssistsWindowWrapper? = null

    private var btnClean: Button? = null
    private var layoutResult: LinearLayout? = null
    private var tvCacheBefore: TextView? = null
    private var tvCacheAfter: TextView? = null
    private var tvResourceBefore: TextView? = null
    private var tvResourceAfter: TextView? = null

    var onClose: ((parent: View) -> Unit)? = null

    val showed: Boolean get() = rootView?.let { AssistsWindowManager.isVisible(it) } ?: false

    // ── 显示 / 隐藏 ──────────────────────────────────────────────────────────

    fun show() {
        if (!AssistsService.listeners.contains(this)) {
            AssistsService.listeners.add(this)
        }
        createView()
        AssistsWindowManager.add(assistWindowWrapper)
    }

    fun hide() {
        AssistsWindowManager.removeView(assistWindowWrapper?.getView())
    }

    // ── 创建视图 ──────────────────────────────────────────────────────────────

    private fun createView() {
        if (rootView != null) return
        val context = AssistsService.instance ?: return

        rootView = LayoutInflater.from(context).inflate(R.layout.wecom_overlay, null).also { root ->
            btnClean         = root.findViewById(R.id.btn_wecom_clean)
            layoutResult     = root.findViewById(R.id.layout_result)
            tvCacheBefore    = root.findViewById(R.id.tv_cache_before)
            tvCacheAfter     = root.findViewById(R.id.tv_cache_after)
            tvResourceBefore = root.findViewById(R.id.tv_resource_before)
            tvResourceAfter  = root.findViewById(R.id.tv_resource_after)

            btnClean?.setOnClickListener {
                startCleanFlow()
            }
        }

        assistWindowWrapper = AssistsWindowWrapper(
            rootView!!,
            onClose = { v -> onClose?.invoke(v) ?: hide() }
        ).apply {
            viewBinding.tvTitle.text = "企业微信"
            initialCenter = true
        }
    }

    // ── 流程控制 ──────────────────────────────────────────────────────────────

    private fun startCleanFlow() {
        mainHandler.post {
            layoutResult?.visibility = View.GONE
            btnClean?.isEnabled = false
        }

        // 隐藏控制面板，打开日志悬浮窗
        hide()
        OverlayWeComLog.show()
        LogWrapper.logAppend("========== 开始企业微信清理缓存流程 ==========")

        CoroutineWrapper.launch {
            try {
                LogWrapper.logAppend("========== 开始企业微信清理缓存流程 ==========")
                StepManager.register(WeComClearCacheFlow::class.java.name)
                StepManager.execute(WeComClearCacheFlow::class.java, WeComStepTag.LAUNCH_WECOM, begin = true)
            } catch (e: Exception) {
                val errMsg = "❌ 流程出错：${e.message}"
                LogWrapper.logAppend(errMsg)
                mainHandler.post { btnClean?.isEnabled = true }
            }
        }
    }

    // ── 流程回调（由 WeComClearCacheFlow 调用）────────────────────────────────

    /** 更新日志（写入全局 LogWrapper，日志悬浮窗通过 Flow 自动刷新） */
    fun updateStatus(msg: String) {
        LogWrapper.logAppend(msg)
    }

    /** 显示清理前后对比结果，切回控制面板展示 */
    fun showResult(
        cacheBefore: String,
        cacheAfter: String,
        resourceBefore: String,
        resourceAfter: String
    ) {
        mainHandler.post {
            tvCacheBefore?.text    = cacheBefore
            tvCacheAfter?.text     = cacheAfter
            tvResourceBefore?.text = resourceBefore
            tvResourceAfter?.text  = resourceAfter
            layoutResult?.visibility = View.VISIBLE
        }
    }

    /** 流程自然结束时调用：恢复按钮可点击，提示用户 */
    fun onFlowFinished() {
        mainHandler.post {
            btnClean?.isEnabled = true
        }
        LogWrapper.logAppend("━━━━━━ 流程已完成，点击「返回面板」查看结果 ━━━━━━")
    }

    // ── 生命周期 ──────────────────────────────────────────────────────────────

    override fun onUnbind() {
        rootView = null
        assistWindowWrapper = null
        btnClean = null
        layoutResult = null
        tvCacheBefore = null
        tvCacheAfter = null
        tvResourceBefore = null
        tvResourceAfter = null
    }
}
