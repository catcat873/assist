package com.ven.assists.simple.overlays

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.blankj.utilcode.util.ScreenUtils
import com.ven.assists.service.AssistsService
import com.ven.assists.service.AssistsServiceListener
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.simple.config.ConfigManager
import com.ven.assists.simple.step.DouyinCommentFlowV2
import com.ven.assists.simple.step.DouyinFlowV2
import com.ven.assists.simple.step.DouyinStepTag
import com.ven.assists.stepper.StepManager
import com.ven.assists.stepper2.Step as Step2
import com.ven.assists.utils.CoroutineWrapper
import com.ven.assists.window.AssistsWindowManager
import com.ven.assists.window.AssistsWindowManager.overlayToast
import com.ven.assists.window.AssistsWindowWrapper

/**
 * 抖音自动化流程 Overlay 入口
 */
object OverlayDouyin : AssistsServiceListener {

    private const val PREFS_CONFIG = "douyin_config_prefs"
    private const val KEY_ACTIVATION_CODE = "backend_activation_code"

    @SuppressLint("StaticFieldLeak")
    var rootView: View? = null
        private set

    var onClose: ((parent: View) -> Unit)? = null

    var showed = false
        private set
        get() {
            return rootView?.let {
                AssistsWindowManager.isVisible(it)
            } ?: false
        }

    var assistWindowWrapper: AssistsWindowWrapper? = null
        private set
        get() {
            rootView?.let {
                if (field == null) {
                    val inputableParams = WindowManager.LayoutParams().apply {
                        flags = (WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                                or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                        height = ScreenUtils.getScreenHeight()
                        width = ScreenUtils.getScreenWidth()
                        gravity = Gravity.START or Gravity.TOP
                        format = PixelFormat.RGBA_8888
                        type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                        dimAmount = 0.0f
                        alpha = 1f
                    }
                    field = AssistsWindowWrapper(
                        it,
                        wmLayoutParams = inputableParams,
                        onClose = this.onClose
                    ).apply {
                        minWidth = (ScreenUtils.getScreenWidth() * 0.5).toInt()
                        minHeight = (ScreenUtils.getScreenHeight() * 0.4).toInt()
                        initialCenter = true
                    }
                }
            }
            return field
        }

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

    private fun createView() {
        if (rootView != null) return

        val context = AssistsService.instance ?: return
        val prefs = context.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)

        rootView = LayoutInflater.from(context).inflate(
            com.ven.assists.simple.R.layout.douyin_overlay,
            null
        ).apply {
            // 绑定码状态显示
            val tvStatus = findViewById<TextView>(com.ven.assists.simple.R.id.tv_code_status)
            val savedCode = prefs.getString(KEY_ACTIVATION_CODE, "") ?: ""
            updateCodeStatus(tvStatus, savedCode)
            if (savedCode.isNotEmpty()) ConfigManager.setActivationCode(savedCode)

            // 设置绑定码按钮 → 弹 AlertDialog
            findViewById<Button>(com.ven.assists.simple.R.id.btn_set_code).setOnClickListener {
                showActivationCodeDialog(context, prefs, tvStatus)
            }

            // 启动私信自动化
            findViewById<Button>(com.ven.assists.simple.R.id.btn_start_flow).setOnClickListener {
                if (!ensureActivationCode(prefs)) return@setOnClickListener
                LogWrapper.logAppend("========== 用户点击启动私信自动化 ==========")
                startDouyinFlow()
                hide()
                OverlayLog.currentFlowType = OverlayLog.FlowType.DM
                OverlayLog.show()
                // 进入私信模式：日志窗口 FLAG_NOT_TOUCHABLE（穿透到抖音），显示独立停止控制窗口
                OverlayLog.enterDmMode()
            }

            // 停止流程
            findViewById<Button>(com.ven.assists.simple.R.id.btn_stop_flow).setOnClickListener {
                stopDouyinFlow()
            }

            // 启动评论自动化
            findViewById<Button>(com.ven.assists.simple.R.id.btn_start_comment_flow).setOnClickListener {
                if (!ensureActivationCode(prefs)) return@setOnClickListener
                LogWrapper.logAppend("========== 用户点击启动评论自动化 ==========")
                startDouyinCommentFlow()
                hide()
                OverlayLog.currentFlowType = OverlayLog.FlowType.COMMENT
                OverlayLog.show()
                // 进入评论模式：日志窗口设为 FLAG_NOT_TOUCHABLE（穿透到抖音），
                // 同时弹出独立的「停止/清除」控制按钮窗口（始终可点击）
                OverlayLog.enterCommentMode()
            }

            // 停止评论流程
            findViewById<Button>(com.ven.assists.simple.R.id.btn_stop_comment_flow).setOnClickListener {
                stopDouyinFlow()
            }

            // 查看日志
            findViewById<Button>(com.ven.assists.simple.R.id.btn_view_log).setOnClickListener {
                OverlayLog.show()
            }
        }
    }

    private fun updateCodeStatus(tv: TextView, code: String) {
        if (code.isEmpty()) {
            tv.text = "绑定码：未设置"
            tv.setTextColor(android.graphics.Color.parseColor("#CC0000"))
        } else {
            val masked = code.take(8) + "****"
            tv.text = "绑定码：$masked"
            tv.setTextColor(android.graphics.Color.parseColor("#007700"))
        }
    }

    private fun showActivationCodeDialog(
        context: Context,
        prefs: android.content.SharedPreferences,
        tvStatus: TextView
    ) {
        val et = EditText(context).apply {
            hint = "粘贴后台右上角复制的绑定码"
            setText(prefs.getString(KEY_ACTIVATION_CODE, ""))
            setPadding(40, 24, 40, 24)
            setSingleLine(true)
        }

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setTitle("设置配置后台绑定码")
            .setMessage("在网页后台登录后，点击右上角用户名旁的复制图标获取绑定码")
            .setView(et)
            .setPositiveButton("保存") { _, _ ->
                val code = et.text.toString().trim()
                prefs.edit().putString(KEY_ACTIVATION_CODE, code).apply()
                ConfigManager.setActivationCode(code)
                updateCodeStatus(tvStatus, code)
                Toast.makeText(context, if (code.isEmpty()) "已清除绑定码" else "绑定码已保存", Toast.LENGTH_SHORT).show()
                LogWrapper.logAppend("配置后台绑定码已${if (code.isEmpty()) "清除" else "保存"}")
            }
            .setNegativeButton("取消", null)
            .create()

        // Accessibility Overlay 环境下必须设置窗口类型
        dialog.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        dialog.show()
    }

    /** 检查绑定码是否已设置，若未设置则提示用户并返回 false */
    private fun ensureActivationCode(prefs: android.content.SharedPreferences): Boolean {
        val code = prefs.getString(KEY_ACTIVATION_CODE, "")?.trim() ?: ""
        return if (code.isEmpty()) {
            val ctx = AssistsService.instance
            Toast.makeText(ctx, "请先输入并保存配置后台绑定码", Toast.LENGTH_LONG).show()
            LogWrapper.logAppend("❌ 未设置配置后台绑定码，请先填写后点击保存")
            false
        } else {
            ConfigManager.setActivationCode(code)
            true
        }
    }

    private fun startDouyinFlow() {
        CoroutineWrapper.launch {
            try {
                LogWrapper.logAppend("========== 开始启动抖音自动化流程 ==========")
                LogWrapper.logAppend("微信号将从配置后台读取，请先在后台完成配置")
                StepManager.register(DouyinFlowV2::class.java.name)
                StepManager.execute(DouyinFlowV2::class.java, DouyinStepTag.INIT_CONFIG, begin = true)
                "流程已启动，请切换到抖音 App".overlayToast()
            } catch (e: Exception) {
                LogWrapper.logAppend("❌ 启动流程出错: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private fun startDouyinCommentFlow() {
        CoroutineWrapper.launch {
            try {
                LogWrapper.logAppend("========== 开始启动抖音评论自动化流程 ==========")
                StepManager.register(DouyinCommentFlowV2::class.java.name)
                StepManager.execute(DouyinCommentFlowV2::class.java, DouyinStepTag.INIT_CONFIG, begin = true)
                "评论自动化流程已启动，请切换到抖音 App".overlayToast()
            } catch (e: Exception) {
                LogWrapper.logAppend("❌ 启动评论流程出错: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private fun stopDouyinFlow() {
        Step2.stop()
        LogWrapper.logAppend("========== 流程已停止 ==========")
        "流程已停止".overlayToast()
    }

    override fun onUnbind() {
        rootView = null
        assistWindowWrapper = null
    }
}
