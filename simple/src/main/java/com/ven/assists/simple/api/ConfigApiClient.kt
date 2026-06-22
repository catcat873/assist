package com.ven.assists.simple.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 配置后台 API 客户端
 * 手机端通过激活码（X-Activation-Code）鉴权，拉取当前用户专属配置。
 */
object ConfigApiClient {

    private var baseUrl = "http://42.194.205.164:8000"

    /** 激活码，由 App 在登录/激活时通过 setActivationCode() 写入 */
    private var activationCode: String = ""

    fun setBaseUrl(url: String) {
        baseUrl = url.trimEnd('/')
        println("ConfigApiClient: baseUrl 已设置为: $baseUrl")
    }

    fun setActivationCode(code: String) {
        activationCode = code.trim()
        println("ConfigApiClient: activationCode 已设置")
    }

    fun getActivationCode(): String = activationCode

    // ─────────────────────────────────────────────────────
    //  统一配置拉取（推荐，一次获取全部配置）
    // ─────────────────────────────────────────────────────

    /**
     * 获取客户端完整配置（激活码鉴权）
     * 返回 null 表示网络或鉴权失败
     */
    suspend fun getClientConfig(): ClientConfig? = withContext(Dispatchers.IO) {
        try {
            val response = get("/api/client/config")
            val root = JSONObject(response)
            if (root.getInt("code") != 200) return@withContext null
            val data = root.getJSONObject("data")
            val cfg = data.getJSONObject("config")

            // 搜索关键词（完整对象，含 id 和 priority）
            val kwFullArr = if (cfg.has("search_keywords_full")) cfg.getJSONArray("search_keywords_full") else null
            val searchKeywords: List<SearchKeyword> = if (kwFullArr != null && kwFullArr.length() > 0) {
                (0 until kwFullArr.length()).map {
                    val kw = kwFullArr.getJSONObject(it)
                    SearchKeyword(
                        id = kw.getInt("id"),
                        keyword = kw.getString("keyword"),
                        priority = kw.optInt("priority", 5),
                        enabled = true,
                        usageCount = kw.optInt("usage_count", 0)
                    )
                }
            } else {
                val kwArr = cfg.getJSONArray("search_keywords")
                (0 until kwArr.length()).mapIndexed { idx, _ ->
                    SearchKeyword(id = idx, keyword = kwArr.getString(idx), priority = 5, enabled = true)
                }
            }

            // 完整话术列表（含 id）
            val scriptsFullArr = if (cfg.has("scripts_full")) cfg.getJSONArray("scripts_full") else JSONArray()
            val scriptsFull = (0 until scriptsFullArr.length()).map {
                val s = scriptsFullArr.getJSONObject(it)
                Script(
                    id = s.getInt("id"),
                    category = s.getString("category"),
                    content = s.getString("content"),
                    enabled = true,
                    usageCount = s.optInt("usage_count", 0)
                )
            }

            // 意向关键词
            val intentArr = cfg.getJSONArray("intent_keywords")
            val intentKeywords = (0 until intentArr.length()).map {
                val kw = intentArr.getJSONObject(it)
                IntentKeyword(
                    id = 0,
                    keyword = kw.getString("keyword"),
                    category = "high",
                    score = kw.getInt("score"),
                    enabled = true
                )
            }

            // 风控配置
            val riskObj = if (cfg.has("risk_control")) cfg.getJSONObject("risk_control") else JSONObject()
            val riskControl = if (riskObj.length() > 0) RiskControl(
                maxCommentsPerDay = riskObj.optInt("max_comments_per_day", 25),
                maxDmPerDay = riskObj.optInt("max_dm_per_day", 18),
                commentIntervalMin = riskObj.optInt("comment_interval_min", 30),
                commentIntervalMax = riskObj.optInt("comment_interval_max", 120),
                dmIntervalMin = riskObj.optInt("dm_interval_min", 60),
                dmIntervalMax = riskObj.optInt("dm_interval_max", 180),
                clickOffsetRange = riskObj.optInt("click_offset_range", 10),
                delayRangeMin = riskObj.optInt("delay_range_min", 300),
                delayRangeMax = riskObj.optInt("delay_range_max", 500)
            ) else null

            // 微信配置
            val wechatObj = if (cfg.has("wechat")) cfg.getJSONObject("wechat") else JSONObject()
            val wechatConfig = if (wechatObj.has("primary")) {
                val backupArr = wechatObj.getJSONArray("backups")
                WechatConfig(
                    primaryWechat = wechatObj.optString("primary", ""),
                    backupWechats = (0 until backupArr.length()).map { backupArr.getString(it) },
                    autoRotate = wechatObj.optBoolean("auto_rotate", false)
                )
            } else null

            ClientConfig(
                searchKeywords = searchKeywords as List<SearchKeyword>,
                scripts = scriptsFull,
                intentKeywords = intentKeywords,
                riskControl = riskControl,
                wechatConfig = wechatConfig
            )
        } catch (e: Exception) {
            println("ConfigApiClient: getClientConfig 失败: ${e.message}")
            null
        }
    }

    // ─────────────────────────────────────────────────────
    //  逐项拉取（保留兼容性，改由激活码鉴权）
    // ─────────────────────────────────────────────────────

    suspend fun getScripts(category: String): List<Script> = withContext(Dispatchers.IO) {
        try {
            val cfg = getClientConfig() ?: return@withContext emptyList()
            cfg.scripts.filter { it.category == category }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getRiskControl(deviceId: String? = null): RiskControl? {
        return getClientConfig()?.riskControl
    }

    suspend fun getWechatConfig(): WechatConfig? {
        return getClientConfig()?.wechatConfig
    }

    // ─────────────────────────────────────────────────────
    //  计数 / 激活 / 验证
    // ─────────────────────────────────────────────────────

    /** 记录关键词使用次数 +1（需要激活码） */
    suspend fun markSearchKeywordUsed(keywordId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = post("/api/keywords/search/$keywordId/use")
            JSONObject(response).getInt("code") == 200
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** 记录话术使用次数 +1（需要激活码） */
    suspend fun markScriptUsed(scriptId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = post("/api/scripts/$scriptId/use")
            JSONObject(response).getInt("code") == 200
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /** 验证激活码是否有效 */
    suspend fun verifyActivationCode(code: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val saved = activationCode
            activationCode = code
            val response = post("/api/auth/verify-code")
            activationCode = saved
            JSONObject(response).getInt("code") == 200
        } catch (e: Exception) {
            false
        }
    }

    /** 测试连接（使用激活码） */
    suspend fun testConnection(): Boolean = withContext(Dispatchers.IO) {
        try {
            if (activationCode.isEmpty()) {
                // 激活码未设置，只测试健康检查
                val response = get("/health")
                return@withContext response.contains("ok")
            }
            val response = get("/api/client/config")
            JSONObject(response).getInt("code") == 200
        } catch (e: Exception) {
            false
        }
    }

    suspend fun activateLicense(code: String, deviceId: String): LicenseResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("code", code).put("device_id", deviceId).toString()
            parseLicenseResult(post("/api/license/activate", payload))
        } catch (e: Exception) {
            LicenseResult(false, "请检查网络状况", 0)
        }
    }

    suspend fun validateLicense(code: String, deviceId: String): LicenseResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("code", code).put("device_id", deviceId).toString()
            parseLicenseResult(post("/api/license/validate", payload))
        } catch (e: Exception) {
            LicenseResult(false, "请检查网络状况", 0)
        }
    }

    // ─────────────────────────────────────────────────────
    //  HTTP 工具
    // ─────────────────────────────────────────────────────

    private fun get(path: String): String {
        val url = URL("$baseUrl$path")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Content-Type", "application/json")
            if (activationCode.isNotEmpty()) {
                conn.setRequestProperty("X-Activation-Code", activationCode)
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                return conn.inputStream.bufferedReader().readText()
            } else {
                throw Exception("HTTP Error: $code")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun post(path: String, body: String = "{}"): String {
        val url = URL("$baseUrl$path")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            if (activationCode.isNotEmpty()) {
                conn.setRequestProperty("X-Activation-Code", activationCode)
            }
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_OK) {
                return conn.inputStream.bufferedReader().readText()
            } else {
                throw Exception("HTTP Error: $code")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseLicenseResult(response: String): LicenseResult {
        val obj = JSONObject(response)
        val code = obj.optInt("code", 500)
        if (code != 200) return LicenseResult(false, obj.optString("message", "激活码无效"), 0)
        val data = obj.optJSONObject("data") ?: JSONObject()
        return LicenseResult(true, obj.optString("message", "success"), data.optInt("remaining_days", 0))
    }
}

// ─────────────────────────────────────────────────────
//  数据模型
// ─────────────────────────────────────────────────────

data class ClientConfig(
    val searchKeywords: List<SearchKeyword>,
    val scripts: List<Script>,
    val intentKeywords: List<IntentKeyword>,
    val riskControl: RiskControl?,
    val wechatConfig: WechatConfig?
)

data class SearchKeyword(
    val id: Int,
    val keyword: String,
    val priority: Int,
    val enabled: Boolean,
    val usageCount: Int = 0
)

data class Script(
    val id: Int,
    val category: String,
    val content: String,
    val enabled: Boolean,
    val usageCount: Int? = 0
)

data class IntentKeyword(
    val id: Int,
    val keyword: String,
    val category: String,
    val score: Int,
    val enabled: Boolean
)

data class RiskControl(
    val maxCommentsPerDay: Int,
    val maxDmPerDay: Int,
    val commentIntervalMin: Int,
    val commentIntervalMax: Int,
    val dmIntervalMin: Int,
    val dmIntervalMax: Int,
    val clickOffsetRange: Int,
    val delayRangeMin: Int,
    val delayRangeMax: Int
)

data class WechatConfig(
    val primaryWechat: String,
    val backupWechats: List<String>,
    val autoRotate: Boolean
)

data class LicenseResult(
    val success: Boolean,
    val message: String,
    val remainingDays: Int
)
