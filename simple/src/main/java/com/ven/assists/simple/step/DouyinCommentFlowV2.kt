package com.ven.assists.simple.step

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.text.TextUtils
import android.view.accessibility.AccessibilityNodeInfo
import com.blankj.utilcode.util.TimeUtils
import com.blankj.utilcode.util.ScreenUtils
import com.ven.assists.AssistsCore
import com.ven.assists.AssistsCore.click
import com.ven.assists.AssistsCore.findById
import com.ven.assists.AssistsCore.findByTags
import com.ven.assists.AssistsCore.findByText
import com.ven.assists.AssistsCore.findFirstParentClickable
import com.ven.assists.AssistsCore.getBoundsInScreen
import com.ven.assists.AssistsCore.logNode
import com.ven.assists.AssistsCore.paste
import com.ven.assists.mp.MPManager
import com.ven.assists.opcv.OpencvWrapper
import com.ven.assists.service.AssistsService
import com.ven.assists.window.AssistsWindowManager
import com.ven.assists.simple.api.SearchKeyword
import com.ven.assists.simple.common.Constants
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.simple.overlays.OverlayLog
import com.ven.assists.stepper.Step
import com.ven.assists.stepper.StepCollector
import com.ven.assists.stepper.StepImpl
import com.ven.assists.stepper.StepManager
import com.ven.assists.utils.CoroutineWrapper
import com.ven.assists.simple.config.ConfigManager
import kotlinx.coroutines.delay
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Point
import kotlin.random.Random

/**
 * 抖音私域获客自动化流程 v2.0
 * 
 * 流程步骤（蓝色关键节点）：
 * 1. 账号风险评估 -> 2. AI冷启动（评论点赞）-> 3. 互动用户识别 -> 
 * 4. 进入用户主页 -> 5. 浏览用户作品 -> 6. 私信问候 -> 
 * 7. 聊天 -> 8. 联系方式介绍 -> 9. 风险控制
 * 
 * 抖音包名: com.ss.android.ugc.aweme
 * 
 * 风险控制策略：
 * - 每次运行评论次数上限：20-30
 * - 每次运行私信次数上限：15-20
 * - 评论间隔：30秒-2分钟
 * - 私信间隔：1-3分钟
 * - 敏感词过滤
 * 
 * ==================== 升级说明 ====================
 * 参考 AccessibilityUtil.kt 的设计理念：
 * 1. 多种匹配模式 - 提高查找成功率
 * 2. 智能点击策略 - 解决 clickable=false 问题
 * 3. 超时控制机制 - 灵活等待，不浪费时间
 * 4. 防检测设计 - 随机偏移、随机时长
 */
class DouyinCommentFlowV2 : StepImpl() {

    companion object {
        // 抖音包名
        const val DOUYIN_PACKAGE = "com.ss.android.ugc.aweme"

        /**
         * 断点续跑：停止后记录下一步应从哪里继续，null 表示全量重新开始（含配置初始化）。
         * 停止时保存为 CHECK_HOME（配置已加载，跳过 INIT_CONFIG 直接从首页检查继续）。
         */
        var resumeStepTag: Int? = null

        // 超时配置
        private const val SHORT_INTERVAL = 150L
        private const val DEFAULT_TIMEOUT = 5000L

        // ==================== 配置后台地址 ====================

        /**
         * 配置后台地址（需要替换为你的电脑 IP）
         * 例如：http://192.168.0.101:8000
         *
         * 获取电脑 IP 方法：
         * Windows: 运行 ipconfig，查看 IPv4 地址
         * 或运行 douyin-config-backend/start-with-ip.bat 自动显示
         */
        var SERVER_URL = "http://42.194.205.164:8000"  // 云服务器地址

        // ==================== 用户配置（已废弃，从配置后台获取）====================

        /** 搜索关键词（已废弃，从配置后台获取）*/
        @Deprecated("请使用 ConfigManager.getTopPrioritySearchKeyword()")
        var SEARCH_KEYWORD = "短视频 创业 副业"

        // ==================== 风险控制配置（已废弃，从配置后台获取）====================

        /** 每次运行评论上限（已废弃）*/
        @Deprecated("请使用 ConfigManager.getRiskControl()")
        const val MAX_COMMENTS_PER_DAY = 25

        /** 每次运行私信上限（已废弃）*/
        @Deprecated("请使用 ConfigManager.getRiskControl()")
        const val MAX_DM_PER_DAY = 18

        /** 评论最小间隔（毫秒）（已废弃）*/
        @Deprecated("请使用 ConfigManager.getCommentInterval()")
        const val COMMENT_INTERVAL_MIN = 30000L

        /** 评论最大间隔（毫秒）（已废弃）*/
        @Deprecated("请使用 ConfigManager.getCommentInterval()")
        const val COMMENT_INTERVAL_MAX = 120000L

        /** 私信最小间隔（毫秒）（已废弃）*/
        @Deprecated("请使用 ConfigManager.getDmInterval()")
        const val DM_INTERVAL_MIN = 60000L

        /** 私信最大间隔（毫秒）（已废弃）*/
        @Deprecated("请使用 ConfigManager.getDmInterval()")
        const val DM_INTERVAL_MAX = 180000L

        // ==================== 智能工具方法 ====================

        /**
         * 智能查找节点 - 带超时和多模式匹配
         * @param matchModel 1=仅text 2=仅desc 3=text+desc
         * @param exact 是否精确匹配
         */
        fun findNodeWithTimeout(
            vararg keywords: String,
            matchModel: Int = 3,
            exact: Boolean = false,
            timeout: Long = DEFAULT_TIMEOUT
        ): AccessibilityNodeInfo? {
            val startTime = System.currentTimeMillis()

            while (System.currentTimeMillis() - startTime <= timeout) {
                val allNodes = AssistsCore.getAllNodes()

                for (node in allNodes) {
                    val text = node.text?.toString() ?: ""
                    val desc = node.contentDescription?.toString() ?: ""

                    for (keyword in keywords) {
                        val matched = when (matchModel) {
                            1 -> if (exact) text == keyword else text.contains(keyword)
                            2 -> if (exact) desc == keyword else desc.contains(keyword)
                            3 -> if (exact) (text == keyword || desc == keyword) else (text.contains(
                                keyword
                            ) || desc.contains(keyword))

                            else -> false
                        }

                        if (matched) {
                            System.out.println("✅ 找到节点: keyword=$keyword, model=$matchModel, text=$text, desc=$desc")
                            return node
                        }
                    }
                }

                Thread.sleep(SHORT_INTERVAL)
            }

            System.out.println("⚠️ 超时未找到: ${keywords.joinToString()}, model=$matchModel")
            return null
        }

        /**
         * 智能点击 - 多策略点击（参考AccessibilityUtil.kt的performClick设计）
         * 策略1: 节点自身点击
         * 策略2: 查找父节点点击
         * 策略3: 查找子节点点击
         * 策略4: 手势点击（带随机偏移防检测）
         */
        fun smartClick(node: AccessibilityNodeInfo?, useGesture: Boolean = true): Boolean {
            if (node == null) {
                System.out.println("❌ smartClick: node为null")
                return false
            }

            System.out.println("========== 智能点击 ==========")
            System.out.println("节点信息: class=${node.className}, clickable=${node.isClickable}")

            // 策略1: 节点自身可点击
            if (node.isClickable) {
                System.out.println("策略1: 节点自身点击")
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Thread.sleep(300)
                return true
            }

            // 策略2: 查找可点击的父节点（最多向上5层）
            System.out.println("策略2: 查找父节点")
            var parent = node.parent
            var depth = 0
            while (parent != null && depth < 5) {
                if (parent.isClickable) {
                    System.out.println("策略2成功: 父节点深度=$depth, class=${parent.className}")
                    parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    Thread.sleep(300)
                    return true
                }
                parent = parent.parent
                depth++
            }

            // 策略3: 查找可点击的子节点（递归查找）
            System.out.println("策略3: 查找子节点")
            fun findClickableChild(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                if (n.isClickable) return n
                for (i in 0 until n.childCount) {
                    val child = n.getChild(i) ?: continue
                    val result = findClickableChild(child)
                    if (result != null) return result
                }
                return null
            }

            val clickableChild = findClickableChild(node)
            if (clickableChild != null) {
                System.out.println("策略3成功: 找到子节点, class=${clickableChild.className}")
                clickableChild.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Thread.sleep(300)
                return true
            }

            // 策略4: 手势点击（终极方案，带随机偏移防检测）
            if (useGesture) {
                System.out.println("策略4: 手势点击（带随机偏移）")
                val bounds = node.getBoundsInScreen()
                // 添加随机偏移，防止被检测为机器操作
                val randomOffsetX = Random.nextInt(-10, 10)
                val randomOffsetY = Random.nextInt(-10, 10)
                val x = bounds.centerX().toFloat() + randomOffsetX
                val y = bounds.centerY().toFloat() + randomOffsetY

                System.out.println("策略4: 手势点击 x=$x, y=$y (偏移: $randomOffsetX, $randomOffsetY)")

                // 使用协程调用 suspend 函数
                CoroutineWrapper.launch {
                    AssistsCore.gestureClick(x, y)
                    delay(Random.nextLong(300, 500))
                }
                Thread.sleep(Random.nextLong(300, 500))  // 主线程也等待
                return true
            }

            System.out.println("❌ 所有点击策略均失败")
            return false
        }

        /**
         * 等待条件满足（带超时控制）
         */
        fun waitForCondition(
            timeout: Long = DEFAULT_TIMEOUT,
            checkInterval: Long = SHORT_INTERVAL,
            condition: () -> Boolean
        ): Boolean {
            val startTime = System.currentTimeMillis()

            while (System.currentTimeMillis() - startTime <= timeout) {
                if (condition()) {
                    return true
                }
                Thread.sleep(checkInterval)
            }

            return false
        }

        /**
         * 滚动并查找节点（参考AccessibilityUtil.kt的scrollAndFindByText）
         * @param maxScrolls 最大滚动次数
         * @param scrollDown true向下滚动 false向上滚动
         */
        fun scrollAndFind(
            keywords: String,
            matchModel: Int = 3,
            maxScrolls: Int = 3,
            scrollDown: Boolean = true
        ): AccessibilityNodeInfo? {
            val screenWidth = ScreenUtils.getScreenWidth()
            val screenHeight = ScreenUtils.getScreenHeight()

            // 先尝试直接查找
            val node = findNodeWithTimeout(keywords, matchModel = matchModel, timeout = 1000)
            if (node != null) return node

            // 滚动查找
            repeat(maxScrolls) { index ->
                System.out.println("滚动查找第${index + 1}次...")

                // 手势滚动（带随机偏移）
                val startX = screenWidth / 2 + Random.nextInt(-50, 50)
                val startY = if (scrollDown) screenHeight * 2 / 3 else screenHeight / 3
                val endY = if (scrollDown) screenHeight / 3 else screenHeight * 2 / 3

                val startLocation = floatArrayOf(startX.toFloat(), startY.toFloat())
                val endLocation = floatArrayOf(startX.toFloat(), endY.toFloat())
                val duration = Random.nextLong(300, 500)

                CoroutineWrapper.launch {
                    AssistsCore.gesture(startLocation, endLocation, 0L, duration)
                }
                Thread.sleep(500)

                // 再次查找
                val foundNode =
                    findNodeWithTimeout(keywords, matchModel = matchModel, timeout = 1000)
                if (foundNode != null) {
                    System.out.println("✅ 滚动后找到节点")
                    return foundNode
                }
            }

            System.out.println("⚠️ 滚动${maxScrolls}次后仍未找到")
            return null
        }

        // ==================== 话术配置 ====================

        /** 主动打招呼话术 */
        val DM_GREETINGS = listOf(
            "嗨，看到你也在关注这个领域，方便的话可以聊聊~",
            "哈喽～看你对这个话题也很感兴趣，有机会交流一下",
            "你好呀！看你作品挺有见解的，想认识一下",
            "嗨～感觉你也是同道中人，有空可以聊聊"
        )

        /** 价值介绍话术 */
        val DM_INTRODUCE_VALUES = listOf(
            "我这边整理了一套从起号到变现的完整流程，有时间可以发你看看",
            "整理了一份行业资料，对你应该会有帮助，想分享给你",
            "有个项目资料包或许对你有用，需要的话可以发你"
        )

        /** 联系方式话术 */
        val DM_WECHAT_MESSAGES = listOf(
            "后面有空可以详细聊聊，资料都在微信上，你可以加我微信：",
            "详细的可以加微信聊，备注一下就好：",
            "我整理的都发微信上了，你加我："
        )

        /** 引导话术 */
        val DM_GUIDE_MESSAGES = listOf(
            "有意向的话可以加上我的微信，备注一下就好，给你发一份详细资料～",
            "加我微信可以领取一份入门指南，有问题也可以随时问我",
            "微信上聊更方便，备注【抖音】就行"
        )

        // ==================== 敏感词列表 ====================

        /** 敏感词列表（需要过滤）*/
        val SENSITIVE_WORDS = listOf(
            "兼职", "刷单", "日结", "保证金", "押金",
            "投资", "理财", "分红", "返利", "拉新",
            "红包", "中奖", "抽奖", "免费领",
            "加微信", "加我微信", "v我", "薇信"
        )

        // ==================== OpenCV模板匹配辅助函数 ====================

        /**
         * 使用OpenCV模板匹配在屏幕上查找目标
         * @param templateName 模板图片名称（需要放在assets/douyin_templates目录下）
         * @param threshold 匹配阈值（0.0-1.0），越高越精确
         * @return 匹配到的中心点坐标，如果没有匹配到返回null
         */
        fun findByTemplate(templateName: String, threshold: Double = 0.8): Point? {
            return try {
                // 获取屏幕截图
                val screenBitmap = MPManager.takeScreenshot2Bitmap() ?: run {
                    LogWrapper.logAppend("❌ 模板匹配失败：无法获取屏幕截图")
                    return null
                }

                // 转换为OpenCV Mat格式
                val screenMat = Mat()
                org.opencv.android.Utils.bitmapToMat(screenBitmap, screenMat)
                org.opencv.imgproc.Imgproc.cvtColor(
                    screenMat,
                    screenMat,
                    org.opencv.imgproc.Imgproc.COLOR_RGBA2BGR
                )

                // 从assets加载模板
                val templateMat =
                    OpencvWrapper.getTemplateFromAssets("douyin_templates/$templateName") ?: run {
                        LogWrapper.logAppend("❌ 模板匹配失败：无法加载模板 $templateName")
                        screenMat.release()
                        return null
                    }

                // 执行模板匹配
                val result = OpencvWrapper.matchTemplate(screenMat, templateMat) ?: run {
                    LogWrapper.logAppend("❌ 模板匹配失败：匹配结果为空")
                    templateMat.release()
                    screenMat.release()
                    return null
                }

                // 获取最佳匹配位置
                val minMaxResult = Core.minMaxLoc(result)
                val bestMatch = minMaxResult.maxVal
                val bestPoint = minMaxResult.maxLoc

                LogWrapper.logAppend("📷 模板[$templateName] 最佳匹配度: $bestMatch, 位置: ($bestPoint.x, $bestPoint.y)")

                // 检查是否超过阈值
                if (bestMatch >= threshold) {
                    // 计算模板中心点
                    val centerX = bestPoint.x + templateMat.cols() / 2.0
                    val centerY = bestPoint.y + templateMat.rows() / 2.0

                    templateMat.release()
                    screenMat.release()
                    result.release()

                    LogWrapper.logAppend("✅ 模板匹配成功: $templateName at ($centerX, $centerY)")
                    Point(centerX, centerY)
                } else {
                    LogWrapper.logAppend("⚠️ 模板[$templateName] 匹配度 $bestMatch 低于阈值 $threshold")

                    templateMat.release()
                    screenMat.release()
                    result.release()
                    null
                }
            } catch (e: Exception) {
                LogWrapper.logAppend("❌ 模板匹配异常: ${e.message}")
                null
            }
        }

        /**
         * 使用OpenCV模板匹配查找目标位置
         * @param templateName 模板图片名称
         * @param threshold 匹配阈值
         * @return 匹配到的中心点坐标，如果没有匹配到返回null
         */
        fun findPointByTemplate(templateName: String, threshold: Double = 0.8): Point? {
            val point = findByTemplate(templateName, threshold)
            return point
        }

        /**
         * 使用OCR识别屏幕上的文字位置（基于辅助功能）
         * 结合findByText使用，可以更精确地找到目标
         */
        fun findTextPosition(
            text: String,
            region: android.graphics.Rect? = null
        ): android.graphics.Point? {
            val nodes = AssistsCore.findByText(text)
            for (node in nodes) {
                val bounds = node.getBoundsInScreen()
                if (region == null || bounds.intersect(region)) {
                    val centerX = (bounds.left + bounds.right) / 2f
                    val centerY = (bounds.top + bounds.bottom) / 2f
                    node.recycle()
                    return android.graphics.Point(centerX.toInt(), centerY.toInt())
                }
                node.recycle()
            }
            return null
        }

        // ==================== 状态统计 ====================

        /** 本次运行评论数 */
        var todayCommentCount = 0

        /** 本次运行私信数 */
        var todayDmCount = 0

        /** 本次运行已处理的用户名（避免重复私信同一用户） */
        private val processedUsernames = mutableSetOf<String>()

        /** 本次运行已处理的抖音号（优先使用抖音号去重） */
        private val processedDouyinIds = mutableSetOf<String>()

        /** 当前关键词索引（按优先级排序列表） */
        private var currentKeywordIndex = 0

        /** 当前视频内已尝试用户次数（避免单视频死循环） */
        private var attemptsInCurrentPost = 0

        /** 连续“无高意向评论”的帖子数，用于切换次关键词 */
        /** 当前视频内已私信的高赞(>100赞)用户数，至少需私信3个才允许换视频 */
        private var highLikedDmCountInPost = 0

        /** true = 评论区已打开，FIND_COMMENT_USERS 应跳过点击评论按钮直接扫描
         *  只由 REVIEW_COMMENT_PANEL → FIND_COMMENT_USERS 路径设置，用完即清 */
        private var commentPanelAlreadyOpen = false

        private var noHighIntentPostStreak = 0

        // ===== 评论自动化流程专用状态 =====
        /** 当前视频是否已发布过顶层评论 */
        private var hasPostedCommentInPost = false

        /** 当前要回复的评论位置（评论内容节点的 bounds） */
        private var replyTargetCommentBounds: android.graphics.Rect? = null

        /** 当前要回复的用户名 */
        private var replyTargetUsername = ""

        /** 本视频已回复的用户集合（去重） */
        private var processedReplyUsers = mutableSetOf<String>()

        /** 当前视频的评论总数（-1=未读取） */
        private var commentCountInCurrentPost: Int = -1

        /** 当前视频需要至少回复的最小次数（评论超100则为3，否则为1） */
        private var minRepliesForCurrentPost: Int = 1

        /** 本视频自动化发布的顶层评论内容（避免回复自己的评论） */
        private var selfPostedCommentContent: String = ""

        /** 当前视频评论区已滚动次数（用于加载更多评论，避免无限循环） */
        private var scrollAttemptsForTarget: Int = 0

        /** 当前准备处理的目标用户名 */
        private var currentTargetUsername: String? = null

        /** 当前准备处理的目标抖音号 */
        private var currentTargetDouyinId: String? = null

        /** 最后评论时间 */
        var lastCommentTime = 0L

        /** 最后私信时间 */
        var lastDmTime = 0L

        /** 是否通过风险评估 */
        var riskAssessmentPassed = false

        // ==================== 工具方法 ====================

        /**
         * 打印当前页面完整的节点树（用于调试）
         * @param maxDepth 最大打印深度
         */
        fun dumpNodeTree(maxDepth: Int = 10) {
            try {
                val root = AssistsService.instance?.rootInActiveWindow ?: run {
                    LogWrapper.logAppend("❌ 无法获取根节点")
                    return
                }

                LogWrapper.logAppend("========== 页面节点树 ==========")
                fun printNode(node: AccessibilityNodeInfo, depth: Int, prefix: String) {
                    if (depth > maxDepth) return

                    try {
                        val className = node.className?.toString() ?: "null"
                        val text = node.text?.toString() ?: ""
                        val viewId = node.viewIdResourceName ?: ""
                        val contentDesc = node.contentDescription ?: ""
                        val bounds = node.getBoundsInScreen()

                        val info = buildString {
                            if (text.isNotEmpty()) append("text=\"$text\" ")
                            if (viewId.isNotEmpty()) append("id=\"$viewId\" ")
                            if (contentDesc.isNotEmpty()) append("desc=\"$contentDesc\" ")
                            append("bounds=(${bounds.left},${bounds.top},${bounds.width()}x${bounds.height()})")
                        }

                        LogWrapper.logAppend("$prefix[$depth]$className: $info")

                        // 递归打印子节点
                        for (i in 0 until node.childCount) {
                            try {
                                node.getChild(i)?.let { child ->
                                    val childPrefix =
                                        if (i < node.childCount - 1) "$prefix├── " else "$prefix│   "
                                    printNode(child, depth + 1, childPrefix)
                                }
                            } catch (e: Exception) {
                                // 忽略子节点遍历错误
                            }
                        }
                    } catch (e: Exception) {
                        LogWrapper.logAppend("❌ 节点遍历错误: ${e.message}")
                    }
                }

                printNode(root, 0, "")
                LogWrapper.logAppend("========== 节点树结束 ==========")
            } catch (e: Exception) {
                LogWrapper.logAppend("❌ dumpNodeTree异常: ${e.message}")
            }
        }

        private val commentNoiseKeywords = listOf(
            "返回", "拍摄", "删除会话", "私信", "发送", "分享", "收藏", "点赞",
            "点关注，方便以后找到对方", "为保障用户沟通安全", "关注账号即可查看内容和喜欢",
            "私密账号", "搜索", "更多"
        )

        fun isLikelyDmConversationPage(texts: List<String>): Boolean {
            val hasDeleteSession = texts.any { it.contains("删除会话") }
            val hasDmSafetyTip = texts.any { it.contains("为保障用户沟通安全") || it.contains("陌生人违规消息") }
            val hasFollowTip = texts.any { it.contains("点关注，方便以后找到对方") }
            val hasSend = texts.any { it == "发送" || it.contains("发送") }
            return (hasDeleteSession && (hasDmSafetyTip || hasFollowTip)) || (hasSend && hasDmSafetyTip)
        }

        fun extractDouyinId(texts: List<String>): String? {
            for (text in texts) {
                val match = Regex("抖音号\\s*[：:]\\s*([A-Za-z0-9_\\-]+)").find(text)
                if (match != null) return match.groupValues[1].trim()
            }
            return null
        }

        fun isPrivateOrNoContentProfile(texts: List<String>): Boolean {
            return texts.any { it.contains("私密账号") } ||
                    texts.any { it.contains("关注账号即可查看内容和喜欢") } ||
                    texts.any { it.contains("关注后可查看") }
        }

        fun isCommentNoiseText(text: String): Boolean {
            if (text.isBlank()) return true
            if (commentNoiseKeywords.any { text.contains(it) }) return true
            if (text.matches(Regex("\\d+小时前|\\d+天前|\\d+分钟前|\\d+|回复"))) return true
            return false
        }

        /** 随机等待（模拟人工操作）*/
        suspend fun randomWait(minMs: Long, maxMs: Long) {
            val waitTime = (minMs..maxMs).random()
            delay(waitTime)
        }

        /** 获取随机话术*/
        fun getRandomGreeting(): String = DM_GREETINGS.random()

        fun getRandomIntroduce(): String = DM_INTRODUCE_VALUES.random()

        fun getRandomWechatMsg(): String = DM_WECHAT_MESSAGES.random()

        fun getRandomGuideMsg(): String = DM_GUIDE_MESSAGES.random()

        /** 检查是否包含敏感词*/
        fun containsSensitiveWords(text: String): Boolean {
            return SENSITIVE_WORDS.any { text.contains(it) }
        }

        private fun getCurrentCommentLimit(): Int {
            return ConfigManager.getRiskControl()?.maxCommentsPerDay ?: MAX_COMMENTS_PER_DAY
        }

        /** 检查评论次数是否超限（读取后台 max_comments_per_day）*/
        fun isCommentLimitReached(): Boolean {
            return todayCommentCount >= getCurrentCommentLimit()
        }

        private fun getCurrentDmLimit(): Int {
            return ConfigManager.getRiskControl()?.maxDmPerDay ?: MAX_DM_PER_DAY
        }

        private fun getCurrentDmMinIntervalMs(): Long {
            val config = ConfigManager.getRiskControl()
            return config?.dmIntervalMin?.times(1000L) ?: DM_INTERVAL_MIN
        }

        /** 检查私信次数是否超限（按单次运行上限）*/
        fun isDmLimitReached(): Boolean {
            return todayDmCount >= getCurrentDmLimit()
        }

        /** 检查评论间隔是否足够*/
        fun canComment(): Boolean {
            val now = System.currentTimeMillis()
            return now - lastCommentTime >= COMMENT_INTERVAL_MIN
        }

        /** 检查私信间隔是否足够*/
        fun canSendDm(): Boolean {
            val now = System.currentTimeMillis()
            return now - lastDmTime >= getCurrentDmMinIntervalMs()
        }

        /** 更新统计*/
        fun recordComment() {
            todayCommentCount++
            lastCommentTime = System.currentTimeMillis()
        }

        fun recordDm() {
            todayDmCount++
            lastDmTime = System.currentTimeMillis()
        }

        private fun normalizeUsername(name: String?): String {
            return (name ?: "").trim().lowercase()
        }

        private fun normalizeDouyinId(id: String?): String {
            return (id ?: "").trim().lowercase()
        }

        fun setCurrentTargetUsername(name: String?) {
            currentTargetUsername = normalizeUsername(name).ifEmpty { null }
        }

        fun setCurrentTargetDouyinId(id: String?) {
            currentTargetDouyinId = normalizeDouyinId(id).ifEmpty { null }
        }

        fun markCurrentUserProcessed(reason: String) {
            val idKey = currentTargetDouyinId
            if (!idKey.isNullOrEmpty()) {
                processedDouyinIds.add(idKey)
                LogWrapper.logAppend("标记抖音号已处理: $idKey（$reason）")
            }
            val nameKey = currentTargetUsername
            if (!nameKey.isNullOrEmpty()) {
                processedUsernames.add(nameKey)
                LogWrapper.logAppend("标记用户名已处理: $nameKey（$reason）")
            }
            currentTargetUsername = null
            currentTargetDouyinId = null
        }

        fun isUserProcessed(name: String): Boolean {
            return processedUsernames.contains(normalizeUsername(name))
        }

        fun isDouyinIdProcessed(id: String): Boolean {
            return processedDouyinIds.contains(normalizeDouyinId(id))
        }

        enum class PageKind {
            COMMENT_PANEL,
            VIDEO_DETAIL,
            PROFILE,
            SEARCH_RESULT,
            DM_CHAT,
            UNKNOWN
        }

        fun detectCurrentPageKind(): PageKind {
            val texts = AssistsCore.findByTags("android.widget.TextView")
                .mapNotNull { it.text?.toString()?.trim() }
                .filter { it.isNotEmpty() }

            if (isLikelyDmConversationPage(texts)) return PageKind.DM_CHAT

            // ① 帖子详情页：评论按钮（des含"评论"+"按钮"）是其专属标志，优先判断
            //   用户主页、搜索结果页均无此按钮
            val hasCommentBtn = AssistsCore.getAllNodes().any { node ->
                val des = node.contentDescription?.toString() ?: ""
                val pkg = node.packageName?.toString() ?: ""
                des.contains("评论") && des.contains("按钮") && pkg == DOUYIN_PACKAGE
            }
            if (hasCommentBtn) {
                // 进一步区分「帖子详情」和「打开评论区的帖子详情」
                return if (isOnCommentPanel()) PageKind.COMMENT_PANEL else PageKind.VIDEO_DETAIL
            }

            // ② 搜索结果页：ActionBar$Tab 最稳定
            if (isOnSearchResultPage()) return PageKind.SEARCH_RESULT

            // ③ 评论区面板兜底（评论按钮可能已隐藏但评论区已打开）
            if (isOnCommentPanel()) return PageKind.COMMENT_PANEL
            val hasCommentInput2 = texts.any { it.contains("说点什么") || it.contains("友善评论") }
            val hasCommentHeader = texts.any { it.contains("条评论") || it.contains("暂无评论") }
            if (hasCommentInput2 || hasCommentHeader) return PageKind.COMMENT_PANEL

            // ④ 用户主页：粉丝 + 作品tab（或抖音号：）同时存在
            val hasFans = texts.any { it == "粉丝" }
            val hasWorkTab = texts.any { it == "作品" } || texts.any { it.contains("抖音号：") }
            if (hasFans && hasWorkTab) return PageKind.PROFILE

            // ⑤ 兜底用 isOnVideoDetailPage() 做额外判断
            if (isOnVideoDetailPage()) return PageKind.VIDEO_DETAIL

            return PageKind.UNKNOWN
        }

        fun backToCommentPanelAndWait(maxBack: Int = 2): Boolean {
            repeat(maxBack) {
                AssistsCore.back()
                Thread.sleep(900)
                when (detectCurrentPageKind()) {
                    PageKind.COMMENT_PANEL, PageKind.VIDEO_DETAIL -> {
                        Thread.sleep(700)
                        return true
                    }
                    else -> {}
                }
            }
            return false
        }

        /**
         * 私信发送后的回退导航。
         * 实测路径（固定两步）：
         *   私信页面 → back → 用户主页 → back → 视频详情（评论区打开状态）
         * 所以先按 back 一次（离开私信/任何非目标页），等 1.5s 再按一次（离开主页），再等 1.5s 检查。
         */
        fun resolveAfterDmBack(): PageKind {
            // 第一次 back：从私信页 → 用户主页
            var kind = detectCurrentPageKind()
            LogWrapper.logAppend("回退前页面: $kind")
            if (kind != PageKind.COMMENT_PANEL && kind != PageKind.VIDEO_DETAIL && kind != PageKind.SEARCH_RESULT) {
                AssistsCore.back()
                Thread.sleep(1500)
                kind = detectCurrentPageKind()
                LogWrapper.logAppend("第1次back后页面: $kind")
            }

            // 第二次 back：从用户主页 → 视频详情（评论区打开）
            if (kind != PageKind.COMMENT_PANEL && kind != PageKind.VIDEO_DETAIL && kind != PageKind.SEARCH_RESULT) {
                AssistsCore.back()
                Thread.sleep(1500)
                kind = detectCurrentPageKind()
                LogWrapper.logAppend("第2次back后页面: $kind")
            }

            // 如果还没到目标（罕见情况），再试一次
            if (kind != PageKind.COMMENT_PANEL && kind != PageKind.VIDEO_DETAIL && kind != PageKind.SEARCH_RESULT) {
                AssistsCore.back()
                Thread.sleep(1200)
                kind = detectCurrentPageKind()
                LogWrapper.logAppend("第3次back后页面: $kind")
            }

            return kind
        }

        /**
         * 判断当前是否在抖音首页（推荐视频流）
         * 实测（抖音首页.xml）特征：
         *   主信号1: Button des='搜索'（右上角搜索图标，clickable=True）
         *   主信号2: TextView des 含 '已选中' 且含 '推荐'（顶部推荐 tab 选中）
         *   主信号3: ViewPager id/viewpager（视频流容器）
         *   底部导航: TextView text='首页'（不可点击，表示当前在首页tab）
         *   排除条件: EditText 不存在（否则是搜索输入页），ActionBar$Tab 不存在（否则是搜索结果页）
         */
        fun isOnHomePage(): Boolean {
            if (AssistsCore.getPackageName() != DOUYIN_PACKAGE) return false

            // 排除条件
            val hasEditText = AssistsCore.findByTags("android.widget.EditText").any {
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            if (hasEditText) return false
            val hasActionBarTab = AssistsCore.getAllNodes().any {
                val cls = it.className?.toString() ?: ""
                cls.contains("ActionBar") && cls.contains("Tab") &&
                    it.packageName?.toString() == DOUYIN_PACKAGE
            }
            if (hasActionBarTab) return false

            var score = 0
            // 主信号1: 右上角搜索按钮 clickable=True des='搜索'
            val hasSearchBtn = AssistsCore.findByTags("android.widget.Button").any { node ->
                val des = node.contentDescription?.toString() ?: ""
                des == "搜索" && node.isClickable && node.packageName?.toString() == DOUYIN_PACKAGE
            }
            if (hasSearchBtn) score += 3

            // 主信号2: 顶部 推荐 tab 被选中
            val hasRecommendSelected = AssistsCore.findByTags("android.widget.TextView").any { node ->
                val des = node.contentDescription?.toString() ?: ""
                des.contains("已选中") && des.contains("推荐")
            }
            if (hasRecommendSelected) score += 2

            // 主信号3: 视频流 ViewPager
            val hasViewPager = AssistsCore.getAllNodes().any { node ->
                val cls = node.className?.toString() ?: ""
                val des = node.contentDescription?.toString() ?: ""
                (cls.contains("ViewPager") || cls.endsWith("ViewPager")) &&
                    des.contains("视频") && node.packageName?.toString() == DOUYIN_PACKAGE
            }
            if (hasViewPager) score += 2

            // 底部 首页 tab（text='首页'，表示当前在首页导航项）
            val hasHomeTabText = AssistsCore.findByTags("android.widget.TextView").any { node ->
                val txt = node.text?.toString()?.trim() ?: ""
                val des = node.contentDescription?.toString() ?: ""
                (txt == "首页" || des.contains("首页")) && node.packageName?.toString() == DOUYIN_PACKAGE
            }
            if (hasHomeTabText) score += 1

            System.out.println("isOnHomePage: score=$score searchBtn=$hasSearchBtn recommend=$hasRecommendSelected viewPager=$hasViewPager homeTab=$hasHomeTabText")
            return score >= 3
        }

        /**
         * 导航回抖音首页（最多 maxAttempts 次尝试）
         * 策略：先尝试点击底部导航"首页" tab，再依次按 back 键
         */
        fun navigateToHomePage(maxAttempts: Int = 5): Boolean {
            repeat(maxAttempts) { attempt ->
                if (isOnHomePage()) return true

                // 策略1: 找底部导航"首页"文字并手势点击
                val homeTabNode = AssistsCore.findByTags("android.widget.TextView").firstOrNull { node ->
                    val txt = node.text?.toString()?.trim() ?: ""
                    val des = node.contentDescription?.toString() ?: ""
                    (txt == "首页" || des.contains("首页")) && node.packageName?.toString() == DOUYIN_PACKAGE
                }
                if (homeTabNode != null) {
                    val b = homeTabNode.getBoundsInScreen()
                    if (b.width() > 0) {
                        val cx = b.centerX().toFloat()
                        val cy = b.centerY().toFloat()
                        System.out.println("navigateToHome: 点击首页tab($cx,$cy) attempt=${attempt+1}")
                        CoroutineWrapper.launch { AssistsCore.gestureClick(cx, cy) }
                        Thread.sleep(1200)
                        if (isOnHomePage()) return true
                    }
                }

                // 策略2: 按 back 键退出当前页面
                System.out.println("navigateToHome: 按back退出 attempt=${attempt+1}")
                AssistsCore.back()
                Thread.sleep(900)
            }
            return isOnHomePage()
        }

        /**
         * 判断当前是否在搜索输入页（点击搜索图标后，未执行搜索前）
         * 实测（搜索页面.xml）：
         *   主信号: className=EditText 页面唯一，最稳定
         *   排除信号: ActionBar$Tab 不存在（搜索结果页才有）
         */
        fun isOnSearchInputPage(): Boolean {
            val hasEditText = AssistsCore.findByTags("android.widget.EditText").any {
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            if (!hasEditText) return false
            // 搜索输入页：有 EditText 但没有"视频"/"综合" Button Tab（还没出结果）
            // 搜索结果页：有 EditText 且有"视频"/"综合" Button Tab
            val hasVideoTab = AssistsCore.findByTags("android.widget.Button").any {
                val t = it.text?.toString() ?: ""
                (t == "视频" || t == "综合") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            System.out.println("isOnSearchInputPage: EditText=$hasEditText videoTab=$hasVideoTab → isInput=${!hasVideoTab}")
            return !hasVideoTab
        }

        /**
         * 判断当前是否在搜索结果页
         * 实测（搜索结果页面.xml）：
         *   主信号: className 含 ActionBar+Tab（搜索结果 Tab 栏，最稳定）
         *   副信号: className=Button + text=视频/综合（android:id/text1）
         */
        fun isOnSearchResultPage(): Boolean {
            // 排除条件：用户主页有「粉丝」+「作品」tab 或「抖音号：」，才排除
            // 注意：视频详情页也有「粉丝」，所以不能仅凭「粉丝」排除，必须加「作品」
            val allTexts = AssistsCore.findByTags("android.widget.TextView")
                .mapNotNull { it.text?.toString()?.trim() }.filter { it.isNotEmpty() }
            val isProfilePage = allTexts.any { it == "粉丝" } &&
                    (allTexts.any { it == "作品" } || allTexts.any { it.contains("抖音号：") })
            if (isProfilePage) {
                System.out.println("isOnSearchResultPage: excluded (profile page detected)")
                return false
            }

            val hasActionBarTab = AssistsCore.getAllNodes().any {
                val cls = it.className?.toString() ?: ""
                cls.contains("ActionBar") && cls.contains("Tab") &&
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasVideoTab = AssistsCore.findByTags("android.widget.Button").any {
                val t = it.text?.toString() ?: ""
                (t == "视频" || t == "综合") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            // 排除：视频详情页（从搜索进来时顶部也有 ActionBarTab+videoTab，但有 back_btn 或 SeekBar）
            val hasBackBtn = AssistsCore.findByTags("android.widget.ImageView").any {
                val vid = it.viewIdResourceName?.toString() ?: ""
                val des = it.contentDescription?.toString() ?: ""
                vid.endsWith(":id/back_btn") && des == "返回" &&
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasSeekBar = AssistsCore.findByTags("android.widget.SeekBar").any {
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            System.out.println("isOnSearchResultPage: ActionBarTab=$hasActionBarTab videoTab=$hasVideoTab backBtn=$hasBackBtn seekBar=$hasSeekBar")
            // 真正的搜索结果页：ActionBarTab + videoTab 同时存在，且不是视频详情页
            return hasActionBarTab && hasVideoTab && !hasBackBtn && !hasSeekBar
        }

        /**
         * 判断当前是否在视频详情页
         * 实测（视频详情页面.xml）：
         *   主信号1: className=ImageView + viewId=id/back_btn + des='返回'（最强，视频详情页专属）
         *   主信号2: className=SeekBar（视频进度条，视频播放页特有）
         *   主信号3: className=EditText + hint 含"评论"（底部评论输入框）
         *   主信号4: className=LinearLayout + des 含"评论"+"按钮"（右侧评论按钮）
         *   排除信号: ActionBar$Tab（搜索结果页独有）
         */
        fun isOnVideoDetailPage(): Boolean {
            val hasBackBtn = AssistsCore.findByTags("android.widget.ImageView").any {
                val vid = it.viewIdResourceName?.toString() ?: ""
                val des = it.contentDescription?.toString() ?: ""
                vid.endsWith(":id/back_btn") && des == "返回" &&
                it.isClickable && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasSeekBar = AssistsCore.findByTags("android.widget.SeekBar").any {
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasCommentInput = AssistsCore.findByTags("android.widget.EditText").any {
                val hint = it.hintText?.toString() ?: ""
                hint.contains("评论") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasCommentBtn = AssistsCore.findByTags("android.widget.LinearLayout").any {
                val des = it.contentDescription?.toString() ?: ""
                des.contains("评论") && des.contains("按钮") &&
                it.isClickable && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasActionBarTab = AssistsCore.getAllNodes().any {
                val cls = it.className?.toString() ?: ""
                cls.contains("ActionBar") && cls.contains("Tab") &&
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val score = (if (hasBackBtn) 3 else 0) + (if (hasSeekBar) 2 else 0) +
                        (if (hasCommentInput) 2 else 0) + (if (hasCommentBtn) 2 else 0) -
                        (if (hasActionBarTab) 5 else 0)
            System.out.println("isOnVideoDetailPage: backBtn=$hasBackBtn seekBar=$hasSeekBar commentInput=$hasCommentInput commentBtn=$hasCommentBtn actionBarTab=$hasActionBarTab → score=$score")
            return score >= 2
        }

        /**
         * 点击搜索输入页内的"搜索"确认按钮（输入框右侧）
         * 实测（搜索页面.xml）：className=TextView + text='搜索' + des='搜索' + clickable=False
         *   → 必须 gestureClick，不能 performAction
         *   bounds=[1024,133,1260,287], center=(1142,210)
         */
        fun clickSearchConfirmButton(): Boolean {
            // 方式1: className=TextView + text=搜索 + des=搜索（双重语义，最稳定）
            var btn = AssistsCore.findByTags("android.widget.TextView").firstOrNull {
                val t = it.text?.toString() ?: ""
                val d = it.contentDescription?.toString() ?: ""
                t == "搜索" && d == "搜索" && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            System.out.println("clickSearchConfirmButton: 方式1(TextView+text=搜索+des=搜索) = ${btn != null}")

            // 方式2: className=TextView + text=搜索
            if (btn == null) {
                btn = AssistsCore.findByTags("android.widget.TextView").firstOrNull {
                    it.text?.toString() == "搜索" && it.packageName?.toString() == DOUYIN_PACKAGE
                }
                System.out.println("clickSearchConfirmButton: 方式2(TextView+text=搜索) = ${btn != null}")
            }

            // 方式3: viewId=id/4q8（混淆ID辅助）
            if (btn == null) {
                btn = AssistsCore.findById("com.ss.android.ugc.aweme:id/4q8").firstOrNull()
                System.out.println("clickSearchConfirmButton: 方式3(id/4q8) = ${btn != null}")
            }

            // 方式4: 全节点 des=搜索
            if (btn == null) {
                btn = AssistsCore.getAllNodes().firstOrNull {
                    it.contentDescription?.toString() == "搜索" &&
                    it.packageName?.toString() == DOUYIN_PACKAGE
                }
                System.out.println("clickSearchConfirmButton: 方式4(全节点des=搜索) = ${btn != null}")
            }

            if (btn != null) {
                val bounds = btn.getBoundsInScreen()
                val x = bounds.centerX().toFloat()
                val y = bounds.centerY().toFloat()
                System.out.println("clickSearchConfirmButton: gestureClick x=$x, y=$y（clickable=False，必须手势）")
                LogWrapper.logAppend("点击搜索确认按钮: ($x,$y)")
                CoroutineWrapper.launch { AssistsCore.gestureClick(x, y) }
                Thread.sleep(300)
                return true
            }

            // 方式5: 坐标兜底 center=(1142,210)/1260×2800
            val sw = ScreenUtils.getScreenWidth().toFloat()
            val sh = ScreenUtils.getScreenHeight().toFloat()
            val fx = sw * 0.906f; val fy = sh * 0.075f
            System.out.println("clickSearchConfirmButton: 方式5 坐标兜底 ($fx,$fy)")
            LogWrapper.logAppend("⚠️ 坐标兜底点击搜索确认按钮 ($fx,$fy)")
            CoroutineWrapper.launch { AssistsCore.gestureClick(fx, fy) }
            Thread.sleep(300)
            return true
        }

        /**
         * 判断当前是否在评论弹出面板
         * 实测（视频详情_评论弹出页面.xml）：
         *   主信号1: ImageView + viewId=id/back_btn + des='关闭'（评论区右上角关闭按钮）
         *            ← 与视频详情页 des='返回' 不同，评论区是 des='关闭'
         *   主信号2: TextView + text 含"条评论"（评论数标题，最稳定）
         *   主信号3: FrameLayout + viewId=id/fbp（评论条目容器）
         *   主信号4: EditText + hint='留下你的友善评论吧'
         */
        fun isOnCommentPanel(): Boolean {
            val hasCloseBtn = AssistsCore.findByTags("android.widget.ImageView").any {
                val vid = it.viewIdResourceName?.toString() ?: ""
                val des = it.contentDescription?.toString() ?: ""
                vid.endsWith(":id/back_btn") && des == "关闭" &&
                it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasCountTitle = AssistsCore.findByTags("android.widget.TextView").any {
                val t = it.text?.toString() ?: ""
                t.contains("条评论") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasCommentItem = AssistsCore.findByTags("android.widget.FrameLayout").any {
                val vid = it.viewIdResourceName?.toString() ?: ""
                vid.endsWith(":id/fbp") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val hasInput = AssistsCore.findByTags("android.widget.EditText").any {
                val hint = it.hintText?.toString() ?: ""
                hint.contains("评论") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val score = (if (hasCloseBtn) 3 else 0) + (if (hasCountTitle) 3 else 0) +
                        (if (hasCommentItem) 2 else 0) + (if (hasInput) 2 else 0)
            System.out.println("isOnCommentPanel: closeBtn=$hasCloseBtn countTitle=$hasCountTitle item=$hasCommentItem input=$hasInput → score=$score")
            return score >= 3
        }

        /**
         * 从评论面板读取评论总数，返回 -1 表示读取失败
         * 来源：className=TextView + text 格式 "XXX条评论"
         */
        fun getCommentCount(): Int {
            val node = AssistsCore.findByTags("android.widget.TextView").firstOrNull {
                val t = it.text?.toString() ?: ""
                t.contains("条评论") && it.packageName?.toString() == DOUYIN_PACKAGE
            }
            val text = node?.text?.toString() ?: return -1
            val raw = text.replace(",", "").replace("，", "").replace("条评论", "").trim()
            val num = if (raw.endsWith("万")) {
                (raw.dropLast(1).toDoubleOrNull()?.times(10000))?.toInt()
            } else {
                raw.toIntOrNull()
            }
            System.out.println("getCommentCount: '$text' → $num")
            return num ?: -1
        }

        fun handleNoHighIntentAndChooseNextStep(): Step {
            // 如果当前视频有高赞(>100赞)用户但私信不足3个，继续留在当前视频
            if (highLikedDmCountInPost in 1..2) {
                LogWrapper.logAppend("高赞用户已私信 $highLikedDmCountInPost 个（未满3个），继续找高赞用户...")
                commentPanelAlreadyOpen = true   // 评论区仍然打开着
                return Step.get(DouyinStepTag.FIND_COMMENT_USERS)
            }

            noHighIntentPostStreak++
            attemptsInCurrentPost = 0
            LogWrapper.logAppend("当前评论区无高意向/高赞用户（或已满3个），连续空跑帖子数: $noHighIntentPostStreak")

            if (noHighIntentPostStreak >= 3) {
                val nextKeyword = moveToNextKeyword()
                if (nextKeyword != null) {
                    LogWrapper.logAppend("切换到次关键词: ${nextKeyword.keyword}")
                    ConfigManager.recordSearchKeywordUsage(nextKeyword.id)
                    noHighIntentPostStreak = 0
                    return Step.get(DouyinStepTag.CHECK_HOME)
                }
            }

            return Step.get(DouyinStepTag.SWIPE_NEXT_POST)
        }

        fun getCurrentKeywordOrTop(): SearchKeyword? {
            val keywords = ConfigManager.getSortedSearchKeywords()
            if (keywords.isEmpty()) return null
            if (currentKeywordIndex !in keywords.indices) currentKeywordIndex = 0
            return keywords[currentKeywordIndex]
        }

        fun moveToNextKeyword(): SearchKeyword? {
            val keywords = ConfigManager.getSortedSearchKeywords()
            if (keywords.isEmpty()) return null
            if (currentKeywordIndex < keywords.size - 1) {
                currentKeywordIndex++
                return keywords[currentKeywordIndex]
            }
            return null
        }

    }

    override fun onImpl(collector: StepCollector) {
        // ========== 步骤0: 初始化配置（从配置后台同步）==========
        collector.next(DouyinStepTag.INIT_CONFIG) {
            LogWrapper.logAppend("========== 抖音私域获客流程 V2.0 启动 ==========")
            LogWrapper.logAppend("========== 步骤0: 初始化配置 ==========")
            // 配置后台服务器地址
            val testServerUrl = "http://42.194.205.164:8000"
            
            // 初始化配置管理器
            ConfigManager.init(testServerUrl)
            LogWrapper.logAppend("配置后台地址: $testServerUrl")
            LogWrapper.logAppend("SERVER_URL 变量值: $SERVER_URL")

            // 同步配置（使用阻塞方式等待完成）
            LogWrapper.logAppend("正在同步配置...")
            var configSynced = false
            
            val syncJob = CoroutineWrapper.launch {
                configSynced = ConfigManager.syncAll()
            }
            
            // 等待同步完成（最多10秒）
            var waitTime = 0
            while (!configSynced && waitTime < 10000) {
                Thread.sleep(500)
                waitTime += 500
            }

            if (configSynced) {
                LogWrapper.logAppend("✅ 配置同步成功")
                LogWrapper.logAppend(ConfigManager.getSummary())

                // 显示将要使用的配置
                val keyword = getCurrentKeywordOrTop()?.keyword
                val wechatId = ConfigManager.getWechatId()
                val allKeywords = ConfigManager.getAllSearchKeywords()
                
                LogWrapper.logAppend("📋 所有搜索关键词: ${allKeywords.joinToString(", ")}")
                LogWrapper.logAppend("🎯 当前搜索关键词: ${keyword ?: "未配置"}")
                LogWrapper.logAppend("💬 当前微信号: ${wechatId ?: "未配置"}")
                
                if (keyword == null) {
                    LogWrapper.logAppend("⚠️ 警告：未配置搜索关键词！")
                }
            } else {
                LogWrapper.logAppend("⚠️ 配置同步失败")
                LogWrapper.logAppend("请检查：")
                LogWrapper.logAppend("  1. SERVER_URL 是否正确: $SERVER_URL")
                LogWrapper.logAppend("  2. 手机和电脑是否在同一网络")
                LogWrapper.logAppend("  3. 配置后台是否正在运行")
                LogWrapper.logAppend("  4. 防火墙是否阻止了连接")
                LogWrapper.logAppend("❌ 无法连接到配置后台，流程终止")
                LogWrapper.logAppend("请运行 douyin-config-backend/start-with-ip.bat 启动配置后台")
                return@next Step.get(DouyinStepTag.FINISH)
            }

            return@next Step.get(DouyinStepTag.START)
        }

        collector.next(DouyinStepTag.START) {
            LogWrapper.logAppend("========== 开始执行自动化流程 ==========")
            LogWrapper.logAppend("当前包名: ${AssistsCore.getPackageName()}")

            // ====== 第一步：校验配置后台微信号 ======
            val wechatId = ConfigManager.getWechatId()
            if (wechatId == null || wechatId.isEmpty()) {
                LogWrapper.logAppend("❌ 配置后台未配置微信号，流程终止")
                LogWrapper.logAppend("请在配置后台填写微信号后重试")
                return@next Step.get(DouyinStepTag.FINISH)
            }
            LogWrapper.logAppend("微信号: $wechatId")

            return@next Step.get(DouyinStepTag.RISK_ASSESSMENT)
        }

        // ========== 步骤2: 账号风险评估（蓝色节点）==========
        collector.next(DouyinStepTag.RISK_ASSESSMENT) {
            LogWrapper.logAppend("=== 步骤2: 账号风险评估 ===")

            // 从配置后台获取风控参数
            val riskControl = ConfigManager.getRiskControl()
            val maxComments = riskControl?.maxCommentsPerDay ?: MAX_COMMENTS_PER_DAY
            val maxDm = riskControl?.maxDmPerDay ?: MAX_DM_PER_DAY

            // 检查各项风险指标
            val commentLimitOk = todayCommentCount < maxComments
            val dmLimitOk = todayDmCount < maxDm
            val commentIntervalOk = canComment()
            val dmIntervalOk = canSendDm()

            LogWrapper.logAppend("风险评估结果:")
            LogWrapper.logAppend("  - 评论次数: $todayCommentCount/$maxComments ${if (commentLimitOk) "✓" else "✗"}")
            LogWrapper.logAppend("  - 私信次数: $todayDmCount/$maxDm ${if (dmLimitOk) "✓" else "✗"}")
            LogWrapper.logAppend("  - 评论间隔: ${if (commentIntervalOk) "✓" else "✗"}")
            LogWrapper.logAppend("  - 私信间隔: ${if (dmIntervalOk) "✓" else "✗"}")

            riskAssessmentPassed = commentLimitOk && dmLimitOk

            if (!riskAssessmentPassed) {
                LogWrapper.logAppend("⚠️ 风险评估未通过，建议降低本次运行频次")
                return@next Step.get(DouyinStepTag.FINISH)
            }

            LogWrapper.logAppend("✅ 风险评估通过，开始执行自动化操作")
            return@next Step.get(DouyinStepTag.LAUNCH_DOUYIN)
        }

        // ========== 启动抖音 ==========
        collector.next(DouyinStepTag.LAUNCH_DOUYIN) {
            LogWrapper.logAppend("启动抖音 App...")
            Intent().apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                component =
                    ComponentName(DOUYIN_PACKAGE, "com.ss.android.ugc.aweme.main.MainActivity")
                AssistsService.instance?.startActivity(this)
            }
            CoroutineWrapper.launch {
                delay(3000)
            }
            return@next Step.get(DouyinStepTag.CHECK_HOME)
        }

        // ========== 检查当前状态并自动搜索 ===========
        collector.next(DouyinStepTag.CHECK_HOME) {
            // ---- 1. 确保抖音已打开 ----
            val packageName = AssistsCore.getPackageName()
            if (packageName != DOUYIN_PACKAGE) {
                LogWrapper.logAppend("❌ 未在抖音，正在打开...")
                Intent().apply {
                    action = Intent.ACTION_MAIN
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    component =
                        ComponentName(DOUYIN_PACKAGE, "com.ss.android.ugc.aweme.main.MainActivity")
                    AssistsService.instance?.startActivity(this)
                }
                Thread.sleep(3500)
            }
            LogWrapper.logAppend("✅ 已打开抖音")

            // ---- 2. 打印当前页面内容（调试用）----
            val pageTexts = AssistsCore.findByTags("android.widget.TextView")
                .mapNotNull { it.text?.toString()?.trim() }.filter { it.isNotEmpty() }
            LogWrapper.logAppend("当前页面文本: ${pageTexts.take(20).joinToString(" | ")}")

            // ---- 3. 如果已在搜索结果页，直接去找视频 ----
            if (isOnSearchResultPage()) {
                LogWrapper.logAppend("✅ 当前已在搜索结果页，直接进入找视频")
                Thread.sleep(800)
                return@next Step.get(DouyinStepTag.FIND_POSTS)
            }

            // ---- 4. 如果已在搜索输入页（有 EditText），直接输入关键词 ----
            val searchEditText = AssistsCore.findByTags("android.widget.EditText").firstOrNull()
            if (searchEditText != null) {
                LogWrapper.logAppend("✅ 检测到搜索输入框，准备填写关键词")

                // 获取关键词
                val topKeyword = getCurrentKeywordOrTop()
                if (topKeyword == null) {
                    LogWrapper.logAppend("❌ 未配置搜索关键词，流程终止")
                    return@next Step.get(DouyinStepTag.FINISH)
                }
                val keyword = topKeyword.keyword ?: ""
                LogWrapper.logAppend("关键词: $keyword")

                // 先点击输入框确保获得焦点
                val etBounds = searchEditText.getBoundsInScreen()
                CoroutineWrapper.launch { AssistsCore.gestureClick(etBounds.centerX().toFloat(), etBounds.centerY().toFloat()) }
                Thread.sleep(400)

                // 粘贴关键词
                searchEditText.paste(keyword)
                Thread.sleep(800)

                // 验证文字已上屏
                val inputText = searchEditText.text?.toString()?.trim() ?: ""
                if (inputText.isEmpty()) {
                    LogWrapper.logAppend("⚠️ 关键词未上屏，重试 paste...")
                    Thread.sleep(500)
                    searchEditText.paste(keyword)
                    Thread.sleep(800)
                }
                LogWrapper.logAppend("输入框内容: '${searchEditText.text?.toString()?.trim()}'")
                ConfigManager.recordSearchKeywordUsage(topKeyword.id)

                // 点击搜索确认按钮（使用 clickSearchConfirmButton 5层兜底）
                LogWrapper.logAppend("点击搜索确认按钮...")
                clickSearchConfirmButton()
                Thread.sleep(3000)   // 等待搜索结果加载

                // 验证是否已进入搜索结果页
                if (isOnSearchResultPage()) {
                    LogWrapper.logAppend("✅ 已进入搜索结果页")
                    return@next Step.get(DouyinStepTag.FIND_POSTS)
                }

                // 还在搜索输入页，说明第一次点击没生效，再试一次
                LogWrapper.logAppend("⚠️ 还未到搜索结果页，再次点击搜索确认按钮...")
                clickSearchConfirmButton()
                Thread.sleep(3500)

                if (isOnSearchResultPage()) {
                    LogWrapper.logAppend("✅ 第二次点击后已进入搜索结果页")
                } else {
                    LogWrapper.logAppend("⚠️ 仍未到搜索结果页，继续尝试 FIND_POSTS")
                }
                return@next Step.get(DouyinStepTag.FIND_POSTS)
            }

            // 不在搜索界面，需要先打开搜索
            // ---- 5. 确认当前在首页，不在首页则导航回首页 ----
            LogWrapper.logAppend("========== 确认在首页 ==========")
            val onHome = isOnHomePage()
            LogWrapper.logAppend("首页检测结果: $onHome")
            System.out.println("CHECK_HOME: isOnHomePage=$onHome")

            if (!onHome) {
                LogWrapper.logAppend("⚠️ 当前不在首页，正在导航回首页...")
                val backToHome = navigateToHomePage(maxAttempts = 6)
                LogWrapper.logAppend("导航首页结果: $backToHome")
                if (!backToHome) {
                    LogWrapper.logAppend("❌ 无法回到首页，重试 CHECK_HOME...")
                    Thread.sleep(1500)
                    return@next Step.get(DouyinStepTag.CHECK_HOME)
                }
                // 在首页等待页面稳定
                Thread.sleep(800)
            }

            LogWrapper.logAppend("✅ 确认在首页，开始查找搜索按钮")
            LogWrapper.logAppend("========== 打开搜索界面 ==========")
            System.out.println("========== 打开搜索界面 ==========")

            // 方式1: className=Button + des='搜索' + clickable=True（最稳定，实测首页XML确认）
            System.out.println("CHECK_HOME: 方式1 - className=Button+des=搜索+clickable")
            var searchButton = AssistsCore.findByTags("android.widget.Button").firstOrNull {
                val desc = it.contentDescription?.toString() ?: ""
                desc == "搜索" && it.isClickable && it.packageName?.toString() == DOUYIN_PACKAGE
            }

            // 方式2: className=Button + des 含"搜索"
            if (searchButton == null) {
                System.out.println("CHECK_HOME: 方式2 - className=Button+des含搜索")
                searchButton = AssistsCore.findByTags("android.widget.Button").firstOrNull {
                    val desc = it.contentDescription?.toString() ?: ""
                    desc.contains("搜索") && it.packageName?.toString() == DOUYIN_PACKAGE
                }
            }

            // 方式3: viewId=id/2a5（搜索图标内层，混淆ID辅助）
            if (searchButton == null) {
                System.out.println("CHECK_HOME: 方式3 - viewId=id/2a5")
                searchButton = AssistsCore.findById("com.ss.android.ugc.aweme:id/2a5").firstOrNull()
            }

            // 方式4: 全节点 des=搜索（最宽泛兜底）
            if (searchButton == null) {
                System.out.println("CHECK_HOME: 方式4 - 全节点des=搜索")
                searchButton = AssistsCore.getAllNodes().firstOrNull {
                    it.contentDescription?.toString() == "搜索" &&
                    it.packageName?.toString() == DOUYIN_PACKAGE
                }
            }

            System.out.println("CHECK_HOME: searchButton = ${searchButton != null}")

            // ---- 点击首页搜索按钮，进入搜索输入页 ----
            if (searchButton != null) {
                val bounds = searchButton.getBoundsInScreen()
                val x = bounds.centerX().toFloat()
                val y = bounds.centerY().toFloat()
                LogWrapper.logAppend("✅ 点击首页搜索按钮 ($x,$y)")
                CoroutineWrapper.launch { AssistsCore.gestureClick(x, y) }
            } else {
                // 坐标兜底：实测首页搜索按钮 center=(1164,212) / 1260×2800
                val sw = ScreenUtils.getScreenWidth().toFloat()
                val sh = ScreenUtils.getScreenHeight().toFloat()
                val fx = sw * 0.923f; val fy = sh * 0.076f
                LogWrapper.logAppend("⚠️ 未找到搜索按钮，坐标兜底 ($fx,$fy)")
                CoroutineWrapper.launch { AssistsCore.gestureClick(fx, fy) }
            }

            // 等待搜索输入页出现
            Thread.sleep(2000)

            // 验证：已进入搜索输入页则循环回 CHECK_HOME 处理输入；否则重试
            if (isOnSearchInputPage() || isOnSearchResultPage()) {
                LogWrapper.logAppend("✅ 已进入搜索页，重入 CHECK_HOME 继续处理")
            } else {
                LogWrapper.logAppend("⚠️ 点击后未进入搜索页，重试 CHECK_HOME")
            }
            return@next Step.get(DouyinStepTag.CHECK_HOME)
        }

        // 自动搜索步骤（保留兼容入口）
        collector.next(DouyinStepTag.SEARCH_START) {
            return@next Step.get(DouyinStepTag.CHECK_HOME)
        }

        collector.next(DouyinStepTag.INPUT_KEYWORD) {
            return@next Step.get(DouyinStepTag.CHECK_HOME)
        }

        collector.next(DouyinStepTag.CONFIRM_SEARCH) {
            return@next Step.get(DouyinStepTag.CHECK_HOME)
        }

        // ========== 步骤: 查找并进入帖子 ==========
        collector.next(DouyinStepTag.FIND_POSTS) {
                System.out.println("FIND_POSTS: 进入try块")
                try {
                    // 立即打印日志
                    System.out.println("========== FIND_POSTS 开始执行 ==========")
                    System.out.println("FIND_POSTS: 开始获取包名")
                    LogWrapper.logAppend("========== FIND_POSTS 开始执行 ==========")

                    // ====== 检查是否在抖音 ======
                    val currentPackage = AssistsCore.getPackageName()
                    System.out.println("FIND_POSTS: 当前包名=$currentPackage")
                    LogWrapper.logAppend("当前包名: $currentPackage")

                    System.out.println("FIND_POSTS: 检查包名完成，准备打开抖音")
                    if (currentPackage != DOUYIN_PACKAGE) {
                        LogWrapper.logAppend("❌ 当前不在抖音，正在打开...")
                        Intent().apply {
                            action = Intent.ACTION_MAIN
                            addCategory(Intent.CATEGORY_LAUNCHER)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            component = ComponentName(
                                DOUYIN_PACKAGE,
                                "com.ss.android.ugc.aweme.main.MainActivity"
                            )
                            AssistsService.instance?.startActivity(this)
                        }
                        CoroutineWrapper.launch { delay(3000) }
                        LogWrapper.logAppend("已打开抖音")
                    }

                    // 等待搜索结果加载
                    System.out.println("FIND_POSTS: 等待2秒...")
                    LogWrapper.logAppend("FIND_POSTS: 等待2秒...")
                    CoroutineWrapper.launch { delay(2000) }
                    System.out.println("FIND_POSTS: 等待完成")
                    LogWrapper.logAppend("FIND_POSTS: 等待完成")

                    // 显示搜索结果页面内容
                    System.out.println("========== 搜索结果页面 ==========")
                    LogWrapper.logAppend("========== 搜索结果页面 ==========")
                    val resultTexts = AssistsCore.findByTags("android.widget.TextView")
                    val resultSample = resultTexts.take(30).map { it.text?.toString()?.trim() }
                        .filter { !it.isNullOrEmpty() }.joinToString(" | ")
                    System.out.println("搜索结果: $resultSample")
                    LogWrapper.logAppend("搜索结果: $resultSample")

                    // 检查是否已经有视频tab按钮（说明已经在搜索结果页）
                    val hasVideoTab = AssistsCore.findById("android:id/text1").any {
                        it.text?.toString()?.contains("视频") == true
                    }

                    System.out.println("检测视频tab: hasVideoTab=$hasVideoTab")
                    LogWrapper.logAppend("检测视频tab: hasVideoTab=$hasVideoTab")

                    // 如果没有视频tab，说明还在搜索建议页面，需要点击建议
                    if (!hasVideoTab) {
                        System.out.println("未检测到视频tab，可能在搜索建议页面，点击第一个建议...")
                        LogWrapper.logAppend("未检测到视频tab，点击第一个建议...")

                        // 找到第一个合适的搜索建议文本
                        val firstSuggestion = resultTexts.firstOrNull {
                            val text = it.text?.toString()?.trim() ?: ""
                            text.isNotEmpty() &&
                                    text != "搜索" &&
                                    !text.contains("反馈") &&
                                    !text.contains("取消") &&
                                    !text.matches(Regex("\\d{2}:\\d{2}")) &&  // 排除时长格式 "01:33"
                                    !text.matches(Regex("\\d+小时前|\\d+天前|\\d+分钟前")) &&  // 排除时间
                                    text.length > 5  // 至少5个字符
                        }

                        if (firstSuggestion != null) {
                            val suggestionText = firstSuggestion.text.toString()
                            System.out.println("点击建议: $suggestionText")
                            LogWrapper.logAppend("点击建议: $suggestionText")
                            firstSuggestion.click()

                            // 同步等待搜索结果加载
                            System.out.println("等待5秒让搜索结果加载...")
                            Thread.sleep(5000)
                            System.out.println("等待完成，重新检查页面")

                            // 重新检查是否有视频tab
                            val hasVideoTabAfter = AssistsCore.findById("android:id/text1").any {
                                it.text?.toString()?.contains("视频") == true
                            }

                            if (!hasVideoTabAfter) {
                                System.out.println("⚠️ 点击后仍未检测到视频tab，重试")
                                LogWrapper.logAppend("⚠️ 点击后仍未检测到视频tab，重试")
                                return@next Step.get(DouyinStepTag.FIND_POSTS)
                            } else {
                                System.out.println("✅ 已进入搜索结果页，继续执行")
                                LogWrapper.logAppend("✅ 已进入搜索结果页，继续执行")
                            }
                        } else {
                            System.out.println("⚠️ 未找到合适的搜索建议")
                            LogWrapper.logAppend("⚠️ 未找到合适的搜索建议")
                            return@next Step.get(DouyinStepTag.FIND_POSTS)
                        }
                    } else {
                        System.out.println("✅ 已在搜索结果页（检测到视频tab）")
                        LogWrapper.logAppend("✅ 已在搜索结果页（检测到视频tab）")
                    }

                    // 打印完整节点树用于调试
                    System.out.println("========== FIND_POSTS dump节点树 ==========")
                    LogWrapper.logAppend("========== FIND_POSTS 第${it.repeatCount + 1}次执行，dump节点树 ==========")
                    dumpNodeTree(6)
                    System.out.println("========== dump节点树完成 ==========")

                    // ====== 步骤1: 检查并点击"视频"Tab ======
                    System.out.println("====== 步骤1: 检查视频Tab ======")
                    LogWrapper.logAppend("检查【视频】Tab状态...")

                    // 实测（搜索结果页面.xml）：
                    //   外层 Tab 容器：className=ActionBar$Tab（clickable=True）→ 最稳定点击目标
                    //   内层文字标签：className=Button + viewId=android:id/text1（clickable=False）→ 读取文字/选中状态

                    // 优先用 className=Button + text=视频（系统级类型，最稳定）
                    val tabButtons = AssistsCore.findByTags("android.widget.Button").filter {
                        it.packageName?.toString() == DOUYIN_PACKAGE
                    }
                    // 兜底：android:id/text1
                    val tabByTextId = if (tabButtons.isEmpty()) AssistsCore.findById("android:id/text1") else emptyList()
                    val videoTabLabel = tabButtons.firstOrNull { it.text?.toString() == "视频" }
                        ?: tabByTextId.firstOrNull { it.text?.toString() == "视频" }
                    val isVideoTabSelected = videoTabLabel?.isSelected() == true

                    tabButtons.forEachIndexed { i, btn ->
                        System.out.println("Tab[$i]: className=Button text='${btn.text}' selected=${btn.isSelected()}")
                    }
                    System.out.println("视频Tab isSelected=$isVideoTabSelected node=${videoTabLabel != null}")
                    LogWrapper.logAppend("视频Tab selected=$isVideoTabSelected")

                    if (!isVideoTabSelected) {
                        if (videoTabLabel != null) {
                            // className=Button 节点 clickable=False → gestureClick 触发外层 ActionBar$Tab
                            val b = videoTabLabel.getBoundsInScreen()
                            val x = b.centerX().toFloat(); val y = b.centerY().toFloat()
                            LogWrapper.logAppend("点击视频Tab (Button节点坐标): ($x,$y)")
                            CoroutineWrapper.launch { AssistsCore.gestureClick(x, y) }
                            Thread.sleep(2000)
                        } else {
                            // 兜底1: 找 ActionBar$Tab 中包含"视频"子节点的那个
                            val actionBarTabs = AssistsCore.getAllNodes().filter {
                                val cls = it.className?.toString() ?: ""
                                cls.contains("ActionBar") && cls.contains("Tab") &&
                                it.isClickable && it.packageName?.toString() == DOUYIN_PACKAGE
                            }
                            val videoActionBarTab = actionBarTabs.firstOrNull { tab ->
                                (0 until tab.childCount).any { i -> tab.getChild(i)?.text?.toString() == "视频" }
                            }
                            if (videoActionBarTab != null) {
                                val b = videoActionBarTab.getBoundsInScreen()
                                LogWrapper.logAppend("ActionBar\$Tab点击视频Tab: (${b.centerX()},${b.centerY()})")
                                CoroutineWrapper.launch { AssistsCore.gestureClick(b.centerX().toFloat(), b.centerY().toFloat()) }
                                Thread.sleep(2000)
                            } else {
                                // 兜底2: findByText
                                val node = AssistsCore.findByText("视频").firstOrNull { it.packageName?.toString() == DOUYIN_PACKAGE }
                                if (node != null) {
                                    val b = node.getBoundsInScreen()
                                    CoroutineWrapper.launch { AssistsCore.gestureClick(b.centerX().toFloat(), b.centerY().toFloat()) }
                                    Thread.sleep(2000)
                                } else {
                                    // 兜底3: 坐标 — 视频Tab实测 center=(333,364)，基于1260×2800
                                    val sw = ScreenUtils.getScreenWidth().toFloat()
                                    val sh = ScreenUtils.getScreenHeight().toFloat()
                                    LogWrapper.logAppend("坐标兜底点击视频Tab")
                                    CoroutineWrapper.launch { AssistsCore.gestureClick(sw * 0.264f, sh * 0.130f) }
                                    Thread.sleep(2000)
                                }
                            }
                        }
                    } else {
                        LogWrapper.logAppend("✅ 视频Tab已选中，跳过点击")
                        Thread.sleep(500)
                    }

                    System.out.println("视频Tab检查完成，继续查找视频列表")

                    // ====== 步骤2: 等待视频列表加载并点击第一个视频 ======
                    System.out.println("====== 步骤2: 查找并点击视频内容 ======")
                    LogWrapper.logAppend("等待视频列表加载...")

                    Thread.sleep(2000)

                    System.out.println("开始查找视频列表项...")
                    LogWrapper.logAppend("查找视频列表项...")

                    val screenWidth = ScreenUtils.getScreenWidth()
                    val screenHeight = ScreenUtils.getScreenHeight()
                    val topBarHeight = screenHeight * 0.16f  // Tab栏底部约16%
                    val bottomBarHeight = screenHeight * 0.1f

                    var videoItems = mutableListOf<AccessibilityNodeInfo>()

                    // 方式1: className=LinearLayout + 尺寸范围 + viewId 含 de3（最精准）
                    // 实测（搜索结果页面.xml）：viewId=id/de3, className=LinearLayout, clickable=True
                    System.out.println("方式1: className=LinearLayout+de3/size...")
                    val de3Items = AssistsCore.findByTags("android.widget.LinearLayout").filter {
                        val b = it.getBoundsInScreen()
                        val vid = it.viewIdResourceName?.toString() ?: ""
                        it.isClickable && b.top > topBarHeight &&
                        b.width() in 400..700 && b.height() in 600..1600 &&
                        (vid.endsWith(":id/de3") || (b.width() in 450..650 && b.height() in 700..1500))
                    }
                    System.out.println("方式1找到 ${de3Items.size} 个")
                    videoItems.addAll(de3Items)

                    // 方式2: className=View + viewId 含 q0v（封面点击热区）
                    if (videoItems.isEmpty()) {
                        System.out.println("方式2: className=View+q0v/size...")
                        val q0vItems = AssistsCore.findByTags("android.view.View").filter {
                            val b = it.getBoundsInScreen()
                            val vid = it.viewIdResourceName?.toString() ?: ""
                            it.isClickable && b.top > topBarHeight &&
                            b.width() in 400..700 && b.height() in 400..1000 &&
                            (vid.endsWith(":id/q0v") || (b.width() in 450..650 && b.height() in 500..900))
                        }
                        System.out.println("方式2找到 ${q0vItems.size} 个")
                        videoItems.addAll(q0vItems)
                    }

                    // 方式3: className=ViewGroup 尺寸过滤（兼容兜底）
                    if (videoItems.isEmpty()) {
                        System.out.println("方式3: className=ViewGroup 尺寸过滤...")
                        val viewGroupVideos = AssistsCore.findByTags("android.view.ViewGroup").filter {
                            val b = it.getBoundsInScreen()
                            it.packageName?.toString() == DOUYIN_PACKAGE &&
                            b.width() in 400..700 && b.height() in 600..1000 &&
                            b.top > topBarHeight && b.bottom < screenHeight - bottomBarHeight && b.left < 100
                        }
                        System.out.println("方式3找到 ${viewGroupVideos.size} 个")
                        videoItems.addAll(viewGroupVideos)
                    }

                    videoItems.take(3).forEachIndexed { i, item ->
                        val b = item.getBoundsInScreen()
                        System.out.println("视频项[$i]: class=${item.className?.toString()?.substringAfterLast('.')} viewId=${item.viewIdResourceName} top=${b.top} w=${b.width()} h=${b.height()}")
                    }

                    if (videoItems.isNotEmpty()) {
                        // 按Y坐标排序，选择最上面的
                        val sortedItems = videoItems.sortedBy { it.getBoundsInScreen().top }
                        val firstVideo = sortedItems.first()
                        val bounds = firstVideo.getBoundsInScreen()

                        // 点击视频的上半部分中心区域，避开底部的文字和按钮
                        val x = bounds.centerX().toFloat()
                        val y = (bounds.top + bounds.height() * 0.35f).toFloat()

                        LogWrapper.logAppend("✅ 准备点击第一个视频")
                        LogWrapper.logAppend("视频bounds: $bounds")
                        LogWrapper.logAppend("点击坐标: x=$x, y=$y")
                        System.out.println("✅ 点击视频: x=$x, y=$y, bounds=$bounds")

                        CoroutineWrapper.launch {
                            AssistsCore.gestureClick(x, y)
                        }
                        Thread.sleep(3000)  // 同步等待
                        LogWrapper.logAppend("✅ 已点击视频内容区域，等待视频详情页加载...")
                    } else {
                        // 方法4: 最终备用方案 - 直接点击屏幕中部区域
                        LogWrapper.logAppend("⚠️ 所有方式都未找到视频项，使用坐标点击")
                        System.out.println("⚠️ 使用备用方案：坐标点击")

                        // 点击屏幕左上区域的视频缩略图
                        // 抖音搜索结果页：视频缩略图在上半部分，用户信息在下半部分
                        val clickX = (screenWidth * 0.25f).toFloat()  // 屏幕25%位置（左侧视频列）
                        val clickY = (screenHeight * 0.35f).toFloat()  // 屏幕35%位置（上半部分，避开tab栏）

                        LogWrapper.logAppend("备用方案：点击屏幕位置: x=$clickX, y=$clickY")
                        System.out.println("备用方案：点击 x=$clickX, y=$clickY")

                        CoroutineWrapper.launch {
                            AssistsCore.gestureClick(clickX, clickY)
                        }
                        Thread.sleep(3000)  // 同步等待

                        // 检查是否进入了视频详情页
                        Thread.sleep(1000)
                        val afterClickTexts = AssistsCore.findByTags("android.widget.TextView")
                        val afterClickSample =
                            afterClickTexts.take(20).map { it.text?.toString()?.trim() }
                                .filter { !it.isNullOrEmpty() }.joinToString(" | ")
                        System.out.println("点击后页面内容: $afterClickSample")
                        LogWrapper.logAppend("点击后页面内容: $afterClickSample")

                        // 检查是否有视频详情页的特征（评论、分享等按钮）
                        val hasVideoDetail = afterClickTexts.any {
                            val text = it.text?.toString() ?: ""
                            text.contains("评论") || text.contains("分享") || text.contains("收藏")
                        }

                        if (!hasVideoDetail) {
                            System.out.println("⚠️ 未进入视频详情页，可能点击位置不对，尝试其他位置")
                            LogWrapper.logAppend("⚠️ 未进入视频详情页，尝试点击右侧视频")

                            // 尝试点击右侧视频（抖音是2列布局）
                            val clickX2 = (screenWidth * 0.75f).toFloat()  // 屏幕75%位置（右侧视频列）
                            val clickY2 = (screenHeight * 0.35f).toFloat()
                            System.out.println("尝试点击右侧: x=$clickX2, y=$clickY2")
                            CoroutineWrapper.launch {
                                AssistsCore.gestureClick(clickX2, clickY2)
                            }
                            Thread.sleep(3000)
                        }

                        LogWrapper.logAppend("✅ 已点击屏幕视频区域")
                    }

                    LogWrapper.logAppend("✅ 视频点击完成，进入评论查找步骤...")

                    return@next Step.get(DouyinStepTag.FIND_COMMENT_USERS)

                } catch (e: Exception) {
                    System.out.println("FIND_POSTS 异常: ${e.message}")
                    LogWrapper.logAppend("FIND_POSTS 异常: ${e.message}")
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_USERS)
                }
            }

            // ========== 步骤4: 查找评论/点赞用户（蓝色节点 - 核心）==========
            collector.next(DouyinStepTag.FIND_COMMENT_USERS) {
                LogWrapper.logAppend("=== 步骤4: 点击评论按钮 ===")

                // ====== 检查是否在抖音 ======
                val currentPackage = AssistsCore.getPackageName()
                System.out.println("FIND_COMMENT_USERS: 当前包名=$currentPackage")
                LogWrapper.logAppend("FIND_COMMENT_USERS: 当前包名=$currentPackage")
                if (currentPackage != DOUYIN_PACKAGE) {
                    LogWrapper.logAppend("❌ 当前不在抖音，返回搜索页面")
                    return@next Step.get(DouyinStepTag.CHECK_HOME)
                }

                // ====== 检查当前页面状态 ======
                // 正确流程：FIND_COMMENT_USERS 只会从「帖子详情页」或「上划后的新视频详情页」进入
                // 不应该出现「搜索结果页」或「用户主页」的情况，若出现则是异常，做最小处理后继续
                System.out.println("FIND_COMMENT_USERS: 检查当前页面状态...")
                val allTexts = AssistsCore.findByTags("android.widget.TextView")
                val textSample = allTexts.take(30).map { it.text?.toString()?.trim() }
                    .filter { !it.isNullOrEmpty() }.joinToString(" | ")
                System.out.println("FIND_COMMENT_USERS: 当前页面内容: $textSample")
                val allTextValues = allTexts.mapNotNull { it.text?.toString()?.trim() }.filter { it.isNotEmpty() }

                // 异常1: 误入私信会话页 → 直接上划下一个视频
                if (isLikelyDmConversationPage(allTextValues)) {
                    LogWrapper.logAppend("⚠️ 当前在私信会话页，回退后刷下一个视频")
                    AssistsCore.back()
                    Thread.sleep(800)
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }

                // 异常2: 真正的搜索结果页（用 ActionBar$Tab 判断，避免帖子详情页因顶部搜索栏被误判）
                // 帖子详情页不含 ActionBar$Tab，搜索结果页才有
                if (isOnSearchResultPage()) {
                    LogWrapper.logAppend("⚠️ 当前在搜索结果页（不应出现），重新选一个视频")
                    return@next Step.get(DouyinStepTag.FIND_POSTS)
                }

                // 异常3: 误点了视频作者头像进了用户主页 → 退回帖子详情重新点评论
                if (detectCurrentPageKind() == PageKind.PROFILE) {
                    LogWrapper.logAppend("⚠️ 在用户主页（误点作者头像），退回帖子详情重新打开评论区")
                    AssistsCore.back()
                    Thread.sleep(1000)
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_USERS)
                }

                System.out.println("FIND_COMMENT_USERS: ✅ 在帖子详情页，准备打开评论")
                LogWrapper.logAppend("在帖子详情页查找评论...")

                // ====== 轮询等待评论按钮出现（页面加载中节点可能还未就绪）======
                // viewId=id/eve 是抖音评论按钮容器的固定 ID，isVisibleToUser=True 表示当前视频
                val screenWidth = ScreenUtils.getScreenWidth()
                val screenHeight = ScreenUtils.getScreenHeight()
                val sw2 = screenWidth.toFloat()
                val sh2 = screenHeight.toFloat()

                LogWrapper.logAppend("轮询等待评论按钮(id/eve)出现，最多5秒...")
                var stableCommentBtn: android.view.accessibility.AccessibilityNodeInfo? = null
                val waitStart = System.currentTimeMillis()
                while (System.currentTimeMillis() - waitStart < 5000) {
                    stableCommentBtn = AssistsCore.findByTags("android.widget.LinearLayout").firstOrNull {
                        val vid = it.viewIdResourceName?.toString() ?: ""
                        val des = it.contentDescription?.toString() ?: ""
                        val b = it.getBoundsInScreen()
                        val cx = b.centerX().toFloat(); val cy = b.centerY().toFloat()
                        vid.endsWith(":id/eve") &&
                        des.contains("评论") &&
                        it.isVisibleToUser &&
                        it.packageName?.toString() == DOUYIN_PACKAGE &&
                        cx > sw2 * 0.6f && cy > sh2 * 0.3f && cy < sh2 * 0.9f && cy > 0
                    }
                    if (stableCommentBtn != null) {
                        LogWrapper.logAppend("✅ 评论按钮已就绪 (等待${System.currentTimeMillis() - waitStart}ms)")
                        break
                    }
                    Thread.sleep(400)
                }

                if (stableCommentBtn == null) {
                    LogWrapper.logAppend("⚠️ 5秒内未检测到评论按钮(id/eve)，尝试兜底模式")
                }

                var commentClicked = false

                Thread.sleep(200)
                LogWrapper.logAppend("========== 智能查找评论按钮 ==========")
                System.out.println("========== 智能查找评论按钮 ==========")

                // 如果 flag 明确标记「评论区已打开」（由 REVIEW_COMMENT_PANEL 设置），
                // 跳过点击评论按钮，避免在评论区内误点底部输入框
                // 注意：刷下一个视频(SWIPE_NEXT_POST)后 flag 为 false，必须重新点按钮打开评论区
                if (commentPanelAlreadyOpen) {
                    LogWrapper.logAppend("✅ 评论区已打开（flag=true），跳过点击评论按钮，直接扫描")
                    commentClicked = true
                    commentPanelAlreadyOpen = false   // 用完即清
                }

                val sw = ScreenUtils.getScreenWidth().toFloat()
                val sh = ScreenUtils.getScreenHeight().toFloat()

                // 评论按钮在屏幕右侧中部：x > 60%屏宽，y 在屏幕 30%~90% 之间，且 y > 0
                fun isVisibleCommentBtnBounds(b: android.graphics.Rect): Boolean {
                    val cx = b.centerX().toFloat()
                    val cy = b.centerY().toFloat()
                    val visible = cx > sw * 0.6f && cy > sh * 0.3f && cy < sh * 0.9f && cy > 0
                    if (!visible) LogWrapper.logAppend("⚠️ 坐标越界，跳过: ($cx,$cy)")
                    return visible
                }

                // 模式1: 直接使用轮询预取到的 id/eve 节点（最可靠）
                if (stableCommentBtn != null) {
                    val b = stableCommentBtn.getBoundsInScreen()
                    val x = b.centerX().toFloat(); val y = b.centerY().toFloat()
                    LogWrapper.logAppend("✅ 模式1: id/eve 预取节点 des='${stableCommentBtn.contentDescription}', 点击 ($x,$y)")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(x, y) }
                    commentClicked = true
                    Thread.sleep(300)
                }

                // 模式2: viewId=id/epk + className=ImageView + des含"评论"
                //   + isVisibleToUser=True（图标节点，需gestureClick）
                if (!commentClicked) {
                    System.out.println("模式2: id/epk ImageView des含评论 isVisible...")
                    val epkNode = AssistsCore.findByTags("android.widget.ImageView").firstOrNull {
                        val vid = it.viewIdResourceName?.toString() ?: ""
                        val des = it.contentDescription?.toString() ?: ""
                        vid.endsWith(":id/epk") && des.contains("评论") &&
                        it.isVisibleToUser && it.packageName?.toString() == DOUYIN_PACKAGE &&
                        isVisibleCommentBtnBounds(it.getBoundsInScreen())
                    }
                    if (epkNode != null) {
                        val b = epkNode.getBoundsInScreen()
                        LogWrapper.logAppend("✅ 模式2: id/epk des='${epkNode.contentDescription}', 点击 (${b.centerX()},${b.centerY()})")
                        CoroutineWrapper.launch { AssistsCore.gestureClick(b.centerX().toFloat(), b.centerY().toFloat()) }
                        commentClicked = true
                        Thread.sleep(300)
                    }
                }

                // 模式3: 全节点 des含"评论"+"按钮" + isVisibleToUser + 排除EditText + 坐标验证
                if (!commentClicked) {
                    System.out.println("模式3: 全节点des含'评论'+'按钮' isVisible + 坐标验证...")
                    val commentByDesc = AssistsCore.getAllNodes().firstOrNull {
                        val des = it.contentDescription?.toString() ?: ""
                        val cls = it.className?.toString() ?: ""
                        des.contains("评论") && des.contains("按钮") &&
                        !cls.contains("EditText") &&
                        it.isVisibleToUser && it.packageName?.toString() == DOUYIN_PACKAGE &&
                        isVisibleCommentBtnBounds(it.getBoundsInScreen())
                    }
                    if (commentByDesc != null) {
                        val b = commentByDesc.getBoundsInScreen()
                        LogWrapper.logAppend("✅ 模式3: des='${commentByDesc.contentDescription}', 点击 (${b.centerX()},${b.centerY()})")
                        CoroutineWrapper.launch { AssistsCore.gestureClick(b.centerX().toFloat(), b.centerY().toFloat()) }
                        commentClicked = true
                        Thread.sleep(300)
                    }
                }

                // 模式4: 坐标兜底 — 实测评论按钮 center=(1155,1824)，基于1260×2800
                if (!commentClicked) {
                    System.out.println("模式4: 坐标兜底")
                    LogWrapper.logAppend("⚠️ 模式4: 坐标兜底点击评论按钮")
                    val fx = sw * 0.916f; val fy = sh * 0.651f
                    CoroutineWrapper.launch { AssistsCore.gestureClick(fx, fy) }
                    commentClicked = true
                    Thread.sleep(300)
                }


                if (commentClicked) {
                    LogWrapper.logAppend("✅ 评论按钮点击完成")
                    System.out.println("✅ 评论按钮点击完成")
                } else {
                    LogWrapper.logAppend("❌ 评论按钮点击失败")
                    System.out.println("❌ 评论按钮点击失败")
                }

                // ====== 等待评论区真正打开（用 isOnCommentPanel() 验证）======
                System.out.println("等待评论区加载...")
                LogWrapper.logAppend("等待评论区加载...")

                val commentLoaded = waitForCondition(timeout = 5000, checkInterval = 500) {
                    val opened = isOnCommentPanel()
                    if (opened) System.out.println("✅ isOnCommentPanel=true，评论区已打开")
                    opened
                }

                if (commentLoaded) {
                    LogWrapper.logAppend("✅ 评论区加载完成")
                    System.out.println("✅ 评论区加载完成")
                } else {
                    LogWrapper.logAppend("⚠️ 评论区加载超时，重试点击评论按钮...")
                    System.out.println("⚠️ 评论区加载超时，使用坐标兜底重试...")
                    val fx = sw * 0.916f; val fy = sh * 0.651f
                    CoroutineWrapper.launch { AssistsCore.gestureClick(fx, fy) }
                    Thread.sleep(2000)
                }

                // 尝试向上滑动一下，确保评论区内容可见
                System.out.println("向上滑动评论区，确保内容可见...")

                // 带随机偏移的滑动（使用前面已声明的screenWidth和screenHeight）
                val swipeStartX = screenWidth / 2f + Random.nextInt(-50, 50)
                val swipeStartY = screenHeight * 0.8f
                val swipeEndY = screenHeight * 0.4f
                val swipeDuration = Random.nextLong(300, 500)

                CoroutineWrapper.launch {
                    AssistsCore.gesture(
                        floatArrayOf(swipeStartX, swipeStartY),
                        floatArrayOf(swipeStartX, swipeEndY),
                        0L,
                        swipeDuration
                    )
                }
                Thread.sleep(1000)

                // ====== 实时获取页面截图和元素位置 ======
                LogWrapper.logAppend("========== 实时获取页面信息 ==========")
                System.out.println("========== 实时获取页面信息 ==========")

                // 打印所有节点类型，帮助调试
                System.out.println("========== 打印所有节点类型 ==========")
                val allNodesDebug = mutableListOf<AccessibilityNodeInfo>()
                allNodesDebug.addAll(AssistsCore.findByTags("android.widget.Button"))
                allNodesDebug.addAll(AssistsCore.findByTags("android.widget.ImageView"))
                allNodesDebug.addAll(AssistsCore.findByTags("android.widget.ImageButton"))
                allNodesDebug.addAll(AssistsCore.findByTags("android.view.View"))
                allNodesDebug.addAll(AssistsCore.findByTags("android.widget.TextView"))

                System.out.println("总共找到 ${allNodesDebug.size} 个节点")

                // 打印所有可能是头像的节点（放宽条件）
                System.out.println("========== 打印所有可能的头像节点 ==========")
                allNodesDebug.forEachIndexed { index, node ->
                    val className = node.className?.toString() ?: "null"
                    val desc = node.contentDescription?.toString() ?: ""
                    val bounds = node.getBoundsInScreen()
                    val isClickable = node.isClickable
                    val text = if (node is android.view.accessibility.AccessibilityNodeInfo) {
                        node.text?.toString() ?: ""
                    } else ""

                    // 打印所有可能是头像的节点：
                    // 1. 左侧（left < 400）
                    // 2. 尺寸在50-250之间
                    // 3. 高度为正数
                    // 4. 或者contentDescription包含"头像"
                    if ((bounds.left < 400 && bounds.width() in 50..250 && bounds.height() in 50..250 && bounds.height() > 0) ||
                        desc.contains("头像")
                    ) {
                        val info =
                            "可能的头像[$index]: class=$className, desc=\"$desc\", text=\"$text\", clickable=$isClickable, bounds=(${bounds.left},${bounds.top},${bounds.width()}x${bounds.height()})"
                        System.out.println(info)
                        LogWrapper.logAppend(info)
                    }
                }

                // 打印所有文本节点（评论内容）
                System.out.println("========== 打印评论区文本内容 ==========")
                val allTextNodes = AssistsCore.findByTags("android.widget.TextView")
                allTextNodes.take(30).forEachIndexed { index, node ->
                    val text = node.text?.toString()?.trim() ?: ""
                    val bounds = node.getBoundsInScreen()
                    if (text.isNotEmpty() && text.length > 2 && text.length < 100) {
                        System.out.println("文本[$index]: \"$text\", bounds=(${bounds.left},${bounds.top})")
                    }
                }

                // 尝试获取截图保存到文件（方便调试）
                try {
                    val screenshot = com.ven.assists.AssistsCore.takeScreenshot()
                    if (screenshot != null) {
                        val fileName = "douyin_comment_${System.currentTimeMillis()}.png"
                        val file = java.io.File(
                            com.blankj.utilcode.util.PathUtils.getInternalAppFilesPath(),
                            fileName
                        )
                        file.outputStream().use { out ->
                            screenshot.compress(
                                android.graphics.Bitmap.CompressFormat.PNG,
                                100,
                                out
                            )
                        }
                        LogWrapper.logAppend("📸 截图已保存: $fileName")
                        System.out.println("📸 截图已保存: $fileName")
                        screenshot.recycle()
                    }
                } catch (e: Exception) {
                    LogWrapper.logAppend("⚠️ 截图失败: ${e.message}")
                }

                // 查找评论列表 - 先找评论相关的容器
                val allTextViews = com.ven.assists.AssistsCore.findByTags("android.widget.TextView")

                // 获取所有ImageView用于查找头像
                val allImageViews = AssistsCore.findByTags("android.widget.ImageView")

                // 打印所有可见的ImageView位置（用于找头像）
                LogWrapper.logAppend("--- 所有ImageView (可能包含头像) ---")
                allImageViews.take(20).forEach { img ->
                    val bounds = img.getBoundsInScreen()
                    if (bounds.width() in 30..150 && bounds.height() in 30..150 && bounds.left in 1..500) {
                        LogWrapper.logAppend("ImageView: left=${bounds.left}, top=${bounds.top}, w=${bounds.width()}, h=${bounds.height()}")
                    }
                }

                LogWrapper.logAppend("========== 评论区域内容 ==========")
                val allTextViewsNow = AssistsCore.findByTags("android.widget.TextView")

                // 更宽松的评论检测 - 检查是否有类似评论的内容
                val commentNodes = allTextViewsNow.filter {
                    val text = it.text?.toString()?.trim() ?: ""
                    // 评论通常是2-200个字符，排除明显的按钮文字
                    text.length in 2..200 &&
                            !text.contains("关注") &&
                            !text.contains("粉丝") &&
                            !text.contains("获赞") &&
                            !text.contains("收藏") &&
                            !text.contains("分享")
                }

                LogWrapper.logAppend("找到 ${commentNodes.size} 个可能的评论元素")

                // 打印所有文本内容帮助调试
                LogWrapper.logAppend("--- 当前页面所有文本 ---")
                allTextViewsNow.take(30).forEach { tv ->
                    val text = tv.text?.toString()?.trim() ?: ""
                    if (text.isNotEmpty() && text.length < 50) {
                        LogWrapper.logAppend("文本: $text")
                    }
                }

                // 判断是否真正打开了评论面板
                // 抖音评论面板底部有输入框，或者有评论列表
                val hasCommentInput = allTextViewsNow.any {
                    it.text?.toString()?.contains("评论") == true &&
                            it.getBoundsInScreen().bottom > ScreenUtils.getScreenHeight() / 2
                }

                LogWrapper.logAppend("是否有评论输入框: $hasCommentInput")

                if (commentNodes.isNotEmpty() || hasCommentInput || isOnCommentPanel()) {
                    LogWrapper.logAppend("✅ 已打开评论区")

                    // 评论自动化流程：先发顶层评论，再找高意向用户回复
                    return@next if (!hasPostedCommentInPost) {
                        LogWrapper.logAppend("→ 跳转 POST_COMMENT：发布顶层评论")
                        Step.get(DouyinStepTag.POST_COMMENT)
                    } else {
                        LogWrapper.logAppend("→ 跳转 FIND_COMMENT_TARGETS：扫描高意向用户")
                        Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                    }

                    // ====== 遍历评论，找到高意向的 ======
                    LogWrapper.logAppend("========== 开始分析评论（结构化方式）==========")

                    // 高意向关键词
                    val highIntentKeywords = listOf(
                        "创业", "想做", "加微信", "微信", "合作", "引流",
                        "变现", "赚钱", "项目", "考察", "了解", "咨询",
                        "+V", "微信号", "私聊", "怎么做", "求带", "学习",
                        "副业", "兼职", "搞钱", "教教", "求教"
                    )

                    // 数据结构：完整的评论信息
                    data class CommentItem(
                        val avatar: android.view.accessibility.AccessibilityNodeInfo?,  // 头像节点
                        val username: String,           // 用户名
                        val content: String,            // 评论内容
                        val likeCount: Int,             // 点赞数
                        val intentScore: Int,           // 意向分数
                        val avatarBounds: android.graphics.Rect?,  // 头像位置
                        val contentBounds: android.graphics.Rect   // 内容位置
                    )

                    /**
                     * 获取评论区的结构化数据 - 应用AccessibilityUtil.kt设计模式
                     *
                     * 设计模式应用：
                     * 1. 多模式匹配 - 同时匹配text和desc提高成功率
                     * 2. 智能点击策略 - 父节点/子节点/手势多重保障
                     * 3. 超时控制 - 灵活等待不浪费时间
                     * 4. 防检测设计 - 随机偏移、随机时长
                     *
                     * 抖音评论布局：
                     * [头像(可点击按钮)] [用户名]
                     *                    [评论内容]  [点赞数]
                     */
                    fun getCommentList(retryCount: Int = 0): List<CommentItem> {
                        val comments = mutableListOf<CommentItem>()

                        System.out.println("========== 开始解析评论列表（应用AccessibilityUtil设计模式）==========")
                        LogWrapper.logAppend("========== 开始解析评论列表 ==========")

                        // 等待评论区加载完成（超时控制）
                        System.out.println("等待评论区加载...")
                        val commentLoaded = waitForCondition(timeout = 3000) {
                            val allNodes = AssistsCore.getAllNodes()
                            // 检查是否有评论相关元素
                            allNodes.any { node ->
                                val desc = node.contentDescription?.toString() ?: ""
                                val text = node.text?.toString() ?: ""
                                desc.contains("头像") || text.contains("评论") || text.contains("说点什么")
                            }
                        }

                        if (!commentLoaded) {
                            System.out.println("⚠️ 评论区加载超时")
                            LogWrapper.logAppend("⚠️ 评论区加载超时")
                        }

                        // 使用getAllNodes获取所有节点
                        System.out.println("使用getAllNodes获取所有节点...")
                        val allNodes = AssistsCore.getAllNodes()
                        System.out.println("总共找到 ${allNodes.size} 个节点")
                        LogWrapper.logAppend("总共找到 ${allNodes.size} 个节点")

                        // ========== 多模式匹配查找头像 ==========
                        // 模式1: contentDescription匹配（matchModel=2）
                        System.out.println("模式1: 通过contentDescription查找头像（matchModel=2）...")
                        val avatarsByDesc = allNodes.filter { node ->
                            val desc = node.contentDescription?.toString() ?: ""
                            val pkg = node.packageName?.toString() ?: ""
                            val bounds = node.getBoundsInScreen()
                            val isCommentArea = bounds.top > screenHeight * 0.22 && bounds.top < screenHeight * 0.88

                            // 多模式匹配：desc包含"头像"关键词
                            (desc.contains("的头像") || desc.contains("头像")) &&
                                    !isCommentNoiseText(desc) &&
                                    pkg == DOUYIN_PACKAGE &&
                                    isCommentArea &&
                                    bounds.width() in 60..200 &&
                                    bounds.height() in 60..200 &&
                                    bounds.height() > 0 &&
                                    bounds.left < 300
                        }.sortedBy { it.getBoundsInScreen().top }

                        System.out.println("模式1: 找到 ${avatarsByDesc.size} 个头像")
                        LogWrapper.logAppend("模式1(desc): 找到 ${avatarsByDesc.size} 个头像")

                        // 打印找到的头像信息
                        avatarsByDesc.take(5).forEachIndexed { index, node ->
                            val desc = node.contentDescription?.toString() ?: ""
                            val bounds = node.getBoundsInScreen()
                            val className = node.className?.toString() ?: ""
                            System.out.println("  头像[$index]: class=$className, desc=\"$desc\", bounds=$bounds, clickable=${node.isClickable}")
                        }

                        // 模式2: 位置+类型匹配（备用）
                        val avatarsByPosition = if (avatarsByDesc.isEmpty()) {
                            System.out.println("模式2: 通过位置+类型查找头像...")
                            allNodes.filter { node ->
                                val pkg = node.packageName?.toString() ?: ""
                                val className = node.className?.toString() ?: ""
                                val desc = node.contentDescription?.toString() ?: ""
                                val bounds = node.getBoundsInScreen()
                                val isClickable = node.isClickable || node.isFocusable
                                val isCommentArea = bounds.top > screenHeight * 0.22 && bounds.top < screenHeight * 0.88

                                // 头像通常是Button或ImageView，且在左侧
                                (className.contains("Button") || className.contains("ImageView")) &&
                                        !isCommentNoiseText(desc) &&
                                        pkg == DOUYIN_PACKAGE &&
                                        bounds.left in 20..300 &&
                                        isCommentArea &&
                                        bounds.width() in 60..200 &&
                                        bounds.height() in 60..200 &&
                                        bounds.height() > 0 &&
                                        isClickable
                            }.sortedBy { it.getBoundsInScreen().top }
                        } else {
                            emptyList()
                        }

                        System.out.println("模式2: 找到 ${avatarsByPosition.size} 个头像")

                        // 模式3: 最宽松匹配（ImageView + 位置）
                        val avatarsByImage =
                            if (avatarsByDesc.isEmpty() && avatarsByPosition.isEmpty()) {
                                System.out.println("模式3: 通过ImageView查找头像（最宽松）...")
                                allNodes.filter { node ->
                                    val pkg = node.packageName?.toString() ?: ""
                                    val className = node.className?.toString() ?: ""
                                    val desc = node.contentDescription?.toString() ?: ""
                                    val bounds = node.getBoundsInScreen()
                                    val isCommentArea = bounds.top > screenHeight * 0.22 && bounds.top < screenHeight * 0.88

                                    className.contains("ImageView") &&
                                            !isCommentNoiseText(desc) &&
                                            pkg == DOUYIN_PACKAGE &&
                                            bounds.left in 20..300 &&
                                            isCommentArea &&
                                            bounds.width() in 60..200 &&
                                            bounds.height() in 60..200 &&
                                            bounds.height() > 0
                                }.sortedBy { it.getBoundsInScreen().top }
                            } else {
                                emptyList()
                            }

                        System.out.println("模式3: 找到 ${avatarsByImage.size} 个头像")

                        // 选择最佳匹配结果
                        val avatars = when {
                            avatarsByDesc.isNotEmpty() -> {
                                System.out.println("✅ 使用模式1结果（desc匹配）")
                                avatarsByDesc
                            }

                            avatarsByPosition.isNotEmpty() -> {
                                System.out.println("✅ 使用模式2结果（位置+类型匹配）")
                                avatarsByPosition
                            }

                            else -> {
                                System.out.println("⚠️ 使用模式3结果（最宽松匹配）")
                                avatarsByImage
                            }
                        }

                        LogWrapper.logAppend("最终使用 ${avatars.size} 个头像")
                        System.out.println("最终使用 ${avatars.size} 个头像")

                        // 调试：如果找不到头像，打印所有可能的节点
                        if (avatars.isEmpty()) {
                            System.out.println("⚠️ 未找到任何头像，打印所有可能的节点（调试）：")
                            allNodes.filter { node ->
                                val bounds = node.getBoundsInScreen()
                                // 打印左侧、尺寸合适的节点
                                bounds.left < 400 && bounds.width() in 50..250 && bounds.height() in 50..250 && bounds.height() > 0
                            }.take(20).forEachIndexed { index, node ->
                                val desc = node.contentDescription?.toString() ?: ""
                                val text = node.text?.toString() ?: ""
                                val bounds = node.getBoundsInScreen()
                                val className = node.className?.toString() ?: ""
                                System.out.println("  节点[$index]: class=$className, desc=\"$desc\", text=\"$text\", bounds=$bounds, clickable=${node.isClickable}")
                            }

                            // 尝试滚动后再查找（最多重试1次，避免死循环和GC暴涨）
                            if (retryCount < 1) {
                                System.out.println("尝试滚动评论区后再查找...")
                                val scrolledAvatar = scrollAndFind(
                                    "头像",
                                    matchModel = 2,
                                    maxScrolls = 1,
                                    scrollDown = true
                                )
                                val scrolledDesc = scrolledAvatar?.contentDescription?.toString() ?: ""
                                // 仅“用户头像”是通用占位，不代表可解析评论，不能递归
                                val canRetryParse = scrolledAvatar != null &&
                                        scrolledDesc.isNotEmpty() &&
                                        !scrolledDesc.contains("用户头像")
                                if (canRetryParse) {
                                    System.out.println("✅ 滚动后找到可用头像，重试解析一次")
                                    return getCommentList(retryCount + 1)
                                }
                            }
                            System.out.println("⚠️ 评论头像解析失败，结束当前评论解析")
                            return emptyList()
                        }

                        // 获取所有文本节点
                        val allTextViews = AssistsCore.findByTags("android.widget.TextView")
                        System.out.println("找到 ${allTextViews.size} 个TextView节点")

                        // 对每个头像，查找对应的用户名和评论
                        for ((index, avatar) in avatars.withIndex()) {
                            val avatarBounds = avatar.getBoundsInScreen()
                            val avatarDesc = avatar.contentDescription?.toString() ?: ""
                            if (isCommentNoiseText(avatarDesc)) {
                                System.out.println("  ⚠️ 头像desc命中噪音词，跳过: $avatarDesc")
                                continue
                            }
                            if (avatarBounds.top < screenHeight * 0.22 || avatarBounds.top > screenHeight * 0.88) {
                                System.out.println("  ⚠️ 头像不在评论区域，跳过: $avatarBounds")
                                continue
                            }

                            System.out.println("处理头像[$index]: desc=\"$avatarDesc\", bounds=$avatarBounds")

                            // 查找用户名（在头像右侧，Y坐标接近）
                            val username = allTextViews.firstOrNull { tv ->
                                val bounds = tv.getBoundsInScreen()
                                val text = tv.text?.toString()?.trim() ?: ""

                                // 在头像右侧，Y坐标接近（同一行）
                                bounds.left > avatarBounds.right &&
                                        bounds.left < avatarBounds.right + 300 &&
                                        Math.abs(bounds.top - avatarBounds.top) < 50 &&
                                        text.isNotEmpty() &&
                                        text.length in 1..20 &&
                                        !isCommentNoiseText(text)
                            }?.text?.toString()?.trim() ?: ""

                            if (username.isEmpty()) {
                                System.out.println("  ⚠️ 未找到用户名，跳过")
                                continue
                            }

                            System.out.println("  ✅ 找到用户名: $username")

                            // 查找评论内容（在用户名下方）
                            val contentNode = allTextViews.firstOrNull { tv ->
                                val bounds = tv.getBoundsInScreen()
                                val text = tv.text?.toString()?.trim() ?: ""

                                // 在头像下方，X坐标接近用户名
                                bounds.top > avatarBounds.top + 30 &&
                                        bounds.top < avatarBounds.top + 300 &&
                                        bounds.left > avatarBounds.right - 50 &&
                                        bounds.left < avatarBounds.right + 600 &&
                                        text.isNotEmpty() &&
                                        text != username &&
                                        text.length > 2 &&
                                        text.length < 200 &&
                                        !isCommentNoiseText(text)
                            }

                            val content = contentNode?.text?.toString()?.trim() ?: ""
                            if (content.isEmpty() || contentNode == null) {
                                System.out.println("  ⚠️ 未找到评论内容，跳过")
                                continue
                            }

                            val contentBounds = contentNode.getBoundsInScreen()
                            System.out.println("  ✅ 找到评论: $content")

                            // 查找点赞数
                            var likeCount = 0
                            val likeNode = allTextViews.firstOrNull { tv ->
                                val bounds = tv.getBoundsInScreen()
                                val text = tv.text?.toString()?.trim() ?: ""

                                // 在评论右侧或下方
                                (bounds.left > contentBounds.right ||
                                        (bounds.top > contentBounds.bottom && bounds.top < contentBounds.bottom + 100)) &&
                                        Math.abs(bounds.centerY() - contentBounds.centerY()) < 100 &&
                                        text.matches(Regex("\\d+|\\d+万|\\d+w|\\d+k|\\d+\\.\\d+万"))
                            }

                            if (likeNode != null) {
                                val likeText = likeNode.text?.toString() ?: "0"
                                val processedText = likeText
                                    .replace("万", "0000")
                                    .replace("w", "0000")
                                    .replace("k", "000")
                                    .replace(".", "")
                                likeCount = processedText.toIntOrNull() ?: 0
                            }

                            // 计算意向分数
                            var intentScore = 0
                            for (keyword in highIntentKeywords) {
                                if (content.contains(keyword, ignoreCase = true)) {
                                    intentScore += 10
                                }
                            }

                            System.out.println("  意向分数: $intentScore, 点赞数: $likeCount")

                            // 添加到列表
                            comments.add(
                                CommentItem(
                                    avatar = avatar,
                                    username = username,
                                    content = content,
                                    likeCount = likeCount,
                                    intentScore = intentScore,
                                    avatarBounds = avatarBounds,
                                    contentBounds = contentBounds
                                )
                            )

                            LogWrapper.logAppend("✅ 解析评论: $username - $content (意向:$intentScore, 赞:$likeCount)")
                        }

                        System.out.println("========== 解析完成，共 ${comments.size} 条评论 ==========")
                        return comments
                    }

                    // 获取评论列表
                    val comments = getCommentList()

                    LogWrapper.logAppend("成功解析 ${comments.size} 条评论")
                    System.out.println("成功解析 ${comments.size} 条评论")

                    // 打印前10条评论
                    comments.take(10).forEachIndexed { index, comment ->
                        LogWrapper.logAppend("评论$index: ${comment.username} - ${comment.content} (意向:${comment.intentScore}, 赞:${comment.likeCount})")
                    }

                    // 选人策略：
                    //   优先级1：高意向用户（intentScore > 0），按分数从高到低
                    //   优先级2：高赞用户（likeCount > 100），按点赞从高到低，同一视频至少私信3个
                    //   优先级3：其他有点赞的用户（likeCount > 0），按点赞从高到低
                    val unprocessedComments = comments.filterNot { isUserProcessed(it.username) }
                    val highIntentComments = unprocessedComments.filter { it.intentScore > 0 }
                        .sortedByDescending { it.intentScore }
                    val highLikedComments = unprocessedComments.filter { it.likeCount > 100 }
                        .sortedByDescending { it.likeCount }
                    LogWrapper.logAppend("未处理: ${unprocessedComments.size}  高意向: ${highIntentComments.size}  高赞(>100): ${highLikedComments.size}")

                    val selectedComment = when {
                        highIntentComments.isNotEmpty() -> {
                            val c = highIntentComments.first()
                            LogWrapper.logAppend("选高意向用户: ${c.username}(分:${c.intentScore})")
                            c
                        }
                        highLikedComments.isNotEmpty() -> {
                            val c = highLikedComments.first()
                            LogWrapper.logAppend("选高赞用户: ${c.username}(赞:${c.likeCount})，本视频已私信高赞 $highLikedDmCountInPost 个")
                            c
                        }
                        else -> {
                            // 无高意向也无高赞(>100)，兜底选点赞最多的未处理用户
                            val topLiked = unprocessedComments.filter { it.likeCount > 0 }.maxByOrNull { it.likeCount }
                            if (topLiked != null) {
                                LogWrapper.logAppend("兜底选点赞最多: ${topLiked.username}(赞${topLiked.likeCount})")
                            }
                            topLiked
                        }
                    }

                    if (selectedComment != null) {
                        noHighIntentPostStreak = 0
                        attemptsInCurrentPost++
                        // 如果选中的是高赞用户，递增高赞计数
                        if (selectedComment.intentScore == 0 && selectedComment.likeCount > 100) {
                            highLikedDmCountInPost++
                            LogWrapper.logAppend("高赞用户计数: $highLikedDmCountInPost/3")
                        }
                        setCurrentTargetUsername(selectedComment.username)
                        val reason = when {
                            selectedComment.intentScore > 0 -> "高意向(分:${selectedComment.intentScore})"
                            selectedComment.likeCount > 100 -> "高赞(赞:${selectedComment.likeCount}，已私信${highLikedDmCountInPost}个)"
                            else -> "点赞最多(赞:${selectedComment.likeCount})"
                        }
                        LogWrapper.logAppend("========== 选中评论 ==========")
                        System.out.println("========== 选中评论 ==========")
                        LogWrapper.logAppend("用户名: ${selectedComment.username}")
                        LogWrapper.logAppend("评论内容: \"${selectedComment.content}\"")
                        LogWrapper.logAppend("选择原因: $reason")
                        LogWrapper.logAppend("意向分数: ${selectedComment.intentScore}")
                        LogWrapper.logAppend("点赞数: ${selectedComment.likeCount}")
                        LogWrapper.logAppend("选择原因: ${if (selectedComment.intentScore > 0) "高意向用户" else "点赞最高"}")

                        System.out.println("选中: ${selectedComment.username} 原因: $reason")

                        // 使用智能点击策略点击头像（应用AccessibilityUtil.kt设计模式）
                        LogWrapper.logAppend("========== 使用智能点击策略点击头像 ==========")
                        System.out.println("========== 使用智能点击策略点击头像 ==========")

                        Thread.sleep(200)

                        // 使用smartClick函数（多策略点击）
                        val clickSuccess = smartClick(selectedComment.avatar, useGesture = true)

                        if (clickSuccess) {
                            LogWrapper.logAppend("✅ 智能点击成功")
                            System.out.println("✅ 智能点击成功")
                        } else {
                            LogWrapper.logAppend("⚠️ 智能点击失败，尝试备用方案")
                            System.out.println("⚠️ 智能点击失败，尝试备用方案")

                            // 备用方案：直接用坐标点击（带随机偏移）
                            if (selectedComment.avatarBounds != null) {
                                val randomOffsetX = Random.nextInt(-5, 5)
                                val randomOffsetY = Random.nextInt(-5, 5)
                                val x =
                                    selectedComment.avatarBounds.centerX().toFloat() + randomOffsetX
                                val y =
                                    selectedComment.avatarBounds.centerY().toFloat() + randomOffsetY

                                System.out.println("备用方案: 坐标点击 x=$x, y=$y (偏移: $randomOffsetX, $randomOffsetY)")
                                CoroutineWrapper.launch {
                                    AssistsCore.gestureClick(x, y)
                                }
                            }
                        }
                    } else {
                        LogWrapper.logAppend("⚠️ 评论区无可处理用户（无高意向、无点赞）→ 换视频")
                        return@next handleNoHighIntentAndChooseNextStep()
                    }

                    LogWrapper.logAppend("等待进入用户主页...")
                    System.out.println("等待3秒，检查是否进入主页...")
                    Thread.sleep(3000)  // 改为同步等待

                    // ====== 判断是否进入主页（关键检查）======
                    System.out.println("========== 检查是否进入主页 ==========")
                    val textsNow = AssistsCore.findByTags("android.widget.TextView").map {
                        it.text?.toString()?.trim() ?: ""
                    }

                    // 主页特征
                    val hasGuanzhu = textsNow.any { it == "关注" || it.contains("关注") }
                    val hasFans = textsNow.any { it == "粉丝" || it.contains("粉丝") }
                    val hasHuoxing = textsNow.any { it == "获赞" || it.contains("获赞") }
                    val hasWorks =
                        textsNow.any { it == "作品" || it == "笔记" || it.contains("作品") }

                    // 评论区特征（如果还在评论区）
                    val hasCommentInput =
                        textsNow.any { it.contains("说点什么") || it.contains("留下你的评论") }
                    val hasCommentTab = textsNow.any { it == "评论" && textsNow.contains("点赞") }

                    System.out.println("主页特征检查:")
                    System.out.println("  关注: $hasGuanzhu")
                    System.out.println("  粉丝: $hasFans")
                    System.out.println("  获赞: $hasHuoxing")
                    System.out.println("  作品: $hasWorks")
                    System.out.println("评论区特征:")
                    System.out.println("  评论输入框: $hasCommentInput")
                    System.out.println("  评论tab: $hasCommentTab")

                    val isProfile =
                        (hasGuanzhu || hasFans || hasWorks || hasHuoxing) && !hasCommentInput && !hasCommentTab
                    val isStillInComment = hasCommentInput || hasCommentTab

                    LogWrapper.logAppend("--- 主页判断 ---")
                    LogWrapper.logAppend("有关注: $hasGuanzhu, 有粉丝: $hasFans, 有获赞: $hasHuoxing, 有作品: $hasWorks")
                    LogWrapper.logAppend("有评论输入框: $hasCommentInput, 有评论tab: $hasCommentTab")
                    LogWrapper.logAppend("判断: ${if (isProfile) "✅ 是主页" else if (isStillInComment) "❌ 还在评论区" else "❌ 未知页面"}")

                    System.out.println("最终判断: ${if (isProfile) "✅ 是主页" else if (isStillInComment) "❌ 还在评论区" else "❌ 未知页面"}")

                    if (isProfile) {
                        LogWrapper.logAppend("✅ 已进入用户主页")
                        System.out.println("✅ 已进入用户主页，继续下一步")
                        return@next Step.get(DouyinStepTag.ENTER_PROFILE)
                    } else if (isStillInComment) {
                        LogWrapper.logAppend("⚠️ 还在评论区，可能点击失败，尝试点击用户名...")
                        System.out.println("⚠️ 还在评论区，尝试点击用户名进入主页")

                        // 尝试点击选中评论的用户名
                        if (selectedComment != null) {
                            val allTextViews = AssistsCore.findByTags("android.widget.TextView")
                            val usernameNode = allTextViews.firstOrNull {
                                it.text?.toString()?.trim() == selectedComment.username
                            }

                            if (usernameNode != null) {
                                System.out.println("找到用户名节点，点击...")
                                usernameNode.click()
                                Thread.sleep(3000)

                                // 再次检查
                                val textsAfter =
                                    AssistsCore.findByTags("android.widget.TextView").map {
                                        it.text?.toString()?.trim() ?: ""
                                    }
                                val isProfileNow =
                                    textsAfter.any { it == "关注" || it == "粉丝" || it == "获赞" }

                                if (isProfileNow) {
                                    System.out.println("✅ 点击用户名成功，已进入主页")
                                    return@next Step.get(DouyinStepTag.ENTER_PROFILE)
                                }
                            }
                        }

                        LogWrapper.logAppend("❌ 无法进入主页，返回重试")
                        System.out.println("❌ 无法进入主页，返回FIND_POSTS重试")
                        return@next Step.get(DouyinStepTag.FIND_POSTS)
                    } else {
                        LogWrapper.logAppend("⚠️ 未知页面状态")
                        System.out.println("⚠️ 未知页面状态，返回FIND_POSTS")
                        return@next Step.get(DouyinStepTag.FIND_POSTS)
                    }
                } else {
                    LogWrapper.logAppend("⚠️ 未找到明显评论内容")
                    System.out.println("⚠️ 未找到明显评论内容，返回FIND_POSTS")
                    return@next Step.get(DouyinStepTag.FIND_POSTS)
                }
            }

            // ==================== 评论自动化流程新步骤 ====================

            // ========== 发布顶层评论（开场互动）==========
            collector.next(DouyinStepTag.POST_COMMENT) {
                System.out.println("!!! POST_COMMENT 步骤开始执行 !!!")
                LogWrapper.logAppend("=== 发布顶层评论 ===")

                if (!isOnCommentPanel()) {
                    LogWrapper.logAppend("⚠️ 不在评论区，回 FIND_COMMENT_USERS 重新打开")
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_USERS)
                }

                // 读取评论总数并计算本视频最小回复次数（只读取一次）
                if (commentCountInCurrentPost < 0) {
                    commentCountInCurrentPost = getCommentCount()
                    minRepliesForCurrentPost = if (commentCountInCurrentPost > 100) 3 else 1
                    System.out.println("!!! 评论总数: $commentCountInCurrentPost，最小回复次数: $minRepliesForCurrentPost")
                    LogWrapper.logAppend("评论总数: $commentCountInCurrentPost，本视频最小回复次数: $minRepliesForCurrentPost")
                }

                System.out.println("!!! 准备检查评论上限...")
                val screenH = ScreenUtils.getScreenHeight().toFloat()
                val screenW = ScreenUtils.getScreenWidth().toFloat()

                // 检查评论上限
                if (isCommentLimitReached()) {
                    System.out.println("!!! 评论次数已达上限")
                    LogWrapper.logAppend("⚠️ 评论次数已达上限 ($todayCommentCount/${getCurrentCommentLimit()})，结束流程")
                    return@next Step.get(DouyinStepTag.FINISH)
                }

                System.out.println("!!! 准备获取评论话术...")
                // 获取评论话术（含 ID，用于上报使用次数）
                val commentScriptObj = ConfigManager.getRandomCommentScriptObj()
                System.out.println("!!! commentScriptObj = $commentScriptObj")
                LogWrapper.logAppend("DEBUG: commentScriptObj = $commentScriptObj")
                if (commentScriptObj == null) {
                    LogWrapper.logAppend("⚠️ 无可用评论话术，跳过发评论，直接找高意向用户")
                    LogWrapper.logAppend("请在配置后台 http://42.194.205.164:3000/scripts 添加评论话术")
                    hasPostedCommentInPost = true
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                }
                
                System.out.println("!!! 准备替换变量...")
                val finalText = try {
                    ConfigManager.replaceScriptVariables(commentScriptObj.content)
                } catch (e: Exception) {
                    System.out.println("!!! 替换变量异常: ${e.message}")
                    e.printStackTrace()
                    commentScriptObj.content
                }
                System.out.println("!!! finalText = $finalText")
                System.out.println("!!! 准备输出评论话术日志...")
                try {
                    LogWrapper.logAppend("评论话术 [id=${commentScriptObj.id}]: ${finalText.take(30)}...")
                    System.out.println("!!! 评论话术日志输出成功")
                } catch (e: Exception) {
                    System.out.println("!!! LogWrapper.logAppend 异常: ${e.message}")
                    e.printStackTrace()
                }

                System.out.println("!!! 准备查找评论输入框...")
                // 查找评论输入框：EditText（不依赖特定的viewId，因为抖音可能会变化）
                // 评论面板底部有输入框，直接点击触发键盘
                val commentInput = AssistsCore.findByTags("android.widget.EditText").firstOrNull {
                    it.isVisibleToUser &&
                    it.packageName?.toString() == DOUYIN_PACKAGE &&
                    it.getBoundsInScreen().bottom > screenH * 0.7  // 在屏幕下方
                }
                System.out.println("!!! commentInput = $commentInput")
                
                if (commentInput == null) {
                    System.out.println("!!! 未找到评论输入框，尝试查找所有EditText...")
                    val allEditTexts = AssistsCore.findByTags("android.widget.EditText")
                    System.out.println("!!! 找到 ${allEditTexts.size} 个EditText")
                    allEditTexts.forEachIndexed { index, et ->
                        val vid = et.viewIdResourceName?.toString() ?: "null"
                        val hint = et.text?.toString() ?: ""
                        val bounds = et.getBoundsInScreen()
                        System.out.println("!!! EditText[$index]: vid=$vid, hint=$hint, visible=${et.isVisibleToUser}, bounds=$bounds")
                    }
                }

                if (commentInput == null) {
                    LogWrapper.logAppend("⚠️ 未找到评论输入框，跳过发评论")
                    hasPostedCommentInPost = true
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                }

                val inputBounds = commentInput.getBoundsInScreen()

                // 第一步：ACTION_CLICK 点击输入框（同步，触发键盘弹出 + 获取焦点）
                val clickOk = commentInput.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                System.out.println("!!! ACTION_CLICK 结果: $clickOk")
                Thread.sleep(1200)  // 等待键盘完全弹出

                // 第二步：焦点已获取后调用 ACTION_SET_TEXT（此时可正常写入）
                fun trySetText(node: android.view.accessibility.AccessibilityNodeInfo): Boolean {
                    return try {
                        val b = android.os.Bundle()
                        b.putCharSequence(
                            android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            finalText
                        )
                        node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, b)
                    } catch (e: Exception) { false }
                }

                var setOk = trySetText(commentInput)
                System.out.println("!!! ACTION_SET_TEXT(1) 结果: $setOk")
                Thread.sleep(600)

                // 第三步：用发送按钮是否变为 enabled 来判断文字是否真正进入输入框
                // （发送按钮在键盘未弹出时 height=0 不可见，有文字时才 enabled）
                fun isSendBtnEnabled() = AssistsCore.findByTags("android.widget.TextView").any {
                    val vid = it.viewIdResourceName?.toString() ?: ""
                    val txt = it.text?.toString() ?: ""
                    (vid.endsWith(":id/er7") || vid.endsWith(":id/es7") || txt == "发送") &&
                    it.isEnabled && it.isVisibleToUser &&
                    it.packageName?.toString() == DOUYIN_PACKAGE
                }

                if (!isSendBtnEnabled()) {
                    // SET_TEXT 没生效，改用 paste
                    LogWrapper.logAppend("SET_TEXT 未激活发送按钮，改用 paste...")
                    commentInput.paste(finalText)
                    Thread.sleep(700)
                }

                if (!isSendBtnEnabled()) {
                    // paste 也没用，换 gestureClick 点击 + 重新找 EditText
                    LogWrapper.logAppend("paste 仍未激活，gestureClick 点击输入框后重试...")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(inputBounds.centerX().toFloat(), inputBounds.centerY().toFloat()) }
                    Thread.sleep(1500)
                    val anyInput = AssistsCore.findByTags("android.widget.EditText")
                        .filter { it.packageName?.toString() == DOUYIN_PACKAGE }
                        .firstOrNull()
                    System.out.println("!!! anyInput(gestureClick后) = ${anyInput?.viewIdResourceName}")
                    if (anyInput != null) {
                        val ok2 = trySetText(anyInput)
                        System.out.println("!!! ACTION_SET_TEXT(2) 结果: $ok2")
                        if (!ok2) anyInput.paste(finalText)
                        Thread.sleep(700)
                    }
                }

                // 最终验证：发送按钮未 enabled → 文字没进去 → 跳过
                if (!isSendBtnEnabled()) {
                    LogWrapper.logAppend("⚠️ 三次尝试后发送按钮仍未激活，跳过本次评论")
                    AssistsCore.back()
                    Thread.sleep(500)
                    hasPostedCommentInPost = true
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                }

                System.out.println("!!! 发送按钮已激活，查找并点击...")
                // 查找发送按钮（兼容 id/er7、id/es7 及文本"发送"）
                val sendBtn = AssistsCore.findByTags("android.widget.TextView").firstOrNull {
                    val vid = it.viewIdResourceName?.toString() ?: ""
                    val txt = it.text?.toString() ?: ""
                    (vid.endsWith(":id/er7") || vid.endsWith(":id/es7") || txt == "发送") &&
                    it.isVisibleToUser && it.packageName?.toString() == DOUYIN_PACKAGE
                }
                System.out.println("!!! sendBtn = ${sendBtn?.viewIdResourceName} text=${sendBtn?.text}")

                if (sendBtn != null) {
                    val sb = sendBtn.getBoundsInScreen()
                    System.out.println("!!! 点击发送按钮 (${sb.centerX()},${sb.centerY()})")
                    LogWrapper.logAppend("✅ gestureClick 发送按钮 (${sb.centerX()},${sb.centerY()})")
                    CoroutineWrapper.launch {
                        AssistsCore.gestureClick(sb.centerX().toFloat(), sb.centerY().toFloat())
                    }
                } else {
                    val bx = screenW * 0.88f
                    val by = screenH * 0.55f
                    System.out.println("!!! 未找到发送按钮节点，坐标兜底 ($bx,$by)")
                    LogWrapper.logAppend("⚠️ 未找到发送按钮，坐标兜底 ($bx,$by)")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(bx, by) }
                }

                Thread.sleep(1500)
                System.out.println("!!! 顶层评论发布流程完成")
                LogWrapper.logAppend("✅ 顶层评论已发布")
                hasPostedCommentInPost = true
                selfPostedCommentContent = finalText  // 记录自己发的内容，避免回复自己
                // 上报话术使用次数 + 更新评论计数
                ConfigManager.recordCommentScriptUsage(commentScriptObj.id)
                recordComment()
                LogWrapper.logAppend("评论计数: $todayCommentCount/${getCurrentCommentLimit()}")

                if (StepManager.isStop) {
                    resumeStepTag = DouyinStepTag.FIND_COMMENT_TARGETS
                    LogWrapper.logAppend("⏸️ 已停止，下次从扫描高意向用户继续")
                    return@next Step.get(DouyinStepTag.FINISH)
                }
                return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
            }

            // ========== 扫描高意向用户评论（准备回复）==========
            collector.next(DouyinStepTag.FIND_COMMENT_TARGETS) {
                LogWrapper.logAppend("=== 扫描高意向用户评论 ===")

                if (StepManager.isStop) {
                    resumeStepTag = DouyinStepTag.FIND_COMMENT_TARGETS
                    LogWrapper.logAppend("⏸️ 已停止，下次从扫描高意向用户继续")
                    return@next Step.get(DouyinStepTag.FINISH)
                }

                if (!isOnCommentPanel()) {
                    val kind = detectCurrentPageKind()
                    LogWrapper.logAppend("⚠️ 不在评论区，当前: $kind")
                    return@next when (kind) {
                        PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.FIND_COMMENT_USERS)
                        else -> Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                    }
                }

                Thread.sleep(800)

                // 检查评论回复次数限制（使用后台 max_comments_per_day 配置）
                if (isCommentLimitReached()) {
                    LogWrapper.logAppend("⚠️ 评论回复次数已达上限 ($todayCommentCount/${getCurrentCommentLimit()})，结束流程")
                    return@next Step.get(DouyinStepTag.FINISH)
                }

                val allNodes = AssistsCore.getAllNodes()
                val sh = ScreenUtils.getScreenHeight().toFloat()
                val sw = ScreenUtils.getScreenWidth().toFloat()

                // 找头像节点（同 FIND_COMMENT_USERS 识别逻辑）
                val avatarNodes = allNodes.filter { node ->
                    val desc = node.contentDescription?.toString() ?: ""
                    val pkg = node.packageName?.toString() ?: ""
                    val bounds = node.getBoundsInScreen()
                    (desc.contains("的头像") || desc.contains("头像")) &&
                    pkg == DOUYIN_PACKAGE &&
                    bounds.top > sh * 0.22f &&
                    bounds.top < sh * 0.88f &&
                    bounds.left < sw * 0.2f &&
                    bounds.width() in 50..200 &&
                    bounds.height() > 0
                }
                LogWrapper.logAppend("找到 ${avatarNodes.size} 个头像节点")

                data class CommentTarget(
                    val username: String,
                    val content: String,
                    val likeCount: Int,
                    val intentScore: Int,
                    val contentBounds: android.graphics.Rect
                )

                val targets = mutableListOf<CommentTarget>()

                avatarNodes.forEach { avatar ->
                    val avatarBounds = avatar.getBoundsInScreen()
                    val desc = avatar.contentDescription?.toString() ?: ""
                    val username = desc.replace("的头像", "").replace("头像", "").trim()

                    if (username.isEmpty() || processedReplyUsers.contains(username)) return@forEach

                    // 找评论正文节点（头像右侧区域，排除用户名本身）
                    // 抖音评论布局：头像右侧上方是用户名（短文本），下方才是评论正文（较长文本）
                    // 用 text != username 排除用户名节点，避免点击用户名跳转主页
                    val contentNode = allNodes.firstOrNull { node ->
                        val b = node.getBoundsInScreen()
                        val cls = node.className?.toString() ?: ""
                        val text = node.text?.toString()?.trim() ?: ""
                        cls == "android.widget.TextView" &&
                        text.length in 2..200 &&
                        text != username &&
                        b.left > avatarBounds.right &&
                        b.top >= avatarBounds.top - 10 &&
                        b.top <= avatarBounds.bottom + 150 &&
                        node.packageName?.toString() == DOUYIN_PACKAGE
                    }

                    val content = contentNode?.text?.toString()?.trim() ?: ""
                    val contentBounds = contentNode?.getBoundsInScreen() ?: return@forEach

                    // 跳过自动化自己发的顶层评论（避免回复自己）
                    if (selfPostedCommentContent.isNotEmpty() && content == selfPostedCommentContent) {
                        LogWrapper.logAppend("跳过自己发的评论: ${content.take(20)}")
                        return@forEach
                    }

                    // 计算点赞数
                    val likeNode = allNodes.firstOrNull { node ->
                        val vid = node.viewIdResourceName?.toString() ?: ""
                        val b = node.getBoundsInScreen()
                        vid.endsWith(":id/gj8") &&
                        b.top >= avatarBounds.top - 20 &&
                        b.top <= avatarBounds.bottom + 120
                    }
                    val likeStr = likeNode?.contentDescription?.toString()
                        ?: likeNode?.text?.toString() ?: ""
                    val likeCount = likeStr.filter { it.isDigit() }.toIntOrNull() ?: 0

                    val intentScore = ConfigManager.calculateIntentScore(content)
                    targets.add(CommentTarget(username, content, likeCount, intentScore, contentBounds))
                }

                LogWrapper.logAppend("解析评论目标 ${targets.size} 条，已处理 ${processedReplyUsers.size} 个用户")

                // 选目标：优先高意向，其次按点赞数排序（无点赞的用户也会选）
                val unprocessed = targets.filter { !processedReplyUsers.contains(it.username) }
                val selected = unprocessed.filter { it.intentScore > 0 }
                    .sortedByDescending { it.intentScore }
                    .firstOrNull()
                    ?: unprocessed.sortedByDescending { it.likeCount }
                        .firstOrNull()

                if (selected == null) {
                    if (attemptsInCurrentPost < minRepliesForCurrentPost && scrollAttemptsForTarget < 3) {
                        // 未达最小次数：滚动评论区加载更多用户后重试
                        val sh2 = ScreenUtils.getScreenHeight().toFloat()
                        val sw2 = ScreenUtils.getScreenWidth().toFloat()
                        scrollAttemptsForTarget++
                        LogWrapper.logAppend("暂无可回复用户（已回复 $attemptsInCurrentPost/${minRepliesForCurrentPost}），滚动加载更多评论（第 $scrollAttemptsForTarget 次）")
                        CoroutineWrapper.launch {
                            AssistsCore.gesture(
                                floatArrayOf(sw2 / 2f, sh2 * 0.72f),
                                floatArrayOf(sw2 / 2f, sh2 * 0.28f),
                                0, 350L
                            )
                        }
                        Thread.sleep(1200)
                        return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                    }
                    // 已达最小次数，或滚动3次后仍无用户
                    scrollAttemptsForTarget = 0
                    if (attemptsInCurrentPost < minRepliesForCurrentPost) {
                        LogWrapper.logAppend("滚动3次后仍无可回复用户（已回复 $attemptsInCurrentPost/${minRepliesForCurrentPost}），换下一个视频")
                    } else {
                        LogWrapper.logAppend("已完成本视频最小回复次数（$attemptsInCurrentPost/${minRepliesForCurrentPost}），换下一个视频")
                    }
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }

                // 找到目标，重置滚动计数
                scrollAttemptsForTarget = 0

                LogWrapper.logAppend("选定回复: ${selected.username}，内容: ${selected.content.take(30)}，意向: ${selected.intentScore}，赞: ${selected.likeCount}")
                replyTargetUsername = selected.username
                replyTargetCommentBounds = selected.contentBounds

                return@next Step.get(DouyinStepTag.REPLY_COMMENT)
            }

            // ========== 回复高意向用户评论 ==========
            collector.next(DouyinStepTag.REPLY_COMMENT) {
                LogWrapper.logAppend("=== 回复评论: $replyTargetUsername ===")

                if (replyTargetCommentBounds == null) {
                    LogWrapper.logAppend("⚠️ 无回复目标，返回扫描")
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                }

                // 等待回复冷却（复用评论间隔配置）
                val commentInterval = ConfigManager.getCommentInterval()
                val elapsed = System.currentTimeMillis() - lastCommentTime
                if (elapsed < commentInterval) {
                    val wait = commentInterval - elapsed
                    LogWrapper.logAppend("等待评论冷却: ${wait / 1000}秒")
                    CoroutineWrapper.launch { delay(wait) }
                }

                val bounds = replyTargetCommentBounds!!
                val screenW = ScreenUtils.getScreenWidth().toFloat()
                val screenH = ScreenUtils.getScreenHeight().toFloat()

                // 点击评论文本之前，先拿到底部输入框节点（与 POST_COMMENT 中的 commentInput 相同节点）
                // 点击评论文本后，该节点会进入回复模式（hint 变为 @username），操作方式与顶层评论完全一致
                val replyInput = AssistsCore.findByTags("android.widget.EditText").firstOrNull {
                    it.isVisibleToUser && it.packageName?.toString() == DOUYIN_PACKAGE
                }

                if (replyInput == null) {
                    LogWrapper.logAppend("⚠️ 未找到底部输入框，跳过 $replyTargetUsername")
                    processedReplyUsers.add(replyTargetUsername)
                    replyTargetCommentBounds = null
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                }
                val replyInputBounds = replyInput.getBoundsInScreen()
                LogWrapper.logAppend("找到底部输入框: ${replyInput.viewIdResourceName} bounds=$replyInputBounds")

                // 点击评论内容触发回复模式（键盘弹起，底部输入框变为 @username 回复状态）
                LogWrapper.logAppend("点击评论触发回复: (${bounds.centerX()},${bounds.centerY()})")
                CoroutineWrapper.launch { AssistsCore.gestureClick(bounds.centerX().toFloat(), bounds.centerY().toFloat()) }
                Thread.sleep(1500)  // 等键盘弹出

                // 获取回复话术（含 ID，用于上报使用次数）
                val replyScriptObj = ConfigManager.getRandomCommentScriptObj()
                if (replyScriptObj == null) {
                    LogWrapper.logAppend("⚠️ 无可用回复话术，取消回复")
                    AssistsCore.back()
                    Thread.sleep(800)
                    processedReplyUsers.add(replyTargetUsername)
                    replyTargetCommentBounds = null
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }
                val finalReply = ConfigManager.replaceScriptVariables(replyScriptObj.content)
                LogWrapper.logAppend("回复内容 [id=${replyScriptObj.id}]: ${finalReply.take(30)}...")

                // 发送按钮 enabled 是唯一可靠的"文字已写入"判断（与 POST_COMMENT 完全相同逻辑）
                fun isReplySendBtnEnabled() = AssistsCore.findByTags("android.widget.TextView").any {
                    val vid = it.viewIdResourceName?.toString() ?: ""
                    val txt = it.text?.toString() ?: ""
                    (vid.endsWith(":id/er7") || vid.endsWith(":id/es7") || txt == "发送") &&
                    it.isEnabled && it.isVisibleToUser &&
                    it.packageName?.toString() == DOUYIN_PACKAGE
                }

                fun doSetReplyText(node: android.view.accessibility.AccessibilityNodeInfo): Boolean {
                    return try {
                        val b = android.os.Bundle()
                        b.putCharSequence(
                            android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            finalReply
                        )
                        node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT, b)
                    } catch (e: Exception) { false }
                }

                // 阶段1：ACTION_CLICK 聚焦同一个节点（现在已是回复模式），再 SET_TEXT
                replyInput.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                Thread.sleep(800)
                val set1 = doSetReplyText(replyInput)
                LogWrapper.logAppend("回复 ACTION_SET_TEXT(1): $set1")
                Thread.sleep(600)

                if (!isReplySendBtnEnabled()) {
                    // 阶段2：paste 兜底
                    LogWrapper.logAppend("SET_TEXT 未激活发送按钮，改用 paste...")
                    replyInput.paste(finalReply)
                    Thread.sleep(700)
                }

                if (!isReplySendBtnEnabled()) {
                    // 阶段3：gestureClick 点击输入框坐标 + 重新找节点
                    LogWrapper.logAppend("paste 仍未激活，gestureClick 输入框后重试...")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(replyInputBounds.centerX().toFloat(), replyInputBounds.centerY().toFloat()) }
                    Thread.sleep(1200)
                    val anyInput = AssistsCore.findByTags("android.widget.EditText")
                        .filter { it.packageName?.toString() == DOUYIN_PACKAGE }
                        .firstOrNull()
                    if (anyInput != null) {
                        val ok = doSetReplyText(anyInput)
                        if (!ok) anyInput.paste(finalReply)
                        Thread.sleep(700)
                    }
                }

                if (!isReplySendBtnEnabled()) {
                    LogWrapper.logAppend("⚠️ 三次尝试后回复发送按钮仍未激活，跳过 $replyTargetUsername")
                    AssistsCore.back()
                    Thread.sleep(500)
                    processedReplyUsers.add(replyTargetUsername)
                    replyTargetCommentBounds = null
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                }

                // 查找并点击发送按钮
                val sendBtn = AssistsCore.findByTags("android.widget.TextView").firstOrNull {
                    val vid = it.viewIdResourceName?.toString() ?: ""
                    val txt = it.text?.toString() ?: ""
                    (vid.endsWith(":id/er7") || vid.endsWith(":id/es7") || txt == "发送") &&
                    it.isVisibleToUser && it.packageName?.toString() == DOUYIN_PACKAGE
                }

                if (sendBtn != null) {
                    val sb = sendBtn.getBoundsInScreen()
                    LogWrapper.logAppend("✅ gestureClick 回复发送按钮 (${sb.centerX()},${sb.centerY()})")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(sb.centerX().toFloat(), sb.centerY().toFloat()) }
                } else {
                    LogWrapper.logAppend("⚠️ 未找到发送按钮节点，坐标兜底")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(screenW * 0.88f, screenH * 0.55f) }
                }

                Thread.sleep(1500)

                // 记录状态 + 上报话术使用次数
                processedReplyUsers.add(replyTargetUsername)
                replyTargetCommentBounds = null
                attemptsInCurrentPost++
                ConfigManager.recordCommentScriptUsage(replyScriptObj.id)
                recordComment()
                LogWrapper.logAppend("✅ 已回复 $replyTargetUsername（本视频第 $attemptsInCurrentPost 次，总评论: $todayCommentCount/${getCurrentCommentLimit()}）")

                if (StepManager.isStop) {
                    resumeStepTag = DouyinStepTag.FIND_COMMENT_TARGETS
                    LogWrapper.logAppend("⏸️ 已停止，下次从扫描高意向用户继续")
                    return@next Step.get(DouyinStepTag.FINISH)
                }
                return@next Step.get(DouyinStepTag.REVIEW_COMMENT_REPLIES)
            }

            // ========== 回复后复查：是否还有更多可回复用户 ==========
            collector.next(DouyinStepTag.REVIEW_COMMENT_REPLIES) {
                LogWrapper.logAppend("=== 回复后复查 ===")

                if (!isOnCommentPanel()) {
                    LogWrapper.logAppend("不在评论区，换下一个视频")
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }

                Thread.sleep(600)

                val sh = ScreenUtils.getScreenHeight().toFloat()
                val sw = ScreenUtils.getScreenWidth().toFloat()

                // 检查是否还有未处理的头像节点（代表未处理的评论用户）
                val hasMore = AssistsCore.getAllNodes().any { node ->
                    val desc = node.contentDescription?.toString() ?: ""
                    val pkg = node.packageName?.toString() ?: ""
                    val bounds = node.getBoundsInScreen()
                    val username = desc.replace("的头像", "").replace("头像", "").trim()
                    (desc.contains("的头像") || desc.contains("头像")) &&
                    pkg == DOUYIN_PACKAGE &&
                    bounds.top > sh * 0.22f &&
                    bounds.left < sw * 0.2f &&
                    username.isNotEmpty() &&
                    !processedReplyUsers.contains(username)
                }

                val belowMin = attemptsInCurrentPost < minRepliesForCurrentPost
                return@next when {
                    belowMin && hasMore -> {
                        LogWrapper.logAppend("已回复 $attemptsInCurrentPost/${minRepliesForCurrentPost}（未达最小次数），继续扫描更多用户")
                        Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                    }
                    belowMin && !hasMore -> {
                        LogWrapper.logAppend("已回复 $attemptsInCurrentPost/${minRepliesForCurrentPost}（未达最小次数，当前屏无更多用户），滚动加载更多评论")
                        Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                    }
                    hasMore -> {
                        LogWrapper.logAppend("已达最小回复次数（$attemptsInCurrentPost/${minRepliesForCurrentPost}），还有用户可继续回复")
                        Step.get(DouyinStepTag.FIND_COMMENT_TARGETS)
                    }
                    else -> {
                        LogWrapper.logAppend("已完成本视频回复（$attemptsInCurrentPost/${minRepliesForCurrentPost}），换下一个视频")
                        Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                    }
                }
            }

            // ========== 私信后回评论区复查 ==========
            // 决策逻辑：
            //   → 评论区还有 fbp 条目               → FIND_COMMENT_USERS 继续私信
            //   → 无高意向用户 && 评论数 > 100      → LIKE_PANEL_COMMENTS 点赞 3-10 条
            //   → 无高意向用户 && 评论数 ≤ 100      → 最多私信 3 人，否则换视频
            collector.next(DouyinStepTag.REVIEW_COMMENT_PANEL) {
                LogWrapper.logAppend("=== 私信后回评论区复查 ===")

                // 确保在评论区
                if (!isOnCommentPanel()) {
                    val kind = detectCurrentPageKind()
                    LogWrapper.logAppend("不在评论区，当前页面: $kind")
                    return@next when (kind) {
                        PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.FIND_COMMENT_USERS)
                        PageKind.PROFILE -> {
                            AssistsCore.back(); Thread.sleep(1000)
                            Step.get(DouyinStepTag.REVIEW_COMMENT_PANEL)
                        }
                        else -> Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                    }
                }

                LogWrapper.logAppend("✅ 已在评论区，读取评论数和高意向用户...")
                Thread.sleep(600)

                // 读取评论总数
                val commentCount = getCommentCount()
                LogWrapper.logAppend("评论总数: $commentCount，本视频已私信: $attemptsInCurrentPost 次")

                // 检查评论区是否仍有 fbp 评论条目（可能有未处理用户）
                val hasCommentItems = AssistsCore.findByTags("android.widget.FrameLayout").any {
                    val vid = it.viewIdResourceName?.toString() ?: ""
                    vid.endsWith(":id/fbp") && it.packageName?.toString() == DOUYIN_PACKAGE
                }

                if (hasCommentItems) {
                    // 还有评论条目 → 回 FIND_COMMENT_USERS 继续扫描
                    // 设置 flag 告知 FIND_COMMENT_USERS 评论区已打开，跳过点击评论按钮
                    commentPanelAlreadyOpen = true
                    LogWrapper.logAppend("评论区还有评论条目，继续扫描（跳过点击评论按钮）...")
                    return@next Step.get(DouyinStepTag.FIND_COMMENT_USERS)
                }

                // 无更多评论条目 → 退出评论区，刷下一个视频
                // 不再做点赞互动或多轮扫描，保持流程简洁
                LogWrapper.logAppend("评论区无更多可私信用户（已私信 $attemptsInCurrentPost 次）→ 关闭评论区换下一个视频")
                return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
            }

            // ========== 对评论区点赞 3-10 条（暖场互动）==========
            // 实测点赞按钮：className=LinearLayout + viewId=id/gj8 + des='赞X,未选中'
            //   bounds 右侧约 x=1024，clickable=False → gestureClick
            collector.next(DouyinStepTag.LIKE_PANEL_COMMENTS) {
                LogWrapper.logAppend("=== 评论区点赞互动 ===")

                if (!isOnCommentPanel()) {
                    LogWrapper.logAppend("⚠️ 不在评论区，跳换视频")
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }

                // className=LinearLayout + viewId=id/gj8 + des含"未选中"（未点赞状态）
                val likeButtons = AssistsCore.findByTags("android.widget.LinearLayout").filter {
                    val vid = it.viewIdResourceName?.toString() ?: ""
                    val des = it.contentDescription?.toString() ?: ""
                    vid.endsWith(":id/gj8") && des.contains("未选中") &&
                    it.packageName?.toString() == DOUYIN_PACKAGE
                }

                // 随机取 3~10 个，不超过实际数量
                val targetCount = (3..10).random().coerceAtMost(likeButtons.size)
                LogWrapper.logAppend("找到 ${likeButtons.size} 个未点赞按钮，本次点赞 $targetCount 个")

                if (targetCount > 0) {
                    likeButtons.take(targetCount).forEachIndexed { idx, btn ->
                        val b = btn.getBoundsInScreen()
                        val x = b.centerX().toFloat()
                        val y = b.centerY().toFloat()
                        LogWrapper.logAppend("点赞[$idx]: ($x,$y) des='${btn.contentDescription}'")
                        CoroutineWrapper.launch { AssistsCore.gestureClick(x, y) }
                        Thread.sleep(600 + (200..500).random().toLong())
                    }
                    LogWrapper.logAppend("✅ 点赞互动完成，共 $targetCount 条")
                } else {
                    // 兜底：全节点扫 des 含"赞"+"未选中"
                    val fallbackBtns = AssistsCore.getAllNodes().filter {
                        val des = it.contentDescription?.toString() ?: ""
                        des.contains("赞") && des.contains("未选中") &&
                        it.packageName?.toString() == DOUYIN_PACKAGE
                    }
                    val fc = (3..10).random().coerceAtMost(fallbackBtns.size)
                    fallbackBtns.take(fc).forEach { btn ->
                        val b = btn.getBoundsInScreen()
                        CoroutineWrapper.launch { AssistsCore.gestureClick(b.centerX().toFloat(), b.centerY().toFloat()) }
                        Thread.sleep(600 + (200..500).random().toLong())
                    }
                    LogWrapper.logAppend("兜底点赞 $fc 条")
                }

                Thread.sleep(1000)
                LogWrapper.logAppend("点赞完成，切换下一个视频")
                return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
            }

            // ========== 刷下一个帖子 ==========
            collector.next(DouyinStepTag.SWIPE_NEXT_POST) {
                LogWrapper.logAppend("=== 刷下一个视频 ===")
                attemptsInCurrentPost = 0       // 重置本视频私信计数
                highLikedDmCountInPost = 0      // 重置高赞用户私信计数
                // 评论流专用状态重置
                hasPostedCommentInPost = false
                replyTargetCommentBounds = null
                replyTargetUsername = ""
                processedReplyUsers.clear()
                commentCountInCurrentPost = -1
                minRepliesForCurrentPost = 1
                selfPostedCommentContent = ""
                scrollAttemptsForTarget = 0

                // ---- Step1: 如果还在评论区，按一次 back 关闭评论区 ----
                // 不做多余的页面类型判断（视频详情页顶部有搜索栏时会被误识别为搜索结果页）
                // 只需要确认：如果评论区面板打开着，就关掉它
                val kindOnEnter = detectCurrentPageKind()
                LogWrapper.logAppend("SWIPE_NEXT_POST 进入时页面: $kindOnEnter")

                if (kindOnEnter == PageKind.COMMENT_PANEL) {
                    LogWrapper.logAppend("关闭评论区...")
                    AssistsCore.back()
                    Thread.sleep(1000)
                }

                // ---- Step2: 直接在视频页上划到下一个视频 ----
                // 此时无论 detectCurrentPageKind() 返回什么（视频详情页可能因为顶部搜索栏
                // 被误识别为 SEARCH_RESULT），都执行上划。上划对视频详情页和搜索结果内嵌播放
                // 都有效，直接进下一个视频即可。
                val screenHeight = ScreenUtils.getScreenHeight()
                val screenWidth = ScreenUtils.getScreenWidth()
                val startX = screenWidth / 2f
                val startY = screenHeight * 0.75f
                val endY   = screenHeight * 0.25f

                LogWrapper.logAppend("上划到下一个视频: ($startX, $startY) → ($startX, $endY)")
                CoroutineWrapper.launch {
                    AssistsCore.gesture(
                        floatArrayOf(startX, startY),
                        floatArrayOf(startX, endY),
                        0, 400L
                    )
                }
                Thread.sleep(1200)   // 等待新视频加载

                // ---- Step3: 进入新视频的评论区 ----
                LogWrapper.logAppend("✅ 已上划，进入新视频评论区")
                return@next Step.get(DouyinStepTag.FIND_COMMENT_USERS)
            }

            // 保留原有的查找互动用户步骤（作为备选）
            collector.next(DouyinStepTag.FIND_LIKE_USERS) {
                LogWrapper.logAppend("尝试查找点赞用户...")

                // 返回帖子详情
                AssistsCore.back()
                CoroutineWrapper.launch {
                    delay(1000)
                }

                // 查找点赞按钮
                val likeButton = AssistsCore.findByText("赞").firstOrNull()
                if (likeButton != null) {
                    LogWrapper.logAppend("找到点赞按钮")
                    likeButton.findFirstParentClickable()?.click()

                    CoroutineWrapper.launch {
                        delay(1500)
                    }

                    // 点赞用户列表
                    LogWrapper.logAppend("查看点赞用户列表")
                }

                return@next Step.get(DouyinStepTag.ENTER_PROFILE)
            }

            // ========== 步骤5: 进入用户主页，点击私信（蓝色节点）==========
            collector.next(DouyinStepTag.ENTER_PROFILE) {
                LogWrapper.logAppend("=== 步骤5: 进入用户主页，点击私信 ===")

                // ====== 检查是否在抖音 ======
                val currentPackage = AssistsCore.getPackageName()
                System.out.println("ENTER_PROFILE: 当前包名=$currentPackage")
                LogWrapper.logAppend("ENTER_PROFILE: 当前包名=$currentPackage")
                if (currentPackage != DOUYIN_PACKAGE) {
                    LogWrapper.logAppend("❌ 当前不在抖音，跳过该用户")
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }

                // 等待页面加载
                CoroutineWrapper.launch {
                    delay(1500)
                }

                val profileTexts = AssistsCore.findByTags("android.widget.TextView")
                    .mapNotNull { it.text?.toString()?.trim() }
                    .filter { it.isNotEmpty() }

                val douyinId = extractDouyinId(profileTexts)
                setCurrentTargetDouyinId(douyinId)
                if (!douyinId.isNullOrEmpty()) {
                    LogWrapper.logAppend("识别到抖音号: $douyinId")
                    if (isDouyinIdProcessed(douyinId)) {
                        LogWrapper.logAppend("⚠️ 抖音号已处理过，跳过该用户")
                        markCurrentUserProcessed("抖音号重复")
                        AssistsCore.back()
                        Thread.sleep(800)
                        return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                    }
                } else {
                    LogWrapper.logAppend("⚠️ 未识别到抖音号，将使用用户名去重")
                }

                if (isPrivateOrNoContentProfile(profileTexts)) {
                    LogWrapper.logAppend("⚠️ 私密账号/无可见内容，跳过该用户")
                    markCurrentUserProcessed("私密账号或无内容")
                    AssistsCore.back()
                    Thread.sleep(800)
                    return@next Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }

                // ====== 在用户主页点击私信按钮 ======
                // 抖音主页结构：关注(左) -> 私信(中) -> 粉丝数/获赞数
                // 私信按钮在"关注"按钮的右边

                // 方法1: 直接找"私信"文字按钮
                val dmButton = AssistsCore.findByText("私信").firstOrNull()

                if (dmButton != null) {
                    LogWrapper.logAppend("✅ 找到私信按钮，点击")
                    dmButton.findFirstParentClickable()?.click()
                } else {
                    // 方法2: 找"发消息"按钮
                    val msgButton = AssistsCore.findByText("发消息").firstOrNull()
                    if (msgButton != null) {
                        LogWrapper.logAppend("✅ 找到发消息按钮，点击")
                        msgButton.findFirstParentClickable()?.click()
                    } else {
                        // 方法3: 通过坐标点击（私信在关注右边）
                        val screenWidth = ScreenUtils.getScreenWidth()
                        // 关注按钮通常在屏幕左侧，私信在关注右边约150-200像素
                        val dmX = (screenWidth * 0.35).toFloat()
                        val dmY = (ScreenUtils.getScreenHeight() * 0.08).toFloat()
                        LogWrapper.logAppend("⚠️ 未找到私信按钮，使用坐标点击: ($dmX, $dmY)")
                        CoroutineWrapper.launch {
                            AssistsCore.gestureClick(dmX, dmY)
                        }
                    }
                }

                CoroutineWrapper.launch {
                    delay(2000)
                }

                LogWrapper.logAppend("✅ 已点击私信按钮")
                return@next Step.get(DouyinStepTag.SEND_DM_START)
            }

            // ========== 步骤6: 浏览用户作品（蓝色节点）==========
            collector.next(DouyinStepTag.BROWSE_WORKS) {
                LogWrapper.logAppend("=== 步骤6: 浏览用户作品 ===")

                // 查找用户的作品tab
                AssistsCore.findByText("作品").firstOrNull()?.let {
                    LogWrapper.logAppend("点击作品tab")
                    it.findFirstParentClickable()?.click()
                }

                CoroutineWrapper.launch {
                    delay(1000)
                }

                // 模拟浏览行为：滑动观看2-3个作品
                val screenWidth = com.blankj.utilcode.util.ScreenUtils.getScreenWidth()
                val screenHeight = com.blankj.utilcode.util.ScreenUtils.getScreenHeight()

                repeat((2..3).random()) {
                    CoroutineWrapper.launch {
                        AssistsCore.gesture(
                            floatArrayOf(screenWidth / 2f, screenHeight * 0.7f),
                            floatArrayOf(screenWidth / 2f, screenHeight * 0.3f),
                            500,
                            500
                        )
                    }
                    Thread.sleep(500)
                    LogWrapper.logAppend("浏览作品 ${it + 1}")
                    randomWait(2000, 5000)
                }

                LogWrapper.logAppend("✅ 作品浏览完成")
                return@next Step.get(DouyinStepTag.SEND_DM_START)
            }

            // ========== 步骤6: 私信问候（蓝色节点）==========
            collector.next(DouyinStepTag.SEND_DM_START) {
                LogWrapper.logAppend("=== 步骤6: 私信问候 ===")

                // 检查私信次数限制（来源于配置后台）
                val currentDmLimit = getCurrentDmLimit()
                if (isDmLimitReached()) {
                    LogWrapper.logAppend("⚠️ 本次运行私信次数已达上限 ($todayDmCount/$currentDmLimit)")
                    return@next Step.get(DouyinStepTag.FINISH)
                }

                // 等待私信冷却
                if (!canSendDm()) {
                    val minIntervalMs = getCurrentDmMinIntervalMs()
                    val waitTime = (minIntervalMs - (System.currentTimeMillis() - lastDmTime)).coerceAtLeast(0L)
                    LogWrapper.logAppend("等待私信冷却时间: ${waitTime / 1000}秒")
                    CoroutineWrapper.launch {
                        delay(waitTime)
                    }
                }

                // 查找私信按钮 - 关注按钮右边的纸飞机图标
                var dmClicked = false
                val screenWidth = ScreenUtils.getScreenWidth()
                val screenHeight = ScreenUtils.getScreenHeight()

                // 方式1: 先找到"关注"按钮，然后点击它右边的纸飞机图标
                val followButton = AssistsCore.findByText("关注").firstOrNull()
                if (followButton != null) {
                    val followBounds = followButton.getBoundsInScreen()
                    // 纸飞机图标在关注按钮右边一点
                    val dmX = followBounds.right + 30f
                    val dmY = followBounds.centerY().toFloat()
                    LogWrapper.logAppend("✅ 找到关注按钮 at left=${followBounds.left}, top=${followBounds.top}")
                    LogWrapper.logAppend("点击关注右侧私信图标: ($dmX, $dmY)")
                    CoroutineWrapper.launch {
                        AssistsCore.gestureClick(dmX, dmY)
                    }
                    dmClicked = true
                } else {
                    LogWrapper.logAppend("⚠️ 未找到「关注」按钮")
                }

                // 方式2: 如果方式1没成功，查找屏幕右侧的纸飞机图标（正方形）
                if (!dmClicked) {
                    LogWrapper.logAppend("方式2: 查找右侧纸飞机图标...")

                    val imageViews = AssistsCore.findByTags("android.widget.ImageView").filter {
                        val bounds = it.getBoundsInScreen()
                        // 在屏幕右侧，关注按钮附近区域
                        bounds.left > screenWidth * 0.5 &&
                                bounds.width() in 50..150 &&
                                bounds.height() in 50..150 &&
                                bounds.top in 100..300
                    }

                    if (imageViews.isNotEmpty()) {
                        val icon = imageViews.first()
                        val bounds = icon.getBoundsInScreen()
                        LogWrapper.logAppend("点击右侧图标: left=${bounds.left}, top=${bounds.top}")
                        icon.click()
                        dmClicked = true
                    } else {
                        LogWrapper.logAppend("⚠️ 方式2: 未找到右侧图标")
                    }
                }

                // 方式3: 手势点击关注按钮右侧区域
                if (!dmClicked) {
                    // 屏幕右侧偏上区域，大约在关注按钮位置
                    val dmX = screenWidth * 0.75f
                    val dmY = 180f
                    LogWrapper.logAppend("⚠️ 方式3: 尝试手势点击关注按钮右侧: ($dmX, $dmY)")
                    CoroutineWrapper.launch {
                        AssistsCore.gestureClick(dmX, dmY)
                    }
                    // 方式3也尝试了，标记为已点击，等待验证
                    dmClicked = true
                }

                // 等待私信界面出现
                CoroutineWrapper.launch {
                    delay(2000)
                }

                // ====== 验证是否真的进入私信界面 ======
                // 注意：不管前面点击成功与否，都需要验证
                val allTextsNow = AssistsCore.findByTags("android.widget.TextView").map {
                    it.text?.toString()?.trim() ?: ""
                }
                val hasEditText = AssistsCore.findByTags("android.widget.EditText").isNotEmpty()
                val hasSendButton = allTextsNow.any { it == "发送" }

                val isDmPage = hasEditText || hasSendButton

                LogWrapper.logAppend("--- 私信界面验证 ---")
                LogWrapper.logAppend("有输入框: $hasEditText, 有发送按钮: $hasSendButton")
                LogWrapper.logAppend("判断结果: ${if (isDmPage) "✅ 进入私信页面成功" else "❌ 未进入私信页面"}")

                if (!isDmPage) {
                    // 没进入私信页面，可能是没点到，跳过这个用户
                    LogWrapper.logAppend("⚠️ 无法进入私信页面，跳过该用户")
                    markCurrentUserProcessed("进入私信页面失败")
                    val backKind = resolveAfterDmBack()
                    LogWrapper.logAppend("回退后页面判定: $backKind")
                    return@next when (backKind) {
                        PageKind.COMMENT_PANEL, PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.REVIEW_COMMENT_PANEL)
                        PageKind.SEARCH_RESULT -> Step.get(DouyinStepTag.FIND_POSTS)
                        else -> Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                    }
                }

                return@next Step.get(DouyinStepTag.INPUT_DM)
            }

            collector.next(DouyinStepTag.INPUT_DM) {
                LogWrapper.logAppend("输入私信内容...")

                // 获取随机问候语（检查敏感词）
                var greeting = getRandomGreeting()
                while (containsSensitiveWords(greeting)) {
                    greeting = getRandomGreeting()
                }

                // 查找输入框
                val editTextNode = AssistsCore.findByTags("android.widget.EditText").firstOrNull()
                if (editTextNode == null) {
                    LogWrapper.logAppend("⚠️ 未找到私信输入框，跳过此用户")
                    markCurrentUserProcessed("未找到私信输入框")
                    val backKind = resolveAfterDmBack()
                    return@next when (backKind) {
                        PageKind.COMMENT_PANEL, PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.REVIEW_COMMENT_PANEL)
                        PageKind.SEARCH_RESULT -> Step.get(DouyinStepTag.FIND_POSTS)
                        else -> Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                    }
                }

                LogWrapper.logAppend("发送问候语: $greeting")
                editTextNode.paste(greeting)

                // 等待文字上屏，让发送按钮出现（发送按钮只有输入框有文字时才显示）
                CoroutineWrapper.launch { delay(800) }

                // 验证文字已成功上屏
                val inputText = editTextNode.text?.toString()?.trim() ?: ""
                if (inputText.isEmpty()) {
                    // 第一次 paste 未上屏，再试一次（有时系统剪切板延迟）
                    LogWrapper.logAppend("⚠️ 文字未上屏，延迟后重试 paste...")
                    CoroutineWrapper.launch { delay(500) }
                    editTextNode.paste(greeting)
                    CoroutineWrapper.launch { delay(800) }
                    val retryText = editTextNode.text?.toString()?.trim() ?: ""
                    if (retryText.isEmpty()) {
                        LogWrapper.logAppend("⚠️ 重试 paste 后仍无文字，跳过此用户")
                        markCurrentUserProcessed("paste 上屏失败")
                        val backKind = resolveAfterDmBack()
                        return@next when (backKind) {
                            PageKind.COMMENT_PANEL, PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.REVIEW_COMMENT_PANEL)
                            PageKind.SEARCH_RESULT -> Step.get(DouyinStepTag.FIND_POSTS)
                            else -> Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                        }
                    }
                }

                return@next Step.get(DouyinStepTag.SEND_DM)
            }

            collector.next(DouyinStepTag.SEND_DM) {
                LogWrapper.logAppend("发送私信...")

                // ---- 多策略查找发送按钮 ----
                // 发送按钮只有输入框有文字时才会出现，需确保已有文字后再找
                var sendNode: AccessibilityNodeInfo? = null

                // 策略1: 文本精确匹配 "发送"
                sendNode = AssistsCore.findByText("发送").firstOrNull()
                if (sendNode != null) LogWrapper.logAppend("✅ 策略1: findByText('发送') 找到发送按钮")

                // 策略2: 全节点中找 contentDescription 含"发送" 的可点击节点
                if (sendNode == null) {
                    sendNode = AssistsCore.getAllNodes().firstOrNull { node ->
                        node.isClickable &&
                            (node.contentDescription?.toString() ?: "").contains("发送")
                    }
                    if (sendNode != null) LogWrapper.logAppend("✅ 策略2: contentDescription 含'发送' 找到发送按钮")
                }

                // 策略3: 找输入框右侧可点击的小控件（发送按钮紧靠输入框右侧）
                if (sendNode == null) {
                    val editText = AssistsCore.findByTags("android.widget.EditText").firstOrNull()
                    if (editText != null) {
                        val etBounds = editText.getBoundsInScreen()
                        val screenWidth = ScreenUtils.getScreenWidth()
                        sendNode = AssistsCore.getAllNodes().firstOrNull { node ->
                            val b = node.getBoundsInScreen()
                            node.isClickable &&
                                b.left >= etBounds.right - 20 &&
                                b.centerY() in (etBounds.top - 20)..(etBounds.bottom + 20) &&
                                b.right <= screenWidth + 10 &&
                                b.width() in 40..200
                        }
                        if (sendNode != null) LogWrapper.logAppend("✅ 策略3: 输入框右侧控件 找到发送按钮 bounds=${sendNode.getBoundsInScreen()}")
                    }
                }

                if (sendNode != null) {
                    // 优先用 gestureClick 确保点击精准（click() 有时对非 clickable 节点无效）
                    val sendBounds = sendNode.getBoundsInScreen()
                    val cx = sendBounds.centerX().toFloat()
                    val cy = sendBounds.centerY().toFloat()
                    LogWrapper.logAppend("点击发送按钮 at ($cx, $cy)")
                    CoroutineWrapper.launch { AssistsCore.gestureClick(cx, cy) }
                    CoroutineWrapper.launch { delay(600) }

                    // 验证发送成功：输入框应已清空
                    val editTextAfter = AssistsCore.findByTags("android.widget.EditText").firstOrNull()
                    val textAfter = editTextAfter?.text?.toString()?.trim() ?: ""
                    if (textAfter.isNotEmpty()) {
                        // 输入框未清空，尝试再点一次
                        LogWrapper.logAppend("⚠️ 发送后输入框未清空（'$textAfter'），再次点击发送...")
                        CoroutineWrapper.launch { AssistsCore.gestureClick(cx, cy) }
                        CoroutineWrapper.launch { delay(600) }
                    }

                    recordDm()
                    markCurrentUserProcessed("私信发送成功")
                    val currentDmLimit = getCurrentDmLimit()
                    LogWrapper.logAppend("✅ 私信发送完成，进度: $todayDmCount/$currentDmLimit")
                    if (isDmLimitReached()) {
                        LogWrapper.logAppend("✅ 已达到每次私信上限，结束本次运行")
                        return@next Step.get(DouyinStepTag.FINISH)
                    }
                    LogWrapper.logAppend("返回评论区继续找下一个高意向用户...")
                    val backKind = resolveAfterDmBack()
                    LogWrapper.logAppend("回退后页面判定: $backKind")
                    return@next when (backKind) {
                        PageKind.COMMENT_PANEL, PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.REVIEW_COMMENT_PANEL)
                        PageKind.SEARCH_RESULT -> Step.get(DouyinStepTag.FIND_POSTS)
                        else -> {
                            LogWrapper.logAppend("⚠️ 回退后页面不稳定，改为切下一个视频")
                            Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                        }
                    }
                }

                // ---- 发送按钮始终未找到 ----
                LogWrapper.logAppend("⚠️ 所有策略均未找到发送按钮，跳过此用户")
                markCurrentUserProcessed("找不到发送按钮")
                val backKind = resolveAfterDmBack()
                return@next when (backKind) {
                    PageKind.COMMENT_PANEL, PageKind.VIDEO_DETAIL -> Step.get(DouyinStepTag.REVIEW_COMMENT_PANEL)
                    PageKind.SEARCH_RESULT -> Step.get(DouyinStepTag.FIND_POSTS)
                    else -> Step.get(DouyinStepTag.SWIPE_NEXT_POST)
                }
            }

            // ========== 步骤7: 聊天（蓝色节点）==========
            collector.next(DouyinStepTag.CHAT_START) {
                LogWrapper.logAppend("=== 步骤7: 聊天 ===")
                LogWrapper.logAppend("等待用户回复...")

                // 等待用户回复（实际项目中可以监听消息）
                CoroutineWrapper.launch {
                    delay(5000)
                }

                // 当前版本未做真实消息判读，避免误导
                LogWrapper.logAppend("未检测到真实用户回复，按跟进策略继续")

                return@next Step.get(DouyinStepTag.SEND_FOLLOWUP)
            }

            collector.next(DouyinStepTag.SEND_FOLLOWUP) {
                LogWrapper.logAppend("发送价值介绍...")

                var introduce = getRandomIntroduce()
                while (containsSensitiveWords(introduce)) {
                    introduce = getRandomIntroduce()
                }

                AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                    editText.paste(introduce)
                    return@next Step.get(DouyinStepTag.INTRODUCE_CONTACT)
                }

                return@next Step.get(DouyinStepTag.INTRODUCE_CONTACT)
            }

            // ========== 步骤8: 联系方式介绍（蓝色节点）==========
            collector.next(DouyinStepTag.INTRODUCE_CONTACT) {
                LogWrapper.logAppend("=== 步骤8: 联系方式介绍 ===")

                val wechatId = ConfigManager.getWechatId()
                if (wechatId.isNullOrEmpty()) {
                    LogWrapper.logAppend("❌ 未读取到后台微信号，结束流程")
                    return@next Step.get(DouyinStepTag.FINISH)
                }

                // 发送联系方式
                val wechatMsg = getRandomWechatMsg() + wechatId
                LogWrapper.logAppend("发送微信号: $wechatId")

                AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                    editText.paste(wechatMsg)

                    AssistsCore.findByText("发送").forEach { it.click() }
                    return@next Step.get(DouyinStepTag.GUIDE_WECHAT)
                }

                return@next Step.get(DouyinStepTag.GUIDE_WECHAT)
            }

            collector.next(DouyinStepTag.GUIDE_WECHAT) {
                LogWrapper.logAppend("发送引导话术...")

                val guideMsg = getRandomGuideMsg()
                LogWrapper.logAppend("发送引导语: $guideMsg")

                AssistsCore.findByTags("android.widget.EditText").forEach { editText ->
                    editText.paste(guideMsg)
                    AssistsCore.findByText("发送").forEach { it.click() }
                    return@next Step.get(DouyinStepTag.RISK_CONTROL)
                }

                return@next Step.get(DouyinStepTag.RISK_CONTROL)
            }

            // ========== 步骤9: 风险控制（蓝色节点）==========
            collector.next(DouyinStepTag.RISK_CONTROL) {
                LogWrapper.logAppend("=== 步骤9: 风险控制统计 ===")

                LogWrapper.logAppend("📊 本次运行统计:")
                LogWrapper.logAppend("  - 评论次数: $todayCommentCount/$MAX_COMMENTS_PER_DAY")
                LogWrapper.logAppend("  - 私信次数: $todayDmCount/${getCurrentDmLimit()}")
                LogWrapper.logAppend("  - 风险评估: ${if (riskAssessmentPassed) "通过" else "未通过"}")

                // 随机等待后再继续（避免连续操作）
                CoroutineWrapper.launch {
                    randomWait(10000, 30000)
                }
                Thread.sleep(10000)  // 同步等待至少10秒

                LogWrapper.logAppend("========== 流程完成 ==========")
                LogWrapper.logAppend("📈 本次运行统计:")
                LogWrapper.logAppend("  ✓ 私信: $todayDmCount 次")
                LogWrapper.logAppend("========== 抖音私域获客流程完成 ==========")
                LogWrapper.logAppend("流程状态: 已完成")

                return@next Step.none  // 流程结束
            }

        // ========== 步骤: 流程结束 ==========
        collector.next(DouyinStepTag.FINISH) {
            LogWrapper.logAppend("========== 流程结束 ==========")
            return@next Step.none
        }
    }
}
