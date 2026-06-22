package com.ven.assists.simple.step

import android.accessibilityservice.AccessibilityService
import android.util.Log
import com.blankj.utilcode.util.AppUtils
import com.ven.assists.AssistsCore
import com.ven.assists.AssistsCore.click
import com.ven.assists.AssistsCore.findByText
import com.ven.assists.AssistsCore.findFirstParentClickable
import com.ven.assists.AssistsCore.gestureClick
import com.ven.assists.AssistsCore.getBoundsInScreen
import com.ven.assists.AssistsCore.scrollForward
import com.ven.assists.service.AssistsService
import com.ven.assists.simple.common.LogWrapper
import com.ven.assists.simple.overlays.OverlayWeCom
import com.ven.assists.simple.overlays.OverlayWeComLog
import com.ven.assists.stepper.Step
import com.ven.assists.stepper.StepCollector
import com.ven.assists.stepper.StepImpl
import com.ven.assists.web.mlkit.MlkitScreenTextUtils
import kotlinx.coroutines.delay

class WeComClearCacheFlow : StepImpl() {

    companion object {
        const val PKG = "com.tencent.wework"

        // 清理前读取的大小文本
        var cacheSizeBefore: String = ""
        var resourceSizeBefore: String = ""
        // 清理后读取的大小文本
        var cacheSizeAfter: String = ""
        var resourceSizeAfter: String = ""

        // 大小文本匹配正则：如 "128 MB"、"1.2 GB"、"0 B"、"512 KB"
        private val SIZE_REGEX = Regex("""\d+(?:\.\d+)?\s*[KMGT]?B""", RegexOption.IGNORE_CASE)

        fun log(msg: String) {
            Log.d("WeComFlow", msg)
            LogWrapper.logAppend(msg)
            OverlayWeCom.updateStatus(msg)
        }
    }

    override fun onImpl(collector: StepCollector) {

        // ── 1. 启动企业微信 ────────────────────────────────────────────────
        collector.next(WeComStepTag.LAUNCH_WECOM) {
            log("▶ 先回到桌面...")
            // 先按 HOME 键回到桌面，确保能完整切换到企业微信（避免悬浮窗遮挡应用切换）
            AssistsService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            delay(800)
            log("▶ 启动企业微信...")
            AppUtils.launchApp(PKG)
            delay(2500)
            return@next Step.get(WeComStepTag.NAVIGATE_TO_HOME)
        }

        // ── 2. 等待首页（消息列表）加载完成 ─────────────────────────────────
        collector.next(WeComStepTag.NAVIGATE_TO_HOME) {
            val pkg = AssistsCore.getPackageName()
            if (pkg != PKG) {
                log("⏳ 等待企业微信启动... 当前: $pkg")
                delay(1500)
                return@next Step.repeat
            }
            // 检测消息列表RecyclerView或「消息」文字，确认在首页
            val onHome = AssistsCore.findByTags("androidx.recyclerview.widget.RecyclerView")
                .any { it.packageName == PKG } ||
                    AssistsCore.findByText("消息").any { it.packageName == PKG }
            if (!onHome) {
                log("⏳ 等待首页加载...")
                delay(1000)
                return@next Step.repeat
            }
            log("✅ 已进入企业微信首页")
            return@next Step.get(WeComStepTag.CLICK_AVATAR)
        }

        // ── 3. 点击顶部左侧头像 ───────────────────────────────────────────
        collector.next(WeComStepTag.CLICK_AVATAR) {
            log("👆 点击顶部头像...")
            // 头像在 id/ndw，位于屏幕顶部左侧区域 [0,133][189,301]
            // 优先用 resource-id 找，找不到时用坐标手势点击
            val avatarNode = AssistsCore.findById("$PKG:id/ndw").firstOrNull()
            if (avatarNode != null) {
                val bounds = avatarNode.getBoundsInScreen()
                AssistsCore.gestureClick(
                    bounds.centerX().toFloat(),
                    bounds.centerY().toFloat()
                )
            } else {
                // 首页头像区大约在屏幕顶左 [0,133][189,301]，取中心
                val screenH = AssistsService.instance?.resources?.displayMetrics?.heightPixels ?: 2800
                val screenW = AssistsService.instance?.resources?.displayMetrics?.widthPixels ?: 1260
                // 按 XML 中比例计算（原始屏幕 1260×2800）
                val tapX = (189 / 1260f) * screenW / 2f
                val tapY = ((133 + 301) / 2f / 2800f) * screenH
                AssistsCore.gestureClick(tapX, tapY)
            }
            delay(1500)
            return@next Step.get(WeComStepTag.CLICK_SETTINGS)
        }

        // ── 4. 点击「设置」 ───────────────────────────────────────────────
        collector.next(WeComStepTag.CLICK_SETTINGS) {
            log("👆 进入设置...")
            // 企业微信菜单项文字节点本身 clickable=false，需向上找到可点击的行容器
            val settingsNode = AssistsCore.findByText("设置")
                .filter { it.packageName == PKG && it.text?.toString() == "设置" }
                .firstOrNull()
            if (settingsNode == null) {
                log("❌ 未找到「设置」入口，请确认已进入个人页面")
                return@next Step.none
            }
            settingsNode.findFirstParentClickable()?.click() ?: settingsNode.click()
            delay(1500)
            return@next Step.get(WeComStepTag.CLICK_GENERAL)
        }

        // ── 5. 点击「通用」 ───────────────────────────────────────────────
        // 根据设置页面 XML：
        //   text="通用" -> id/cld(不可点) -> id/cle -> id/clf -> id/clo -> id/lqb(clickable=true) ← 第3级祖先
        // 使用 findFirstParentClickable() 自动向上找到可点击行容器
        collector.next(WeComStepTag.CLICK_GENERAL) {
            log("👆 进入通用...")
            val node = AssistsCore.findByText("通用")
                .filter { it.packageName == PKG && it.text?.toString() == "通用" }
                .firstOrNull()
            if (node == null) {
                log("❌ 未找到「通用」选项，当前页面可能不是设置页")
                return@next Step.none
            }
            node.findFirstParentClickable()?.click() ?: node.click()
            delay(1500)
            return@next Step.get(WeComStepTag.CLICK_STORAGE)
        }

        // ── 6. 点击「存储空间」（需滚动到底部才可见）────────────────────────
        // 通用页面是 ListView（id/awn），「存储空间」在列表末尾，需要先滚动找到它。
        // 列表项 clickable=false，用 gestureClick 点击行中心坐标。
        collector.next(WeComStepTag.CLICK_STORAGE) {
            log("👆 寻找存储空间选项（可能需要向下滚动）...")
            val listViewId = "$PKG:id/awn"
            var found = false
            repeat(8) { attempt ->
                if (found) return@repeat
                val node = AssistsCore.findByText("存储空间")
                    .filter { it.packageName == PKG && it.text?.toString() == "存储空间" }
                    .firstOrNull()
                if (node != null) {
                    val bounds = node.getBoundsInScreen()
                    log("✅ 找到「存储空间」，点击...")
                    AssistsCore.gestureClick(
                        bounds.centerX().toFloat(),
                        bounds.centerY().toFloat()
                    )
                    found = true
                } else {
                    log("⏬ 第 ${attempt + 1} 次滚动查找存储空间...")
                    AssistsCore.findById(listViewId).firstOrNull()?.scrollForward()
                    delay(600)
                }
            }
            if (!found) {
                log("❌ 滚动 8 次后仍未找到「存储空间」，当前页面可能不是通用设置页")
                return@next Step.none
            }
            delay(2000)
            return@next Step.get(WeComStepTag.READ_SIZES_BEFORE)
        }

        // ── 7. OCR 读取清理前各项大小 ────────────────────────────────────
        collector.next(WeComStepTag.READ_SIZES_BEFORE) {
            // 日志窗口透明化+不可触摸，避免遮挡存储空间页面的 OCR 识别和 gestureClick
            OverlayWeComLog.setTransparent(true)
            delay(300) // 等待 alpha 动画完成
            // ── 调试截图：保存到外部存储，可直接用文件管理器查看 ────────────
            val debugDir = AssistsService.instance?.getExternalFilesDir(null)
            val debugFile = if (debugDir != null) {
                AssistsCore.takeScreenshotSave(file = java.io.File(debugDir, "${System.currentTimeMillis()}.png"))
            } else {
                AssistsCore.takeScreenshotSave()
            }
            log("📸 调试截图已保存：${debugFile?.absolutePath ?: "失败"}")
            log("📊 OCR 读取当前存储占用...")
            val result = readStorageSizesViaOcr()
            cacheSizeBefore = result.first
            resourceSizeBefore = result.second
            log("📦 缓存（清理前）：$cacheSizeBefore")
            log("📦 资源文件（清理前）：$resourceSizeBefore")
            return@next Step.get(WeComStepTag.CLEAR_CACHE)
        }

        // ── 8. OCR 找到并点击第一个「清理」（缓存）────────────────────────
        collector.next(WeComStepTag.CLEAR_CACHE) {
            log("🧹 点击「清理缓存」...")
            val cleared = clickClearButtonViaOcr(index = 0)
            if (!cleared) {
                log("⚠️ OCR 未找到缓存清理按钮，跳过")
            }
            delay(800)
            return@next Step.get(WeComStepTag.CONFIRM_CLEAR_CACHE)
        }

        // ── 9. 处理缓存清理确认弹窗 ──────────────────────────────────────
        collector.next(WeComStepTag.CONFIRM_CLEAR_CACHE) {
            confirmDialog()
            delay(2500)
            return@next Step.get(WeComStepTag.CLEAR_RESOURCES)
        }

        // ── 10. OCR 找到并点击第二个「清理」（资源文件）──────────────────
        collector.next(WeComStepTag.CLEAR_RESOURCES) {
            log("🧹 点击「清理资源文件」...")
            val cleared = clickClearButtonViaOcr(index = 1)
            if (!cleared) {
                log("⚠️ OCR 未找到资源文件清理按钮，跳过")
            }
            delay(800)
            return@next Step.get(WeComStepTag.CONFIRM_CLEAR_RES)
        }

        // ── 11. 处理资源文件清理确认弹窗 ─────────────────────────────────
        collector.next(WeComStepTag.CONFIRM_CLEAR_RES) {
            confirmDialog()
            delay(4000)  // 资源文件可能较大，多等一会儿
            return@next Step.get(WeComStepTag.READ_SIZES_AFTER)
        }

        // ── 12. OCR 读取清理后各项大小 ───────────────────────────────────
        collector.next(WeComStepTag.READ_SIZES_AFTER) {
            log("📊 OCR 读取清理后存储占用...")
            val result = readStorageSizesViaOcr()
            cacheSizeAfter = result.first
            resourceSizeAfter = result.second
            log("📦 缓存（清理后）：$cacheSizeAfter")
            log("📦 资源文件（清理后）：$resourceSizeAfter")
            return@next Step.get(WeComStepTag.SHOW_RESULT)
        }

        // ── 13. 展示结果（含清理了多少）─────────────────────────────────
        collector.next(WeComStepTag.SHOW_RESULT) {
            // 恢复日志窗口显示
            OverlayWeComLog.setTransparent(false)
            val cacheCleared  = parseSize(cacheSizeBefore)  - parseSize(cacheSizeAfter)
            val resCleared    = parseSize(resourceSizeBefore) - parseSize(resourceSizeAfter)
            val cacheClearedStr   = if (cacheCleared  >= 0) formatBytes(cacheCleared)  else "N/A"
            val resClearedStr     = if (resCleared    >= 0) formatBytes(resCleared)    else "N/A"
            log("════════ 清理完成 ════════")
            log("缓存：$cacheSizeBefore → $cacheSizeAfter（清理了 $cacheClearedStr）")
            log("资源文件：$resourceSizeBefore → $resourceSizeAfter（清理了 $resClearedStr）")
            OverlayWeCom.showResult(
                cacheBefore    = cacheSizeBefore,
                cacheAfter     = cacheSizeAfter,
                resourceBefore = resourceSizeBefore,
                resourceAfter  = resourceSizeAfter
            )
            return@next Step.get(WeComStepTag.FINISH)
        }

        // ── 14. 结束 ──────────────────────────────────────────────────────
        collector.next(WeComStepTag.FINISH) {
            OverlayWeCom.onFlowFinished()
            return@next Step.none
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 工具方法
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * OCR 读取存储空间页面的两个清理项大小（缓存、资源文件）。
     * 存储空间页面是纯 Compose UI，无障碍树不暴露子节点，只能靠截图 OCR。
     * 策略：扫全屏所有文字 → 找到所有「清理」按钮位置 → 找同行最近的大小文本。
     * 返回 Pair(缓存大小, 资源文件大小)。
     */
    private suspend fun readStorageSizesViaOcr(): Pair<String, String> {
        val allPositions = MlkitScreenTextUtils.getScreenTextPositions()
            .getOrNull()?.positions
        if (allPositions == null) {
            log("⚠️ OCR 读取失败，无法识别屏幕文字")
            return Pair("未知", "未知")
        }

        // 调试：输出所有识别到的文字
        val debugText = allPositions.joinToString(" | ") { "${it.text}@(${it.left},${it.top})" }
        log("🔍 OCR 全文：$debugText")

        // 找到所有文字为「清理」的位置（按 Y 排序），对应页面上的两个清理按钮
        val clearBtnPositions = allPositions
            .filter { it.text.trim() == "清理" }
            .sortedBy { it.top }

        log("🔍 找到 ${clearBtnPositions.size} 个「清理」按钮")

        fun findSizeNearY(targetY: Int): String {
            // 找与目标行最近（Y 轴距离 < 400px）且文字匹配大小格式的文本块
            return allPositions
                .filter { pos -> SIZE_REGEX.containsMatchIn(pos.text) && Math.abs(pos.top - targetY) < 400 }
                .minByOrNull { Math.abs(it.top - targetY) }
                ?.text ?: "未知"
        }

        val cacheSize    = clearBtnPositions.getOrNull(0)?.let { findSizeNearY(it.top) } ?: "未知"
        val resourceSize = clearBtnPositions.getOrNull(1)?.let { findSizeNearY(it.top) } ?: "未知"
        return Pair(cacheSize, resourceSize)
    }

    /**
     * OCR 找到第 [index] 个「清理」按钮坐标并 gestureClick 点击。
     * 按 Y 坐标排序：index=0 → 缓存清理，index=1 → 资源文件清理。
     * 返回是否成功找到并点击。
     */
    private suspend fun clickClearButtonViaOcr(index: Int): Boolean {
        val positions = MlkitScreenTextUtils.findPhrasePositionsOnScreen("清理")
            .getOrNull()?.targetPositions
        if (positions.isNullOrEmpty()) {
            log("⚠️ OCR 未识别到任何「清理」文字")
            return false
        }
        val sorted = positions.sortedBy { it.top }
        val btn = sorted.getOrNull(index) ?: run {
            log("⚠️ OCR 只找到 ${sorted.size} 个「清理」，需要第 ${index + 1} 个")
            return false
        }
        val cx = ((btn.left + btn.right) / 2).toFloat()
        val cy = ((btn.top + btn.bottom) / 2).toFloat()
        log("👆 OCR gestureClick「清理」@(${"%.0f".format(cx)}, ${"%.0f".format(cy)})")
        AssistsCore.gestureClick(cx, cy)
        return true
    }

    /**
     * 检测是否出现确认弹窗并点击确认。
     * 优先用无障碍节点查找（标准 AlertDialog），失败时退到 OCR gestureClick。
     */
    private suspend fun confirmDialog() {
        delay(600)
        val confirmKeywords = listOf("确定", "确认")

        // 1. 无障碍方式
        for (keyword in confirmKeywords) {
            val node = AssistsCore.findByText(keyword)
                .filter { it.packageName == PKG && it.isClickable }
                .firstOrNull()
            if (node != null) {
                log("✅ 检测到确认弹窗（无障碍），点击「$keyword」")
                node.click()
                delay(500)
                return
            }
        }

        // 2. OCR 兜底（Compose 弹窗）
        for (keyword in confirmKeywords) {
            val pos = MlkitScreenTextUtils.findPhrasePositionsOnScreen(keyword)
                .getOrNull()?.targetPositions?.firstOrNull()
            if (pos != null) {
                val cx = ((pos.left + pos.right) / 2).toFloat()
                val cy = ((pos.top + pos.bottom) / 2).toFloat()
                log("✅ 检测到确认弹窗（OCR），点击「$keyword」@(${"%.0f".format(cx)}, ${"%.0f".format(cy)})")
                AssistsCore.gestureClick(cx, cy)
                delay(500)
                return
            }
        }
    }

    /** 将大小文本解析为字节数，解析失败返回 -1。 */
    private fun parseSize(sizeStr: String): Long {
        val match = SIZE_REGEX.find(sizeStr) ?: return -1L
        val parts = match.value.trim().split(Regex("\\s+"))
        val num   = parts[0].toDoubleOrNull() ?: return -1L
        val unit  = if (parts.size > 1) parts[1].uppercase() else "B"
        return when (unit) {
            "B"  -> num.toLong()
            "KB" -> (num * 1_024).toLong()
            "MB" -> (num * 1_048_576).toLong()
            "GB" -> (num * 1_073_741_824L).toLong()
            "TB" -> (num * 1_099_511_627_776L).toLong()
            else -> num.toLong()
        }
    }

    /** 将字节数格式化为人类可读字符串。 */
    private fun formatBytes(bytes: Long): String {
        if (bytes < 0)              return "未知"
        if (bytes < 1_024)          return "$bytes B"
        if (bytes < 1_048_576)      return "%.1f KB".format(bytes / 1_024.0)
        if (bytes < 1_073_741_824L) return "%.1f MB".format(bytes / 1_048_576.0)
        return "%.2f GB".format(bytes / 1_073_741_824.0)
    }
}
