@echo off
chcp 65001 >nul
echo ========================================
echo 抖音自动化工具 - 打包分发脚本
echo ========================================
echo.

echo [1/5] 编译 Release 版本 APK...
call gradlew :simple:assembleRelease
if %errorlevel% neq 0 (
    echo ❌ 编译失败
    pause
    exit /b 1
)
echo ✅ 编译完成
echo.

echo [2/5] 创建分发文件夹...
if exist "抖音自动化工具" rmdir /s /q "抖音自动化工具"
mkdir "抖音自动化工具"
echo ✅ 文件夹创建完成
echo.

echo [3/5] 复制 APK 文件...
copy "simple\build\outputs\apk\release\simple-release.apk" "抖音自动化工具\" >nul
if %errorlevel% neq 0 (
    echo ⚠️  Release APK 不存在，尝试使用 Debug 版本...
    copy "simple\build\outputs\apk\debug\simple-debug.apk" "抖音自动化工具\抖音自动化.apk" >nul
) else (
    ren "抖音自动化工具\simple-release.apk" "抖音自动化.apk"
)
echo ✅ APK 复制完成
echo.

echo [4/5] 复制配置后台和文档...
xcopy /E /I /Q "douyin-config-backend" "抖音自动化工具\douyin-config-backend\" >nul
copy "docs\USER_GUIDE.md" "抖音自动化工具\使用说明.md" >nul
copy "DISTRIBUTION_GUIDE.md" "抖音自动化工具\分发指南.md" >nul
copy "README.md" "抖音自动化工具\README.md" >nul
echo ✅ 文件复制完成
echo.

echo [5/5] 创建快速开始文档...
(
echo # 抖音自动化工具 - 快速开始
echo.
echo ## 📱 第一步：安装 App
echo.
echo 1. 将 `抖音自动化.apk` 传输到手机
echo 2. 点击安装（需要允许安装未知来源应用）
echo 3. 打开 App
echo 4. 开启无障碍服务
echo.
echo ## 🖥️ 第二步：启动配置后台（可选）
echo.
echo 如果你想自定义搜索关键词、话术等配置：
echo.
echo ### Windows 用户
echo.
echo 1. 安装 Docker Desktop
echo    - 下载：https://www.docker.com/products/docker-desktop
echo    - 安装并启动
echo.
echo 2. 双击运行 `douyin-config-backend\start-with-ip.bat`
echo.
echo 3. 浏览器打开显示的地址（如 http://192.168.0.101:3000）
echo.
echo 4. 在配置界面添加搜索关键词
echo.
echo ### Mac/Linux 用户
echo.
echo 1. 安装 Docker
echo 2. 运行 `./douyin-config-backend/start.sh`
echo 3. 浏览器打开 http://localhost:3000
echo.
echo ## 🚀 第三步：开始使用
echo.
echo 1. 打开抖音 App
echo 2. 搜索你配置的关键词（如"短视频 创业"）
echo 3. 返回"抖音自动化助手"
echo 4. 点击"启动自动化"
echo 5. 流程会自动执行
echo.
echo ## 📝 配置说明
echo.
echo ### 不使用配置后台
echo.
echo 如果不启动配置后台，App 会使用默认配置：
echo - 默认搜索关键词：短视频 创业 副业
echo - 默认话术：系统内置话术
echo - 默认风控：每日评论50次，私信30次
echo.
echo ### 使用配置后台
echo.
echo 启动配置后台后，可以自定义：
echo - 搜索关键词（支持多个，按优先级）
echo - 话术模板（打招呼、引导、加微信等）
echo - 意向关键词（判断用户意向）
echo - 微信号配置（支持多个微信号轮换）
echo - 风控配置（频率、间隔等）
echo.
echo 详细说明请查看 `使用说明.md`
echo.
echo ## ⚠️ 注意事项
echo.
echo 1. 首次使用建议用小号测试
echo 2. 不要设置过高的操作频率
echo 3. 定期更换话术和关键词
echo 4. 遵守平台规则，合理使用
echo.
echo ## 🔧 故障排查
echo.
echo ### 问题1：无法连接到配置后台
echo.
echo - 确认电脑和手机在同一 WiFi
echo - 检查防火墙是否阻止了 8000 端口
echo - 在手机浏览器访问后台地址测试
echo.
echo ### 问题2：无障碍服务自动关闭
echo.
echo - 关闭手机省电模式
echo - 将 App 加入白名单
echo - 允许后台运行
echo.
echo ### 问题3：流程执行失败
echo.
echo - 查看日志了解具体错误
echo - 确认抖音 App 版本兼容
echo - 重启 App 重试
echo.
echo ## 📞 获取帮助
echo.
echo - 查看 `使用说明.md` 了解详细功能
echo - 查看 `分发指南.md` 了解技术细节
echo - 遇到问题可以查看项目 Issues
echo.
echo ## 📄 免责声明
echo.
echo 本工具仅供学习和研究使用，请遵守相关法律法规和平台规则。
echo 使用本工具产生的任何后果由使用者自行承担。
) > "抖音自动化工具\快速开始.md"
echo ✅ 文档创建完成
echo.

echo ========================================
echo 打包完成！
echo ========================================
echo.
echo 📦 分发文件夹：抖音自动化工具\
echo.
echo 包含内容：
echo   ✅ 抖音自动化.apk - Android App
echo   ✅ douyin-config-backend\ - 配置后台
echo   ✅ 快速开始.md - 快速入门指南
echo   ✅ 使用说明.md - 详细使用文档
echo   ✅ 分发指南.md - 技术文档
echo   ✅ README.md - 项目说明
echo.
echo ========================================
echo 下一步操作：
echo ========================================
echo.
echo 方式1：压缩后分享
echo   右键点击"抖音自动化工具"文件夹
echo   选择"发送到" - "压缩（zipped）文件夹"
echo   将生成的 zip 文件发送给对方
echo.
echo 方式2：上传到云盘
echo   将"抖音自动化工具"文件夹上传到百度网盘/阿里云盘
echo   生成分享链接发送给对方
echo.
echo 方式3：直接发送
echo   通过微信/QQ 直接发送文件夹给对方
echo.
echo ========================================
pause
