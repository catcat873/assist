package com.ven.assists.simple

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.isVisible
import com.blankj.utilcode.util.AppUtils
import com.blankj.utilcode.util.BarUtils
import com.blankj.utilcode.util.LogUtils
import com.blankj.utilcode.util.PermissionUtils
import com.blankj.utilcode.util.PermissionUtils.SimpleCallback
import com.lxj.xpopup.XPopup
import com.ven.assists.AssistsCore
import com.ven.assists.service.AssistsService
import com.ven.assists.service.AssistsServiceListener
import com.ven.assists.simple.api.ConfigApiClient
import com.ven.assists.simple.databinding.ActivityMainBinding
import com.ven.assists.simple.overlays.OverlayAdvanced
import com.ven.assists.simple.overlays.OverlayBasic
import com.ven.assists.simple.overlays.OverlayDouyin
import com.ven.assists.simple.overlays.OverlayPro
import com.ven.assists.simple.overlays.OverlayStatusCard
import com.ven.assists.simple.overlays.OverlayWeCom
import com.ven.assists.simple.overlays.OverlayWeb
import com.ven.assists.utils.CoroutineWrapper
import kotlinx.coroutines.delay


class MainActivity : AppCompatActivity(), AssistsServiceListener {
    private companion object {
        const val PREFS_LICENSE = "license_prefs"
        const val PREFS_PRIVACY = "privacy_prefs"
        const val KEY_PRIVACY_AGREED = "privacy_agreed"
        const val KEY_CODE = "license_code"
        const val KEY_DEVICE_ID = "bound_device_id"
        const val KEY_REMAINING_DAYS = "remaining_days"
        val CODE_REGEX = Regex("^ymd[A-Za-z0-9]{12}$", RegexOption.IGNORE_CASE)
        const val LICENSE_SERVER_URL = "http://42.194.205.164:8000"
    }

    private var isActivityResumed = false
    private var hasValidLicense = false
    private var serverRemainingDays = 0
    private var forceActivationStep = true

    val viewBind: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater).apply {
            btnEnable.setOnClickListener {
                if (!hasValidLicense) {
                    return@setOnClickListener
                }
                if (!isNetworkAvailable()) {
                    showServiceError(getString(R.string.error_network))
                    return@setOnClickListener
                }
                showServiceError(null)
                AssistsCore.openAccessibilitySetting()
                startActivity(Intent(this@MainActivity, SettingGuideActivity::class.java))
            }
            layoutScreenTimeout.setOnClickListener {
                startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                })
            }
            btnActivate.setOnClickListener {
                activateLicense()
            }
            btnBasic.setOnClickListener {
                OverlayBasic.onClose = {
                    OverlayBasic.hide()
                }
                if (OverlayBasic.showed) {
                    OverlayBasic.hide()
                } else {
                    OverlayBasic.show()
                }
            }
            btnPro.setOnClickListener {
                OverlayPro.onClose = {
                    OverlayPro.hide()
                }
                if (OverlayPro.showed) {
                    OverlayPro.hide()
                } else {
                    OverlayPro.show()
                }
            }
            btnAdvanced.setOnClickListener {
                OverlayAdvanced.onClose = {
                    OverlayAdvanced.hide()
                }
                if (OverlayAdvanced.showed) {
                    OverlayAdvanced.hide()
                } else {
                    OverlayAdvanced.show()
                }
            }
            btnWeb.setOnClickListener {
                OverlayWeb.onClose = {
                    OverlayWeb.hide()
                }
                if (OverlayWeb.showed) {
                    OverlayWeb.hide()
                } else {

                    OverlayWeb.show()
                }
            }
            btnDouyin.setOnClickListener {
                OverlayDouyin.onClose = {
                    OverlayDouyin.hide()
                }
                if (OverlayDouyin.showed) {
                    OverlayDouyin.hide()
                } else {
                    OverlayDouyin.show()
                }
            }
            btnWecom.setOnClickListener {
                OverlayWeCom.onClose = {
                    OverlayWeCom.hide()
                }
                if (OverlayWeCom.showed) {
                    OverlayWeCom.hide()
                } else {
                    OverlayWeCom.show()
                }
            }
            btnTest.isVisible = AppUtils.isAppDebug()
            btnTest.setOnClickListener {
                OverlayStatusCard.onClose = {
                    OverlayStatusCard.hide()
                }
                if (OverlayStatusCard.showed) {
                    OverlayStatusCard.hide()
                } else {

                    OverlayStatusCard.show("")
                }
            }

            // 第三步仅保留抖音自动化按钮
            btnBasic.isVisible = false
            btnPro.isVisible = false
            btnAdvanced.isVisible = false
            btnWeb.isVisible = false
            btnTest.isVisible = false
        }
    }
    private val foregroundServiceIntent: Intent by lazy {
        Intent(this, ForegroundService::class.java)
    }
    private var disableNotificationView: View? = null


    private lateinit var drawingView: MultiTouchDrawingView

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        forceActivationStep = true
        populateSavedCode()
        checkServiceEnable()
        refreshLicenseUi()
        updateScreenTimeoutDisplay()
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
    }

    private fun checkServiceEnable() {
        if (!isActivityResumed) return
        if (!hasValidLicense) {
            stopService(foregroundServiceIntent)
            viewBind.btnEnable.isVisible = false
            viewBind.llOption.isVisible = false
            viewBind.layoutContent.gravity = android.view.Gravity.CENTER_HORIZONTAL
            return
        }
        if (AssistsCore.isAccessibilityServiceEnabled()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(foregroundServiceIntent)
            }
            // 第三步只显示按钮区
            viewBind.cardService.isVisible = false
            viewBind.cardServiceVersion.isVisible = false
            viewBind.btnEnable.isVisible = false
            viewBind.llOption.isVisible = true
            viewBind.layoutContent.gravity = android.view.Gravity.CENTER
            viewBind.layoutContent.setPadding(24, 0, 24, 24)
        } else {
            stopService(foregroundServiceIntent)
            // 服务未开启时仍显示第二步
            viewBind.cardService.isVisible = true
            viewBind.cardServiceVersion.isVisible = true
            viewBind.btnEnable.isVisible = true
            viewBind.llOption.isVisible = false
            viewBind.layoutContent.gravity = android.view.Gravity.CENTER_HORIZONTAL
            val dp = resources.displayMetrics.density
            viewBind.layoutContent.setPadding(
                (24 * dp).toInt(),
                (52 * dp).toInt(),
                (24 * dp).toInt(),
                (24 * dp).toInt()
            )
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        super.onAccessibilityEvent(event)
//        if (event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
//            LogUtils.d(event.text)
//        }
    }

    override fun onServiceConnected(service: AssistsService) {
        checkServiceEnable()
        if (AssistsCore.getPackageName() != AppUtils.getAppPackageName()) {
            CoroutineWrapper.launch { AssistsCore.launchApp(AppUtils.getAppPackageName()) }
        }
    }

    private fun onBackApp() {
        CoroutineWrapper.launch {
            while (AssistsCore.getPackageName() != packageName) {
                AssistsCore.back()
                delay(500)
            }
        }
    }

    override fun onUnbind() {
        checkServiceEnable()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BarUtils.setStatusBarLightMode(this, true)
        setContentView(viewBind.root)
        AssistsService.listeners.add(this)
        ensurePrivacyConsent()
        checkPermission()
        refreshLicenseUi()
    }

    private fun ensurePrivacyConsent() {
        val agreed = getSharedPreferences(PREFS_PRIVACY, MODE_PRIVATE)
            .getBoolean(KEY_PRIVACY_AGREED, false)
        if (agreed) {
            (application as? App)?.initUmengAfterPrivacyConsent()
            return
        }
        XPopup.Builder(this)
            .dismissOnBackPressed(false)
            .dismissOnTouchOutside(false)
            .asConfirm(
                "隐私提示",
                "为保障服务功能与统计分析，本应用会在您同意隐私政策后初始化第三方统计SDK。是否同意？",
                "不同意",
                "同意",
                {
                    getSharedPreferences(PREFS_PRIVACY, MODE_PRIVATE).edit()
                        .putBoolean(KEY_PRIVACY_AGREED, true)
                        .apply()
                    (application as? App)?.initUmengAfterPrivacyConsent()
                },
                {
                    finish()
                },
                false
            )
            .show()
    }

    private fun checkPermission() {
        val areNotificationsEnabled = NotificationManagerCompat.from(this).areNotificationsEnabled();
        if (!areNotificationsEnabled) {
            // 通知权限未开启，提示用户去设置
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionUtils.permission(Manifest.permission.POST_NOTIFICATIONS).callback(object : SimpleCallback {
                    override fun onGranted() {

                    }

                    override fun onDenied() {
                        showNotificationPermissionOpenDialog()
                    }
                }).request()
            } else {
                showNotificationPermissionOpenDialog()
            }
        }
    }

    private fun showNotificationPermissionOpenDialog() {
        XPopup.Builder(this).asConfirm("提示", "未开启通知权限，开启通知权限以获得完整测试相关通知提示") {
            val intent = Intent()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Android 8.0及以上版本，跳转到应用的通知设置页面
                intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                // Android 8.0以下版本，跳转到应用详情页面
                intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.setData(Uri.parse("package:" + getPackageName()))
            }
            startActivity(intent)
        }.show()

    }

    private fun activateLicense() {
        val code = viewBind.etActivationCode.text?.toString()?.trim().orEmpty()
        if (code.isEmpty() || !CODE_REGEX.matches(code)) {
            showActivationMessage(getString(R.string.error_code_invalid), false)
            return
        }
        if (!isNetworkAvailable()) {
            showActivationMessage(getString(R.string.error_network), false)
            return
        }
        val currentDeviceId = getBoundDeviceId()
        val prefs = getSharedPreferences(PREFS_LICENSE, MODE_PRIVATE)
        val boundDeviceId = prefs.getString(KEY_DEVICE_ID, null)
        if (!boundDeviceId.isNullOrEmpty() && boundDeviceId != currentDeviceId) {
            showActivationMessage(getString(R.string.error_device_mismatch), false)
            return
        }
        viewBind.btnActivate.isEnabled = false
        ConfigApiClient.setBaseUrl(LICENSE_SERVER_URL)
        CoroutineWrapper.launch {
            val result = ConfigApiClient.activateLicense(code, currentDeviceId)
            runOnUiThread {
                if (!result.success) {
                    showActivationMessage(result.message, false)
                    viewBind.btnActivate.isEnabled = true
                    return@runOnUiThread
                }
                prefs.edit()
                    .putString(KEY_CODE, code)
                    .putString(KEY_DEVICE_ID, currentDeviceId)
                    .putInt(KEY_REMAINING_DAYS, result.remainingDays)
                    .apply()
                serverRemainingDays = result.remainingDays
                showActivationMessage(getString(R.string.activation_success), true)
                CoroutineWrapper.launch {
                    delay(800)
                    runOnUiThread {
                        forceActivationStep = false
                        viewBind.btnActivate.isEnabled = true
                        refreshLicenseUi()
                        checkServiceEnable()
                    }
                }
            }
        }
    }

    private fun refreshLicenseUi() {
        if (forceActivationStep) {
            hasValidLicense = false
            viewBind.layoutBrandTopIcon.isVisible = true
            viewBind.tvBrandTopTitle.isVisible = true
            viewBind.cardActivation.isVisible = true
            viewBind.cardService.isVisible = false
            viewBind.cardServiceVersion.isVisible = false
            viewBind.llOption.isVisible = false
            viewBind.tvActivationHint.text = getString(R.string.activation_hint)
            showServiceError(null)
            return
        }

        val state = resolveLicenseState()
        hasValidLicense = state.type == LicenseStateType.VALID
        when (state.type) {
            LicenseStateType.NONE -> {
                viewBind.layoutBrandTopIcon.isVisible = true
                viewBind.tvBrandTopTitle.isVisible = true
                viewBind.cardActivation.isVisible = true
                viewBind.cardService.isVisible = false
                viewBind.cardServiceVersion.isVisible = false
                viewBind.llOption.isVisible = false
                viewBind.tvActivationHint.text = getString(R.string.activation_hint)
                showActivationMessage(null, false)
                showServiceError(null)
            }

            LicenseStateType.DEVICE_MISMATCH -> {
                viewBind.layoutBrandTopIcon.isVisible = true
                viewBind.tvBrandTopTitle.isVisible = true
                viewBind.cardActivation.isVisible = true
                viewBind.cardService.isVisible = false
                viewBind.cardServiceVersion.isVisible = false
                viewBind.llOption.isVisible = false
                viewBind.tvActivationHint.text = getString(R.string.activation_hint)
                showActivationMessage(getString(R.string.error_device_mismatch), false)
                showServiceError(null)
            }

            LicenseStateType.EXPIRED -> {
                clearLicense()
                viewBind.layoutBrandTopIcon.isVisible = true
                viewBind.tvBrandTopTitle.isVisible = true
                viewBind.cardActivation.isVisible = true
                viewBind.cardService.isVisible = false
                viewBind.cardServiceVersion.isVisible = false
                viewBind.llOption.isVisible = false
                viewBind.tvActivationHint.text = getString(R.string.activation_hint_expired)
                showActivationMessage(getString(R.string.error_code_invalid), false)
                showServiceError(null)
            }

            LicenseStateType.VALID -> {
                viewBind.layoutBrandTopIcon.isVisible = false
                viewBind.tvBrandTopTitle.isVisible = false
                viewBind.cardActivation.isVisible = false
                viewBind.cardService.isVisible = true
                viewBind.cardServiceVersion.isVisible = true
                viewBind.tvActivationStatus.text = getString(R.string.activation_status_bound)
                viewBind.tvRemainingDays.text = getString(R.string.activation_remaining_days, state.remainingDays)
                showActivationMessage(null, false)
                showServiceError(null)
            }
        }
    }

    private fun resolveLicenseState(): LicenseState {
        val prefs = getSharedPreferences(PREFS_LICENSE, MODE_PRIVATE)
        val code = prefs.getString(KEY_CODE, null)
        val boundDevice = prefs.getString(KEY_DEVICE_ID, null)
        if (code.isNullOrBlank() || boundDevice.isNullOrBlank()) {
            return LicenseState(LicenseStateType.NONE, 0)
        }
        if (boundDevice != getBoundDeviceId()) {
            return LicenseState(LicenseStateType.DEVICE_MISMATCH, 0)
        }
        val remainingDays = serverRemainingDays.coerceAtLeast(
            prefs.getInt(KEY_REMAINING_DAYS, 0)
        )
        if (remainingDays <= 0) {
            return LicenseState(LicenseStateType.EXPIRED, 0)
        }
        return LicenseState(LicenseStateType.VALID, remainingDays)
    }

    private fun clearLicense() {
        getSharedPreferences(PREFS_LICENSE, MODE_PRIVATE).edit().clear().apply()
        serverRemainingDays = 0
        forceActivationStep = true
    }

    private fun showActivationMessage(message: String?, isSuccess: Boolean) {
        viewBind.tvActivationError.isVisible = !message.isNullOrBlank()
        if (!message.isNullOrBlank()) {
            viewBind.tvActivationError.text = message
            if (isSuccess) {
                viewBind.tvActivationError.setBackgroundColor(Color.parseColor("#E9F8EF"))
                viewBind.tvActivationError.setTextColor(Color.parseColor("#1E8E3E"))
            } else {
                viewBind.tvActivationError.setBackgroundColor(Color.parseColor("#FFF2F2"))
                viewBind.tvActivationError.setTextColor(Color.parseColor("#D93025"))
            }
        }
    }

    private fun showServiceError(message: String?) {
        viewBind.tvServiceError.isVisible = !message.isNullOrBlank()
        if (!message.isNullOrBlank()) {
            viewBind.tvServiceError.text = message
        }
    }

    private fun getBoundDeviceId(): String {
        return Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun updateScreenTimeoutDisplay() {
        val timeoutMs = Settings.System.getInt(
            contentResolver,
            Settings.System.SCREEN_OFF_TIMEOUT,
            30_000
        )
        val text = when {
            timeoutMs >= Int.MAX_VALUE / 2 -> "永不息屏"
            timeoutMs >= 60_000 -> "${timeoutMs / 60_000} 分钟"
            else -> "${timeoutMs / 1_000} 秒"
        }
        viewBind.tvScreenTimeout.text = text
        // 息屏时间不足10分钟时标红提示，避免自动化运行中屏幕熄灭
        val warnColor = if (timeoutMs < 10 * 60_000) "#D93025" else "#0A7A70"
        viewBind.tvScreenTimeout.setTextColor(android.graphics.Color.parseColor(warnColor))
    }

    private fun populateSavedCode() {
        val savedCode = getSharedPreferences(PREFS_LICENSE, MODE_PRIVATE).getString(KEY_CODE, "").orEmpty()
        if (savedCode.isNotBlank()) {
            viewBind.etActivationCode.setText(savedCode)
            viewBind.etActivationCode.setSelection(savedCode.length)
        }
    }

    private enum class LicenseStateType {
        NONE,
        DEVICE_MISMATCH,
        EXPIRED,
        VALID
    }

    private data class LicenseState(
        val type: LicenseStateType,
        val remainingDays: Int
    )

    override fun onDestroy() {
        super.onDestroy()
        AssistsService.listeners.remove(this)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            moveTaskToBack(true)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()
        moveTaskToBack(true)
    }
}
