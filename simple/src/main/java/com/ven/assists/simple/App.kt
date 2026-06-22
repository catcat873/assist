package com.ven.assists.simple

import android.app.Application
import com.blankj.utilcode.util.Utils
import com.umeng.commonsdk.UMConfigure
import com.ven.assists.stepper.StepManager

class App : Application() {

    companion object {
        const val TARGET_PACKAGE_NAME = "com.tencent.mm"
        private const val UMENG_APP_KEY = "69e1ff5e9a7f376488c52830"
        private const val UMENG_CHANNEL = "official"
    }

    @Volatile
    private var umengInited = false

    override fun onCreate() {
        super.onCreate()
        Utils.init(this)
        preInitUmeng()
        //设置全局步骤默认间隔时长
        StepManager.DEFAULT_STEP_DELAY = 1000L
    }

    private fun preInitUmeng() {
        UMConfigure.preInit(this, UMENG_APP_KEY, UMENG_CHANNEL)
    }

    /**
     * 在用户同意隐私协议后调用（幂等）。
     */
    fun initUmengAfterPrivacyConsent() {
        if (umengInited) return
        synchronized(this) {
            if (umengInited) return
            UMConfigure.init(this, UMENG_APP_KEY, UMENG_CHANNEL, UMConfigure.DEVICE_TYPE_PHONE, null)
            umengInited = true
        }
    }
}
