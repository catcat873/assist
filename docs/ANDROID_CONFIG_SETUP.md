# Android 客户端配置指南

## 问题：为什么 Android 使用的是旧配置？

如果你在 Web 界面配置了"抖音 变现 项目"，但 Android 实际运行的还是"短视频 创业 副业"，说明 Android 客户端还没有连接到配置后台。

## 解决方案

### 步骤 1：获取你的电脑 IP 地址

**Windows:**
```cmd
ipconfig
```

查找 "IPv4 地址"，例如：`192.168.1.100`

**或者运行启动脚本自动显示：**
```cmd
cd douyin-config-backend
start-with-ip.bat
```

### 步骤 2：修改 Android 代码中的服务器地址

打开 `simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt`

找到这一行（大约在第 75 行）：

```kotlin
var SERVER_URL = "http://192.168.1.100:8000"  // ⚠️ 请修改为你的电脑 IP
```

**修改为你的实际 IP：**
```kotlin
var SERVER_URL = "http://你的电脑IP:8000"  // 例如：http://192.168.1.100:8000
```

### 步骤 3：确保手机和电脑在同一网络

- 连接同一个 WiFi
- 或使用 USB 调试 + adb 端口转发：
  ```bash
  adb reverse tcp:8000 tcp:8000
  ```
  然后使用 `http://localhost:8000`

### 步骤 4：重新编译并运行

1. 在 Android Studio 中重新编译项目
2. 安装到手机
3. 运行自动化流程

### 步骤 5：验证配置同步

运行自动化流程时，查看日志输出：

```
========== 步骤0: 初始化配置 ==========
配置后台地址: http://192.168.1.100:8000
✅ 配置同步成功
配置状态:
- 连接状态: 已连接
- 搜索关键词: 4 条
- 评论话术: 3 条
...
当前搜索关键词: 抖音 变现 项目  ← 应该显示你在 Web 配置的关键词
```

## 配置流程说明

### 新的流程（使用配置后台）

```
1. INIT_CONFIG (初始化配置)
   ↓
   - 连接到配置后台
   - 同步所有配置
   - 验证配置有效性
   ↓
2. START (开始流程)
   ↓
3. RISK_ASSESSMENT (风险评估)
   ↓
4. LAUNCH_DOUYIN (启动抖音)
   ↓
5. CHECK_HOME (搜索关键词) ← 使用配置后台的关键词
   ↓
6. FIND_POSTS (浏览帖子)
   ...
```

### 配置同步的内容

- ✅ 搜索关键词（从 Web 配置获取）
- ✅ 评论话术（从 Web 配置获取）
- ✅ 私信话术（从 Web 配置获取）
- ✅ 意向关键词（用于识别高意向用户）
- ✅ 风控参数（操作频率、间隔时间等）
- ✅ 微信配置（引流的微信号）

## 故障排查

### 1. 配置同步失败

**日志显示：**
```
⚠️ 配置同步失败，将使用默认配置
```

**检查项：**
- [ ] SERVER_URL 是否正确（IP 地址和端口）
- [ ] 手机和电脑是否在同一网络
- [ ] 配置后台是否正在运行（访问 http://localhost:8000/docs）
- [ ] 防火墙是否阻止了 8000 端口

**解决方法：**
```cmd
# Windows 防火墙允许 8000 端口
netsh advfirewall firewall add rule name="FastAPI" dir=in action=allow protocol=TCP localport=8000
```

### 2. 还是使用旧关键词

**可能原因：**
- 代码没有重新编译
- 使用了旧的 APK
- 配置同步失败但没有注意到日志

**解决方法：**
1. 清理项目：Build → Clean Project
2. 重新编译：Build → Rebuild Project
3. 卸载旧 APK
4. 重新安装新 APK

### 3. 网络连接问题

**使用 adb 端口转发（推荐）：**
```bash
# 转发端口
adb reverse tcp:8000 tcp:8000

# 修改代码使用 localhost
var SERVER_URL = "http://localhost:8000"
```

## 测试配置连接

在运行自动化前，可以先测试配置连接：

```kotlin
import com.ven.assists.simple.test.ConfigTest

// 测试连接
ConfigTest.testSync("http://192.168.1.100:8000")
```

会输出详细的配置信息和测试结果。

## 配置更新流程

1. 在 Web 界面修改配置
2. 点击保存
3. Android 重新运行自动化流程（会自动同步最新配置）
4. 新配置立即生效

## 注意事项

⚠️ **重要：** 每次运行自动化流程都会重新同步配置，确保使用最新的配置。

⚠️ **网络要求：** 手机必须能访问电脑的 8000 端口。

⚠️ **配置后台：** 必须保持运行状态，否则无法同步配置。

## 下一步

- 查看完整集成文档：`docs/CONFIG_INTEGRATION.md`
- 查看快速开始指南：`docs/QUICK_START.md`
- 查看 API 文档：`http://你的电脑IP:8000/docs`
