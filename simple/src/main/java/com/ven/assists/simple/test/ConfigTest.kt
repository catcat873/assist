package com.ven.assists.simple.test

import com.ven.assists.simple.config.ConfigManager
import com.ven.assists.utils.CoroutineWrapper
import kotlinx.coroutines.delay

/**
 * 配置同步测试
 * 用于测试 Android 客户端与配置后台的连接
 */
object ConfigTest {
    
    /**
     * 测试配置同步
     * @param serverUrl 后端地址，例如 "http://192.168.1.100:8000"
     */
    fun testSync(serverUrl: String) {
        println("========================================")
        println("配置同步测试")
        println("========================================")
        println("服务器地址: $serverUrl")
        println()
        
        // 初始化
        ConfigManager.init(serverUrl)
        
        // 异步同步配置
        ConfigManager.syncAllAsync { success ->
            if (success) {
                println("✓ 配置同步成功！")
                println()
                println(ConfigManager.getSummary())
                println()
                
                // 测试各项功能
                testFeatures()
            } else {
                println("✗ 配置同步失败")
                println("请检查：")
                println("1. 服务器地址是否正确")
                println("2. 手机和电脑是否在同一网络")
                println("3. 后端服务是否正在运行")
                println("4. 防火墙是否阻止了连接")
            }
        }
    }
    
    /**
     * 测试各项功能
     */
    private fun testFeatures() {
        println("========================================")
        println("功能测试")
        println("========================================")
        println()
        
        // 测试搜索关键词
        println("【搜索关键词】")
        val keywords = ConfigManager.getAllSearchKeywords()
        if (keywords.isNotEmpty()) {
            println("共 ${keywords.size} 个关键词:")
            keywords.take(3).forEach { println("  - $it") }
            if (keywords.size > 3) println("  ...")
            
            val randomKeyword = ConfigManager.getRandomSearchKeyword()
            println("随机选择: $randomKeyword")
        } else {
            println("  (无数据)")
        }
        println()
        
        // 测试评论话术
        println("【评论话术】")
        val comment = ConfigManager.getRandomCommentScript()
        if (comment != null) {
            val finalComment = ConfigManager.replaceScriptVariables(comment)
            println("原始: $comment")
            println("替换后: $finalComment")
        } else {
            println("  (无数据)")
        }
        println()
        
        // 测试私信话术
        println("【打招呼话术】")
        val greeting = ConfigManager.getRandomGreetingScript()
        if (greeting != null) {
            val finalGreeting = ConfigManager.replaceScriptVariables(greeting)
            println("原始: $greeting")
            println("替换后: $finalGreeting")
        } else {
            println("  (无数据，请在后台「打招呼话术」分类添加内容)")
        }
        println()
        
        // 测试意向检测
        println("【意向检测】")
        val testTexts = listOf(
            "想学习副业赚钱",
            "有什么好的项目推荐吗",
            "这个视频不错",
            "怎么联系你"
        )
        testTexts.forEach { text ->
            val score = ConfigManager.calculateIntentScore(text)
            println("  \"$text\" -> 意向分数: $score")
        }
        println()
        
        // 测试风控配置
        println("【风控配置】")
        val riskControl = ConfigManager.getRiskControl()
        if (riskControl != null) {
            println("  评论间隔: ${riskControl.commentIntervalMin}-${riskControl.commentIntervalMax} 秒")
            println("  私信间隔: ${riskControl.dmIntervalMin}-${riskControl.dmIntervalMax} 秒")
            println("  点击偏移: ±${riskControl.clickOffsetRange} 像素")
            println("  随机延迟: ${riskControl.delayRangeMin}-${riskControl.delayRangeMax} 毫秒")
            
            println()
            println("  实际使用:")
            println("    评论间隔: ${ConfigManager.getCommentInterval() / 1000} 秒")
            println("    私信间隔: ${ConfigManager.getDmInterval() / 1000} 秒")
            println("    随机延迟: ${ConfigManager.getRandomDelay()} 毫秒")
        } else {
            println("  (无数据)")
        }
        println()
        
        // 测试微信配置
        println("【微信配置】")
        val wechatId = ConfigManager.getWechatId()
        if (wechatId != null) {
            println("  当前微信号: $wechatId")
        } else {
            println("  (无数据)")
        }
        println()
        
        println("========================================")
        println("测试完成！")
        println("========================================")
    }
    
    /**
     * 模拟自动化流程
     */
    fun simulateAutomation(serverUrl: String) {
        println("========================================")
        println("模拟自动化流程")
        println("========================================")
        println()
        
        ConfigManager.init(serverUrl)
        
        CoroutineWrapper.launch {
            // 同步配置
            val success = ConfigManager.syncAll()
            if (!success) {
                println("配置同步失败，无法继续")
                return@launch
            }
            
            println("开始模拟自动化流程...")
            println()
            
            // 模拟搜索关键词
            val keywords = ConfigManager.getAllSearchKeywords()
            for ((index, keyword) in keywords.take(2).withIndex()) {
                println("[$index] 搜索关键词: $keyword")
                delay(1000)
                
                // 模拟浏览视频
                println("    浏览视频...")
                delay(2000)
                
                // 模拟发送评论
                val comment = ConfigManager.getRandomCommentScript()
                if (comment != null) {
                    val finalComment = ConfigManager.replaceScriptVariables(comment)
                    println("    发送评论: $finalComment")
                }
                
                // 等待间隔
                val interval = ConfigManager.getCommentInterval()
                println("    等待 ${interval / 1000} 秒...")
                delay(interval)
                println()
            }
            
            println("模拟流程完成！")
        }
    }
}
