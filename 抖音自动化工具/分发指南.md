# 项目分发指南

## 📦 给别人使用的完整流程

### 方案一：只分发 APK（最简单）

适合：不需要自定义配置的用户

#### 1. 准备 APK
```bash
# 编译 Release 版本
cd D:\assists
gradlew :simple:assembleRelease
```

APK 位置：`simple/build/outputs/apk/release/simple-release.apk`

#### 2. 分发给用户

**方式1：直接发送文件**
- 通过微信/QQ/邮件发送 APK
- 用户下载后直接安装

**方式2：上传到云盘**
- 百度网盘/阿里云盘
- 生成分享链接
- 用户下载安装

**方式3：GitHub Release**
```bash
# 1. 在 GitHub 创建 Release
# 2. 上传 simple-release.apk
# 3. 分享 Release 链接
```

#### 3. 用户使用步骤

1. 下载并安装 APK
2. 开启无障碍服务
3. 打开 App，点击"启动自动化"
4. 在抖音中搜索关键词
5. 自动执行流程

**注意：** 这种方式使用的是代码中硬编码的配置（当前是 `192.168.0.101:8000`）

---

### 方案二：APK + 配置后台（推荐）

适合：需要自定义配置的用户

#### 1. 准备文件包

创建一个文件夹，包含：

```
抖音自动化工具/
├── simple-release.apk          # Android App
├── douyin-config-backend/      # 配置后台
│   ├── start-with-ip.bat      # Windows 启动脚本
│   ├── start.sh               # Mac/Linux 启动脚本
│   ├── docker-compose.yml     # Docker 配置
│   └── ...
├── 使用说明.md                 # 用户指南
└── 安装指南.md                 # 安装步骤
```

#### 2. 创建简化的使用说明

```markdown
# 快速开始

## 第一步：安装 Docker
- Windows: https://www.docker.com/products/docker-desktop
- Mac: https://www.docker.com/products/docker-desktop

## 第二步：启动配置后台
双击运行 `start-with-ip.bat`（Windows）或 `start.sh`（Mac）

## 第三步：配置关键词
浏览器打开 http://localhost:3000，添加搜索关键词

## 第四步：安装 App
将 `simple-release.apk` 传到手机并安装

## 第五步：开始使用
1. 开启无障碍服务
2. 点击"启动自动化"
3. 在抖音搜索你配置的关键词
```

#### 3. 打包分发

**方式1：压缩包**
```bash
# 创建 zip 压缩包
zip -r 抖音自动化工具.zip 抖音自动化工具/
```

**方式2：云盘分享**
- 上传整个文件夹到云盘
- 生成分享链接

**方式3：GitHub Release**
- 上传 APK 和配置后台压缩包
- 提供详细的 README

---

### 方案三：完整源码（开发者）

适合：需要二次开发的用户

#### 1. 准备源码

```bash
# 克隆或打包项目
git clone [项目地址]
# 或
zip -r assists-source.zip assists/
```

#### 2. 提供开发文档

包含：
- 项目结构说明
- 编译步骤
- 配置修改方法
- API 文档

#### 3. 分发方式

- GitHub 公开仓库
- GitLab 私有仓库
- 源码压缩包

---

## 🔧 配置后端地址

### 方法1：修改源码（推荐）

在分发前修改默认后端地址：

```kotlin
// DouyinFlowV2.kt 第 82 行
var SERVER_URL = "http://你的服务器IP:8000"
```

### 方法2：提供配置文件

创建 `config.properties`：
```properties
server.url=http://192.168.0.101:8000
```

在代码中读取配置文件。

### 方法3：App 内配置界面

添加设置页面，让用户输入后端地址。

---

## 📱 不同场景的分发方案

### 场景1：给朋友/同事使用

**推荐：** 方案二（APK + 配置后台）

1. 打包完整工具包
2. 通过微信/QQ 发送
3. 远程协助安装配置

### 场景2：小范围内测

**推荐：** 方案二 + 云盘

1. 上传到云盘
2. 生成分享链接
3. 提供详细文档
4. 建立反馈群

### 场景3：公开发布

**推荐：** GitHub Release

1. 创建 Release
2. 上传 APK
3. 提供详细 README
4. 设置 Issues 模板

### 场景4：商业化

**推荐：** 独立服务器 + 授权系统

1. 部署配置后台到云服务器
2. 添加用户授权验证
3. 提供 APK 下载链接
4. 建立客服支持

---

## 🌐 部署配置后台到云服务器

### 1. 准备服务器

- 阿里云/腾讯云 ECS
- 1核2G 即可
- 安装 Docker

### 2. 上传配置后台

```bash
# 上传到服务器
scp -r douyin-config-backend/ root@你的服务器IP:/root/

# SSH 登录服务器
ssh root@你的服务器IP

# 启动服务
cd /root/douyin-config-backend
docker-compose up -d
```

### 3. 配置域名（可选）

```bash
# 安装 Nginx
apt install nginx

# 配置反向代理
# /etc/nginx/sites-available/douyin-config
server {
    listen 80;
    server_name config.yourdomain.com;
    
    location / {
        proxy_pass http://localhost:3000;
    }
    
    location /api {
        proxy_pass http://localhost:8000;
    }
}
```

### 4. 修改 App 配置

```kotlin
var SERVER_URL = "http://config.yourdomain.com"
```

---

## 📋 分发清单

### 必需文件
- [ ] APK 文件
- [ ] 使用说明文档
- [ ] 安装指南

### 可选文件
- [ ] 配置后台（如果需要自定义）
- [ ] 演示视频
- [ ] 常见问题 FAQ
- [ ] 联系方式

### 文档内容
- [ ] 安装步骤
- [ ] 配置方法
- [ ] 使用流程
- [ ] 故障排查
- [ ] 免责声明

---

## ⚠️ 注意事项

### 1. 法律合规
- 添加免责声明
- 说明仅供学习研究
- 提醒遵守平台规则

### 2. 隐私保护
- 不要在 APK 中硬编码敏感信息
- 提醒用户保护账号安全
- 说明数据使用方式

### 3. 版本管理
- 使用语义化版本号（如 v1.0.0）
- 提供更新日志
- 说明兼容性

### 4. 技术支持
- 提供联系方式
- 建立反馈渠道
- 及时响应问题

---

## 📊 推荐的分发流程

### 第一步：准备
1. 编译 Release 版本 APK
2. 测试所有功能
3. 准备完整文档

### 第二步：打包
1. 创建分发文件夹
2. 包含 APK、文档、配置后台
3. 压缩打包

### 第三步：分发
1. 选择分发渠道（云盘/GitHub/直接发送）
2. 生成分享链接
3. 提供使用说明

### 第四步：支持
1. 建立反馈渠道
2. 收集用户问题
3. 持续优化改进

---

## 🎯 快速分发命令

```bash
# 1. 编译 Release APK
cd D:\assists
gradlew :simple:assembleRelease

# 2. 创建分发文件夹
mkdir 抖音自动化工具
copy simple\build\outputs\apk\release\simple-release.apk 抖音自动化工具\
copy docs\USER_GUIDE.md 抖音自动化工具\使用说明.md
xcopy /E /I douyin-config-backend 抖音自动化工具\douyin-config-backend

# 3. 打包
powershell Compress-Archive -Path 抖音自动化工具 -DestinationPath 抖音自动化工具.zip

# 4. 分发
# 上传到云盘或发送给用户
```

---

## 📞 获取帮助

如有问题，请查看：
- [用户指南](docs/USER_GUIDE.md)
- [快速开始](docs/QUICK_START.md)
- [配置说明](docs/CONFIG_INTEGRATION.md)
