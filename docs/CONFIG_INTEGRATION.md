# 配置后台集成指南

## 概述

本文档说明如何让 Android 客户端连接到电脑上的配置后台，实现 Web 界面配置与手机自动化的打通。

## 架构图

```
┌─────────────────┐         ┌──────────────────┐         ┌─────────────────┐
│   Web 前端      │ ◄─────► │   FastAPI 后端   │ ◄─────► │  Android 客户端 │
│  (配置界面)     │         │   (配置 API)     │         │  (自动化执行)   │
└─────────────────┘         └──────────────────┘         └─────────────────┘
   localhost:3000              localhost:8000            192.168.1.x
```

## 步骤 1：启动配置后台

### 使用 Docker（推荐）

```bash
cd douyin-config-backend
docker-compose up -d
```

访问：
- Web 界面：http://localhost:3000
- API 文档：http://localhost:8000/docs

### 不使用 Docker

**后端：**
```bash
cd douyin-config-backend/backend
pip install -r requirements.txt
python main.py
```

**前端：**
```bash
cd douyin-config-backend/frontend
npm install
npm run dev
```

## 步骤 2：获取电脑 IP 地址

### Windows

```cmd
ipconfig
```

查找 "IPv4 地址"，例如：`192.168.1.100`

### 确保手机和电脑在同一局域网

- 连接同一个 WiFi
- 或使用 USB 调试 + adb 端口转发

## 步骤 3：配置 Android 客户端

### 方法 A：在代码中设置（开发阶段）

在 `DouyinFlowV2.kt` 或应用启动时添加：

```kotlin
import com.ven.assists.simple.config.ConfigManager

// 在自动化流程开始前初始化
ConfigManager.init("http://192.168.1.100:8000")  // 替换为你的电脑 IP

// 同步配置
ConfigManager.syncAllAsync { success ->
    if (success) {
        println("配置同步成功")
        println(ConfigManager.getSummary())
    } else {
        println("配置同步失败")
    }
}
```

### 方法 B：通过界面设置（生产阶段）

创建一个设置界面，让用户输入服务器地址。

## 步骤 4：在自动化流程中使用配置

### 示例：使用搜索关键词

```kotlin
// 获取随机搜索关键词
val keyword = ConfigManager.getRandomSearchKeyword()
if (keyword != null) {
    println("使用关键词: $keyword")
    // 在搜索框输入关键词
}
```

### 示例：使用评论话术

```kotlin
// 获取随机评论话术
val comment = ConfigManager.getRandomCommentScript()
if (comment != null) {
    val finalComment = ConfigManager.replaceScriptVariables(comment)
    println("评论内容: $finalComment")
    // 发送评论
}
```

### 示例：使用风控配置

```kotlin
// 获取评论间隔时间
val interval = ConfigManager.getCommentInterval()
println("等待 ${interval / 1000} 秒后继续...")
Thread.sleep(interval)

// 获取点击偏移
val offset = ConfigManager.getClickOffsetRange()
// 在点击时添加随机偏移
```

### 示例：检测用户意向

```kotlin
// 分析用户评论或简介
val userText = "想学习副业赚钱"
val intentScore = ConfigManager.calculateIntentScore(userText)

if (intentScore >= 60) {
    println("高意向用户，分数: $intentScore")
    // 发送私信
} else {
    println("低意向用户，跳过")
}
```

## 步骤 5：完整集成示例

```kotlin
class DouyinFlowV2 : StepImpl() {
    
    override fun onStart() {
        // 1. 初始化配置
        ConfigManager.init("http://192.168.1.100:8000")
        
        // 2. 同步配置
        CoroutineWrapper.launch {
            val success = ConfigManager.syncAll()
            if (!success) {
                println("警告：无法连接到配置后台，使用默认配置")
                return@launch
            }
            
            // 3. 开始自动化流程
            startAutomation()
        }
    }
    
    private suspend fun startAutomation() {
        // 获取搜索关键词
        val keywords = ConfigManager.getAllSearchKeywords()
        
        for (keyword in keywords) {
            println("搜索关键词: $keyword")
            
            // 搜索并浏览视频
            searchAndBrowse(keyword)
            
            // 等待间隔
            val interval = ConfigManager.getCommentInterval()
            delay(interval)
        }
    }
    
    private suspend fun searchAndBrowse(keyword: String) {
        // 实现搜索和浏览逻辑
        // ...
        
        // 发送评论
        val comment = ConfigManager.getRandomCommentScript()
        if (comment != null) {
            val finalComment = ConfigManager.replaceScriptVariables(comment)
            sendComment(finalComment)
        }
    }
}
```

## 网络权限配置

确保 `AndroidManifest.xml` 中添加了网络权限：

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

如果使用 HTTP（非 HTTPS），还需要允许明文流量：

```xml
<application
    android:usesCleartextTraffic="true"
    ...>
```

## 故障排查

### 1. 无法连接到后端

**检查项：**
- 手机和电脑是否在同一局域网
- 电脑防火墙是否阻止了 8000 端口
- IP 地址是否正确
- 后端服务是否正在运行

**测试连接：**
```kotlin
CoroutineWrapper.launch {
    val connected = ConfigApiClient.testConnection()
    println("连接测试: ${if (connected) "成功" else "失败"}")
}
```

### 2. Windows 防火墙设置

允许 8000 端口入站：

```cmd
# 以管理员身份运行
netsh advfirewall firewall add rule name="FastAPI" dir=in action=allow protocol=TCP localport=8000
```

### 3. 使用 adb 端口转发（USB 调试）

如果手机和电脑不在同一网络：

```bash
adb reverse tcp:8000 tcp:8000
```

然后在 Android 中使用 `http://localhost:8000`

## API 端点说明

| 端点 | 方法 | 说明 |
|------|------|------|
| `/api/keywords/search` | GET | 获取搜索关键词 |
| `/api/scripts?category=comment` | GET | 获取评论话术 |
| `/api/scripts?category=dm` | GET | 获取私信话术 |
| `/api/keywords/intent` | GET | 获取意向关键词 |
| `/api/risk-control` | GET | 获取风控配置 |
| `/api/wechat` | GET | 获取微信配置 |

## 配置更新流程

1. 在 Web 界面修改配置
2. 点击保存
3. Android 客户端调用 `ConfigManager.syncAll()` 重新同步
4. 新配置立即生效

## 建议

1. **定期同步**：每次启动自动化流程前同步配置
2. **缓存配置**：避免频繁请求，使用本地缓存
3. **错误处理**：网络失败时使用默认配置
4. **日志记录**：记录配置同步状态和使用情况

## 下一步

- 添加配置界面让用户输入服务器地址
- 实现配置自动刷新（定时同步）
- 添加配置版本控制
- 支持多设备配置管理
