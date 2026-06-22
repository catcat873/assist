package com.ven.assists.simple.config

import com.ven.assists.simple.api.*
import com.ven.assists.simple.common.LogWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 配置管理器
 * 负责从后端同步配置并提供给自动化流程使用。
 * 每个用户通过激活码（X-Activation-Code）拉取专属配置，数据完全隔离。
 */
object ConfigManager {

    // 缓存的配置数据
    private var searchKeywords: List<SearchKeyword> = emptyList()
    private var commentScripts: List<Script> = emptyList()
    private var greetingScripts: List<Script> = emptyList()   // 打招呼话术
    private var introduceScripts: List<Script> = emptyList()  // 价值介绍话术
    private var wechatScripts: List<Script> = emptyList()     // 微信引导话术
    private var guideScripts: List<Script> = emptyList()      // 通用引导话术
    private var intentKeywords: List<IntentKeyword> = emptyList()
    private var riskControl: RiskControl? = null
    private var wechatConfig: WechatConfig? = null

    // 同步状态
    var isConnected = false
        private set
    var lastSyncTime: Long = 0
        private set

    /**
     * 初始化：设置后端地址 + 激活码
     */
    fun init(serverUrl: String, activationCode: String = "") {
        ConfigApiClient.setBaseUrl(serverUrl)
        if (activationCode.isNotEmpty()) {
            ConfigApiClient.setActivationCode(activationCode)
        }
        println("ConfigManager: 后端地址=$serverUrl，激活码=${if (activationCode.isEmpty()) "未设置" else "已设置"}")
    }

    /**
     * 单独设置/更新激活码（用户首次输入或切换时调用）
     */
    fun setActivationCode(code: String) {
        ConfigApiClient.setActivationCode(code)
        println("ConfigManager: 激活码已更新")
    }

    fun getActivationCode(): String = ConfigApiClient.getActivationCode()

    /**
     * 从后端同步所有配置（通过激活码一次性拉取）
     */
    suspend fun syncAll(): Boolean {
        return try {
            println("ConfigManager: 开始同步配置...")

            val cfg = ConfigApiClient.getClientConfig()
            if (cfg == null) {
                isConnected = false
                println("ConfigManager: 无法获取配置，请检查激活码和网络")
                LogWrapper.logAppend("❌ 配置同步失败：激活码无效或网络不通")
                return false
            }

            isConnected = true
            searchKeywords = cfg.searchKeywords
            commentScripts  = cfg.scripts.filter { it.category == "comment" }
            greetingScripts = cfg.scripts.filter { it.category == "greeting" }
            introduceScripts = cfg.scripts.filter { it.category == "introduce" }
            wechatScripts   = cfg.scripts.filter { it.category == "wechat" }
            guideScripts    = cfg.scripts.filter { it.category == "guide" }
            intentKeywords = cfg.intentKeywords
            riskControl = cfg.riskControl
            wechatConfig = cfg.wechatConfig
            lastSyncTime = System.currentTimeMillis()

            println("ConfigManager: 配置同步成功")
            println("  - 搜索关键词: ${searchKeywords.size} 条")
            println("  - 评论话术: ${commentScripts.size} 条")
            println("  - 打招呼话术: ${greetingScripts.size} 条")
            println("  - 价值介绍话术: ${introduceScripts.size} 条")
            println("  - 微信引导话术: ${wechatScripts.size} 条")
            println("  - 通用引导话术: ${guideScripts.size} 条")
            println("  - 意向关键词: ${intentKeywords.size} 条")
            println("  - 风控配置: ${if (riskControl != null) "已加载" else "未加载"}")
            println("  - 微信配置: ${if (wechatConfig != null) "已加载" else "未加载"}")
            LogWrapper.logAppend("✅ 配置同步成功（评论${commentScripts.size}条 打招呼${greetingScripts.size}条）")
            true
        } catch (e: Exception) {
            isConnected = false
            e.printStackTrace()
            println("ConfigManager: 配置同步失败 - ${e.message}")
            false
        }
    }

    fun syncAllAsync(onComplete: (Boolean) -> Unit = {}) {
        CoroutineScope(Dispatchers.IO).launch {
            val success = syncAll()
            onComplete(success)
        }
    }

    // ── 搜索关键词 ──────────────────────────────────────────

    fun getTopPrioritySearchKeyword(): SearchKeyword? = searchKeywords.firstOrNull()

    fun getSortedSearchKeywords(): List<SearchKeyword> = searchKeywords.sortedByDescending { it.priority }

    fun getRandomSearchKeyword(): String? = searchKeywords.firstOrNull()?.keyword

    fun getAllSearchKeywords(): List<String> = searchKeywords.map { it.keyword }

    fun recordSearchKeywordUsage(keywordId: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            val success = ConfigApiClient.markSearchKeywordUsed(keywordId)
            if (success) {
                searchKeywords = searchKeywords.map {
                    if (it.id == keywordId) it.copy(usageCount = it.usageCount + 1) else it
                }
                println("ConfigManager: 关键词使用次数已上报 id=$keywordId")
            } else {
                println("ConfigManager: 关键词使用次数上报失败 id=$keywordId")
            }
        }
    }

    // ── 话术 ─────────────────────────────────────────────────

    /** 随机取一条评论话术文本（顶层评论和回复都使用此话术） */
    fun getRandomCommentScript(): String? = getRandomCommentScriptObj()?.content

    /** 随机取一条评论话术对象（含 id，用于上报使用次数） */
    fun getRandomCommentScriptObj(): Script? {
        if (commentScripts.isEmpty()) return null
        return commentScripts.random()
    }

    /** 上报评论话术使用次数（异步，不阻塞流程） */
    fun recordCommentScriptUsage(scriptId: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            val ok = ConfigApiClient.markScriptUsed(scriptId)
            if (ok) {
                commentScripts = commentScripts.map {
                    if (it.id == scriptId) it.copy(usageCount = (it.usageCount ?: 0) + 1) else it
                }
                println("ConfigManager: 评论话术使用次数上报成功 id=$scriptId")
            } else {
                println("ConfigManager: 评论话术使用次数上报失败 id=$scriptId")
            }
        }
    }

    /** 随机取一条打招呼话术（私信第一句）*/
    fun getRandomGreetingScript(): String? = greetingScripts.randomOrNull()?.content

    /** 随机取一条价值介绍话术 */
    fun getRandomIntroduceScript(): String? = introduceScripts.randomOrNull()?.content

    /** 随机取一条微信引导话术 */
    fun getRandomWechatScript(): String? = wechatScripts.randomOrNull()?.content

    /** 随机取一条通用引导话术 */
    fun getRandomGuideScript(): String? = guideScripts.randomOrNull()?.content

    // ── 意向关键词 ────────────────────────────────────────────

    fun calculateIntentScore(text: String): Int {
        if (intentKeywords.isEmpty()) return 0
        var total = 0
        for (kw in intentKeywords) {
            if (text.contains(kw.keyword, ignoreCase = true)) total += kw.score
        }
        return total.coerceIn(0, 100)
    }

    // ── 风控 ─────────────────────────────────────────────────

    fun getRiskControl(): RiskControl? = riskControl

    fun getCommentInterval(): Long {
        val c = riskControl ?: return 60_000L
        return Random.nextLong(c.commentIntervalMin * 1000L, c.commentIntervalMax * 1000L)
    }

    fun getDmInterval(): Long {
        val c = riskControl ?: return 120_000L
        return Random.nextLong(c.dmIntervalMin * 1000L, c.dmIntervalMax * 1000L)
    }

    fun getClickOffsetRange(): Int = riskControl?.clickOffsetRange ?: 10

    fun getRandomDelay(): Long {
        val c = riskControl ?: return 500L
        return Random.nextLong(c.delayRangeMin.toLong(), c.delayRangeMax.toLong())
    }

    // ── 微信 ─────────────────────────────────────────────────

    fun getWechatId(): String? {
        val c = wechatConfig ?: return null
        if (c.autoRotate && c.backupWechats.isNotEmpty()) {
            return (listOf(c.primaryWechat) + c.backupWechats).random()
        }
        return c.primaryWechat
    }

    fun replaceScriptVariables(script: String): String {
        var result = script
        val wechatId = getWechatId()
        if (wechatId != null) {
            result = result.replace("{微信号}", wechatId).replace("{wechat}", wechatId)
        }
        return result
    }

    // ── 摘要 ─────────────────────────────────────────────────

    fun getSummary(): String = """
        配置状态:
        - 连接状态: ${if (isConnected) "已连接" else "未连接"}
        - 最后同步: ${if (lastSyncTime > 0) java.text.SimpleDateFormat("HH:mm:ss").format(lastSyncTime) else "从未"}
        - 搜索关键词: ${searchKeywords.size} 条（${searchKeywords.map { it.keyword }.joinToString(", ")}）
        - 评论话术: ${commentScripts.size} 条
        - 打招呼话术: ${greetingScripts.size} 条
        - 价值介绍话术: ${introduceScripts.size} 条
        - 微信引导话术: ${wechatScripts.size} 条
        - 通用引导话术: ${guideScripts.size} 条
        - 意向关键词: ${intentKeywords.size} 条
        - 风控配置: ${if (riskControl != null) "✓" else "✗"}
        - 微信配置: ${if (wechatConfig != null) "✓" else "✗"}
    """.trimIndent()
}
