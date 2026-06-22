# 快速开始：Web 配置 + Android 自动化

## 5 分钟快速上手

### 1. 启动配置后台（电脑端）

```bash
cd douyin-config-backend
start-with-ip.bat
```

会自动显示你的 IP 地址和访问链接。

### 2. 配置参数（Web 界面）

打开浏览器访问 `http://localhost:3000`

配置以下内容：
- **搜索关键词**：抖音搜索的关键词
- **评论话术**：自动评论的内容模板
- **私信话术**：私信用户的内容模板
- **意向关键词**：识别高意向用户的关键词
- **风控参数**：操作频率、间隔时间等
- **微信配置**：引流的微信号

### 3. Android 客户端连接（手机端）

在你的自动化代码中添加：

```kotlin
import com.ven.assists.simple.config.ConfigManager

// 初始化（替换为你的电脑 IP）
ConfigManager.init("http://192.168.1.100:8000")

// 同步配置
ConfigManager.syncAllAsync { success ->
    if (success) {
        println("配置同步成功")
        // 开始自动化流程
        startAutomation()
    }
}
```

### 4. 使用配置

```kotlin
// 获取搜索关键词
val keyword = ConfigManager.getRandomSearchKeyword()

// 获取评论话术
val comment = ConfigManager.getRandomCommentScript()
val finalComment = ConfigManager.replaceScriptVariables(comment)

// 检测用户意向
val score = ConfigManager.calculateIntentScore(userText)

// 获取风控间隔
val interval = ConfigManager.getCommentInterval()
Thread.sleep(interval)
```

## 完整示例

```kotlin
class DouyinAutomation {
    
    fun start() {
        // 1. 初始化配置
        ConfigManager.init("http://192.168.1.100:8000")
        
        // 2. 同步配置
        CoroutineWrapper.launch {
            if (!ConfigManager.syncAll()) {
                println("配置同步失败")
                return@launch
            }
            
            // 3. 执行自动化
            runAutomation()
        }
    }
    
    private suspend fun runAutomation() {
        // 获取所有关键词
        val keywords = ConfigManager.getAllSearchKeywords()
        
        for (keyword in keywords) {
            // 搜索
            searchKeyword(keyword)
            
            // 浏览视频
            browseVideos()
            
            // 发送评论
            val comment = ConfigManager.getRandomCommentScript()
            if (comment != null) {
                sendComment(ConfigManager.replaceScriptVariables(comment))
            }
            
            // 等待间隔（风控）
            delay(ConfigManager.getCommentInterval())
        }
    }
}
```

## 测试连接

```kotlin
// 测试配置同步
ConfigTest.testSync("http://192.168.1.100:8000")

// 模拟自动化流程
ConfigTest.simulateAutomation("http://192.168.1.100:8000")
```

## 故障排查

### 连接失败？

1. **检查网络**：手机和电脑是否连接同一个 WiFi
2. **检查 IP**：运行 `ipconfig` 确认 IP 地址
3. **检查服务**：访问 `http://localhost:8000/docs` 确认后端运行
4. **检查防火墙**：允许 8000 端口入站

### 使用 USB 调试

如果不在同一网络，可以使用 adb 端口转发：

```bash
adb reverse tcp:8000 tcp:8000
```

然后使用 `http://localhost:8000`

## 配置流程图

```
┌──────────────┐
│ 1. 启动后台  │
│   (电脑)     │
└──────┬───────┘
       │
       ▼
┌──────────────┐
│ 2. Web 配置  │
│   (浏览器)   │
└──────┬───────┘
       │
       ▼
┌──────────────┐
│ 3. 同步配置  │
│   (手机)     │
└──────┬───────┘
       │
       ▼
┌──────────────┐
│ 4. 执行自动化│
│   (手机)     │
└──────────────┘
```

## 优势

✅ **可视化配置**：无需修改代码，Web 界面直接配置
✅ **实时生效**：修改配置后重新同步即可
✅ **集中管理**：多个设备共享同一套配置
✅ **灵活调整**：随时调整话术、关键词、风控参数
✅ **数据持久化**：配置保存在数据库，不会丢失

## 下一步

- 查看完整文档：`docs/CONFIG_INTEGRATION.md`
- 查看 API 文档：`http://localhost:8000/docs`
- 查看设计文档：`.kiro/specs/douyin-config-backend/design.md`
