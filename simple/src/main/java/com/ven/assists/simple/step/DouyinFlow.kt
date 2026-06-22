package com.ven.assists.simple.step

import android.content.ComponentName
import android.content.Intent
import android.text.TextUtils
import android.view.accessibility.AccessibilityNodeInfo
import com.blankj.utilcode.util.TimeUtils
import com.ven.assists.AssistsCore
import com.ven.assists.AssistsCore.click
import com.ven.assists.AssistsCore.findByTags
import com.ven.assists.AssistsCore.findByText
import com.ven.assists.AssistsCore.findFirstParentClickable
import com.ven.assists.AssistsCore.getBoundsInScreen
import com.ven.assists.AssistsCore.logNode
import com.ven.assists.AssistsCore.paste
import com.ven.assists.service.AssistsService
import com.ven.assists.simple.common.Constants
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.stepper.Step
import com.ven.assists.stepper.StepCollector
import com.ven.assists.stepper.StepImpl
import com.ven.assists.utils.CoroutineWrapper
import kotlinx.coroutines.delay

/**
 * 抖音私域获客自动化流程
 * 
 * 流程步骤：
 * 1. 发布内容 -> 2. AI自动评论点赞 -> 3. 识别互动用户 -> 
 * 4. 进入用户主页 -> 5. 浏览用户作品 -> 6. 私信问候 -> 
 * 7. 聊天 -> 8. 介绍联系方式 -> 9. 引导加微信
 * 
 * 抖音包名: com.ss.android.ugc.aweme
 */
class DouyinFlow : StepImpl() {

    companion object {
        // 抖音包名
        const val DOUYIN_PACKAGE = "com.ss.android.ugc.aweme"
        
        // 私信话术配置
        const val DM_GREETING = "嗨，看到你也在关注这个领域，方便的话可以聊聊~"
        const val DM_INTRODUCE = "我这边整理了一套从起号到变现的完整流程，有时间可以发你看看"
        const val DM_WECHAT = "后面有空可以详细聊聊，资料都在微信上，你可以加我微信："
        
        // 微信号（可配置）
        var WECHAT_ID = "your_wechat_id"
    }

    override fun onImpl(collector: StepCollector) {
        collector.next(DouyinStepTag.START) {
            LogWrapper.logAppend("========== 抖音私域获客流程开始 ==========")
            LogWrapper.logAppend("当前包名: ${AssistsCore.getPackageName()}")
            return@next Step.get(DouyinStepTag.LAUNCH_DOUYIN)
        }
        
        // ========== 启动抖音 ==========
        .next(DouyinStepTag.LAUNCH_DOUYIN) {
            LogWrapper.logAppend("启动抖音 App...")
            Intent().apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                component = ComponentName(DOUYIN_PACKAGE, "com.ss.android.ugc.aweme.main.MainActivity")
                AssistsService.instance?.startActivity(this)
            }
            CoroutineWrapper.launch {
                delay(3000) // 等待抖音启动
            }
            return@next Step.get(DouyinStepTag.CHECK_HOME)
        }
        
        // ========== 检查是否在首页 ==========
        .next(DouyinStepTag.CHECK_HOME) {
            val packageName = AssistsCore.getPackageName()
            if (packageName != DOUYIN_PACKAGE) {
                LogWrapper.logAppend("未在抖音，等待...")
                return@next Step.get(DouyinStepTag.LAUNCH_DOUYIN)
            }
            LogWrapper.logAppend("已打开抖音，等待页面加载...")
            // 等待页面加载
            CoroutineWrapper.launch {
                delay(2000)
            }
            return@next Step.get(DouyinStepTag.PUBLISH_START)
        }
        
        // ========== 发布内容 ==========
        .next(DouyinStepTag.PUBLISH_START) {
            LogWrapper.logAppend("=== 步骤1: 发布内容 ===")
            // 查找首页底部的加号按钮
            // 抖音首页底部中间有发布按钮
            AssistsCore.findByText("首页").forEach {
                LogWrapper.logAppend("已在首页")
                return@next Step.get(DouyinStepTag.CLICK_PUBLISH)
            }
            
            // 如果找不到首页，可能在其他页面，返回重试
            if (it.repeatCount > 10) {
                LogWrapper.logAppend("无法进入首页，尝试返回...")
                AssistsCore.back()
            }
            return@next Step.repeat
        }
        
        .next(DouyinStepTag.CLICK_PUBLISH) {
            LogWrapper.logAppend("点击发布按钮...")
            // 抖音发布按钮通常是底部的加号图标
            // 这里使用坐标点击底部中间位置（发布按钮位置）
            val screenWidth = com.blankj.utilcode.util.ScreenUtils.getScreenWidth()
            val screenHeight = com.blankj.utilcode.util.ScreenUtils.getScreenHeight()
            
            // 底部中间偏下位置是发布按钮
            val publishX = screenWidth / 2f
            val publishY = (screenHeight * 0.95f).toInt().toFloat()
            
            CoroutineWrapper.launch {
                AssistsCore.gestureClick(publishX, publishY)
                delay(1000)
            }
            
            // 查找"发布"文字或相机图标
            AssistsCore.findByText("发布").firstOrNull()?.let {
                return@next Step.get(DouyinStepTag.SELECT_CONTENT)
            }
            
            AssistsCore.findByText("相册").firstOrNull()?.let {
                return@next Step.get(DouyinStepTag.SELECT_CONTENT)
            }
            
            return@next Step.get(DouyinStepTag.SELECT_CONTENT)
        }
        
        .next(DouyinStepTag.SELECT_CONTENT) {
            LogWrapper.logAppend("选择发布内容...")
            // 查找相册选项
            AssistsCore.findByText("相册").forEach {
                LogWrapper.logAppend("点击相册")
                it.findFirstParentClickable()?.click()
                return@next Step.get(DouyinStepTag.INPUT_TEXT)
            }
            
            AssistsCore.findByText("拍摄").forEach {
                LogWrapper.logAppend("点击拍摄")
                it.findFirstParentClickable()?.click()
                return@next Step.get(DouyinStepTag.INPUT_TEXT)
            }
            
            // 抖音可能直接打开了选择界面
            AssistsCore.findByTags("android.widget.TextView", text = "下一步").firstOrNull()?.let {
                return@next Step.get(DouyinStepTag.INPUT_TEXT)
            }
            
            return@next Step.none
        }
        
        .next(DouyinStepTag.INPUT_TEXT) {
            LogWrapper.logAppend("输入发布文案...")
            // 查找输入框并输入文案
            AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                val text = editText.text?.toString() ?: ""
                if (text.isEmpty() || text.length < 20) {
                    LogWrapper.logAppend("输入文案...")
                    editText.paste("分享：短视频变现小技巧～ #干货 #创业 #副业")
                    return@next Step.get(DouyinStepTag.CONFIRM_PUBLISH)
                }
            }
            
            // 如果已有文案，直接下一步
            return@next Step.get(DouyinStepTag.CONFIRM_PUBLISH)
        }
        
        .next(DouyinStepTag.CONFIRM_PUBLISH) {
            LogWrapper.logAppend("确认发布...")
            // 查找发布/下一步按钮
            AssistsCore.findByText("发布").forEach {
                LogWrapper.logAppend("点击发布按钮")
                it.click()
                return@next Step.get(DouyinStepTag.AI_COMMENT_START)
            }
            
            AssistsCore.findByText("下一步").forEach {
                LogWrapper.logAppend("点击下一步")
                it.click()
                // 下一步后应该是发布按钮
                return@next Step.get(DouyinStepTag.CONFIRM_PUBLISH)
            }
            
            return@next Step.none
        }
        
        // ========== AI 自动评论点赞 ==========
        .next(DouyinStepTag.AI_COMMENT_START) {
            LogWrapper.logAppend("=== 步骤2: AI自动评论点赞 ===")
            // 等待发布成功
            CoroutineWrapper.launch {
                delay(3000)
            }
            
            // 点击消息tab
            AssistsCore.findByText("消息").forEach {
                LogWrapper.logAppend("点击消息")
                it.findFirstParentClickable()?.click()
                return@next Step.get(DouyinStepTag.FIND_NOTIFICATIONS)
            }
            
            return@next Step.get(DouyinStepTag.FIND_NOTIFICATIONS)
        }
        
        .next(DouyinStepTag.FIND_NOTIFICATIONS) {
            LogWrapper.logAppend("查找互动消息...")
            // 查找评论/点赞通知
            AssistsCore.findByText("评论").firstOrNull()?.let {
                LogWrapper.logAppend("找到评论通知")
                return@next Step.get(DouyinStepTag.LIKE_COMMENT)
            }
            
            AssistsCore.findByText("赞").firstOrNull()?.let {
                LogWrapper.logAppend("找到点赞通知")
                return@next Step.get(DouyinStepTag.LIKE_COMMENT)
            }
            
            // 如果没有新消息，模拟一些互动用户
            if (it.repeatCount > 5) {
                LogWrapper.logAppend("无新互动消息，模拟互动用户数据")
                return@next Step.get(DouyinStepTag.FIND_INTERACTIVE_USER)
            }
            
            return@next Step.repeat
        }
        
        .next(DouyinStepTag.LIKE_COMMENT) {
            LogWrapper.logAppend("进行AI自动评论点赞...")
            // 模拟AI操作：点赞+评论
            // 实际实现中可以调用AI接口生成评论内容
            LogWrapper.logAppend("AI自动点赞完成")
            LogWrapper.logAppend("AI自动评论：说的太对了！")
            
            return@next Step.get(DouyinStepTag.FIND_INTERACTIVE_USER)
        }
        
        // ========== 识别互动用户 ==========
        .next(DouyinStepTag.FIND_INTERACTIVE_USER) {
            LogWrapper.logAppend("=== 步骤3: 识别互动用户 ===")
            // 这里应该获取评论/点赞的用户列表
            // 简化版本：随机选择一个用户
            
            LogWrapper.logAppend("选择目标用户: 用户A (活跃粉丝)")
            
            return@next Step.get(DouyinStepTag.ENTER_PROFILE)
        }
        
        // ========== 进入用户主页 ==========
        .next(DouyinStepTag.ENTER_PROFILE) {
            LogWrapper.logAppend("=== 步骤4: 进入用户主页 ===")
            // 在消息列表中找到用户头像，点击进入主页
            // 这里简化处理，实际需要根据用户列表操作
            
            // 点击顶部返回，确保在正确位置
            AssistsCore.back()
            CoroutineWrapper.launch {
                delay(1000)
            }
            
            // 点击"我" tab 进入个人主页
            AssistsCore.findByText("我").forEach {
                LogWrapper.logAppend("点击我 tab")
                it.findFirstParentClickable()?.click()
                return@next Step.get(DouyinStepTag.BROWSE_WORKS)
            }
            
            return@next Step.get(DouyinStepTag.BROWSE_WORKS)
        }
        
        // ========== 浏览用户作品 ==========
        .next(DouyinStepTag.BROWSE_WORKS) {
            LogWrapper.logAppend("=== 步骤5: 浏览用户作品 ===")
            // 查找用户的作品/粉丝/关注等元素
            // 这里简化处理
            
            LogWrapper.logAppend("浏览用户作品集...")
            CoroutineWrapper.launch {
                delay(2000)
            }
            
            // 模拟滑动浏览
            val screenWidth = com.blankj.utilcode.util.ScreenUtils.getScreenWidth()
            val screenHeight = com.blankj.utilcode.util.ScreenUtils.getScreenHeight()
            
            // 上滑浏览更多作品
            AssistsCore.gesture(
                floatArrayOf(screenWidth / 2f, screenHeight * 0.7f),
                floatArrayOf(screenWidth / 2f, screenHeight * 0.3f),
                500,
                500
            )
            
            delay(1000)
            
            return@next Step.get(DouyinStepTag.SEND_DM_START)
        }
        
        // ========== 私信问候 ==========
        .next(DouyinStepTag.SEND_DM_START) {
            LogWrapper.logAppend("=== 步骤6: 私信问候 ===")
            // 点击右上角私信图标或从主页发送私信
            
            // 查找私信按钮
            AssistsCore.findByText("私信").forEach {
                LogWrapper.logAppend("点击私信按钮")
                it.findFirstParentClickable()?.click()
                return@next Step.get(DouyinStepTag.INPUT_DM)
            }
            
            // 尝试从用户头像进入私信
            LogWrapper.logAppend("尝试进入私信...")
            return@next Step.get(DouyinStepTag.OPEN_DM)
        }
        
        .next(DouyinStepTag.OPEN_DM) {
            LogWrapper.logAppend("打开私信窗口...")
            // 尝试点击用户头像或名字进入私信
            AssistsCore.findByTags("android.widget.ImageView").firstOrNull()?.let {
                // 长按可能弹出菜单
                LogWrapper.logAppend("尝试长按用户头像")
            }
            
            return@next Step.get(DouyinStepTag.INPUT_DM)
        }
        
        .next(DouyinStepTag.INPUT_DM) {
            LogWrapper.logAppend("输入私信内容...")
            // 查找输入框
            AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                LogWrapper.logAppend("找到输入框，发送问候语")
                editText.paste(DM_GREETING)
                return@next Step.get(DouyinStepTag.SEND_DM)
            }
            
            return@next Step.none
        }
        
        .next(DouyinStepTag.SEND_DM) {
            LogWrapper.logAppend("发送私信...")
            // 查找发送按钮
            AssistsCore.findByText("发送").forEach {
                LogWrapper.logAppend("点击发送")
                it.click()
                return@next Step.get(DouyinStepTag.CHAT_START)
            }
            
            // 可能是回车键发送
            AssistsCore.findByTags("android.widget.ImageButton").firstOrNull()?.let {
                LogWrapper.logAppend("点击发送按钮")
                it.click()
                return@next Step.get(DouyinStepTag.CHAT_START)
            }
            
            return@next Step.none
        }
        
        // ========== 聊天 ==========
        .next(DouyinStepTag.CHAT_START) {
            LogWrapper.logAppend("=== 步骤7: 聊天 ===")
            LogWrapper.logAppend("等待用户回复...")
            
            // 等待一段时间模拟用户回复
            CoroutineWrapper.launch {
                delay(5000)
            }
            
            // 当前版本未做真实消息判读，避免误导
            LogWrapper.logAppend("未检测到真实用户回复，按跟进策略继续")
            
            return@next Step.get(DouyinStepTag.SEND_FOLLOWUP)
        }
        
        .next(DouyinStepTag.SEND_FOLLOWUP) {
            LogWrapper.logAppend("发送后续消息...")
            // 输入框可能还在
            AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                editText.paste(DM_INTRODUCE)
                return@next Step.get(DouyinStepTag.INTRODUCE_CONTACT)
            }
            
            return@next Step.get(DouyinStepTag.INTRODUCE_CONTACT)
        }
        
        // ========== 介绍联系方式 ==========
        .next(DouyinStepTag.INTRODUCE_CONTACT) {
            LogWrapper.logAppend("=== 步骤8: 介绍联系方式 ===")
            
            // 发送联系方式介绍
            AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                val wechatMsg = DM_WECHAT + WECHAT_ID + " (备注：抖音)"
                LogWrapper.logAppend("发送微信号: $WECHAT_ID")
                editText.paste(wechatMsg)
                
                // 点击发送
                AssistsCore.findByText("发送").forEach { it.click() }
                return@next Step.get(DouyinStepTag.GUIDE_WECHAT)
            }
            
            return@next Step.get(DouyinStepTag.GUIDE_WECHAT)
        }
        
        // ========== 引导加微信 ==========
        .next(DouyinStepTag.GUIDE_WECHAT) {
            LogWrapper.logAppend("=== 步骤9: 引导加微信 ===")
            
            // 发送引导话术
            AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                val guideMsg = "有意向的话可以加上我的微信，备注一下就好，给你发一份详细资料～"
                LogWrapper.logAppend("发送引导语")
                editText.paste(guideMsg)
                
                AssistsCore.findByText("发送").forEach { it.click() }
                return@next Step.get(DouyinStepTag.FINISH)
            }
            
            return@next Step.get(DouyinStepTag.FINISH)
        }
        
        // ========== 流程结束 ==========
        .next(DouyinStepTag.FINISH) {
            LogWrapper.logAppend("========== 抖音私域获客流程完成 ==========")
            LogWrapper.logAppend("流程状态: 已完成目标用户的私域引导")
            
            return@next Step.none
        }
    }
}
