@echo off
chcp 65001 >nul
echo ========================================
echo 抖音配置后台 - 公网访问启动脚本
echo ========================================
echo.

echo [1/3] 启动配置后台...
cd douyin-config-backend
start /B docker-compose up
timeout /t 5 >nul
cd ..
echo ✅ 配置后台已启动
echo.

echo [2/3] 检查 ngrok...
where ngrok >nul 2>&1
if %errorlevel% neq 0 (
    echo ❌ 未找到 ngrok
    echo.
    echo 请先安装 ngrok:
    echo 1. 访问 https://ngrok.com/
    echo 2. 注册账号
    echo 3. 下载 ngrok.exe
    echo 4. 将 ngrok.exe 放到系统 PATH 或当前目录
    echo.
    pause
    exit /b 1
)
echo ✅ ngrok 已安装
echo.

echo [3/3] 启动 ngrok 内网穿透...
echo.
echo ========================================
echo 重要提示：
echo ========================================
echo.
echo ngrok 会显示一个公网地址，例如：
echo   https://abc123.ngrok.io
echo.
echo 请将这个地址配置到 App 中：
echo   DouyinFlowV2.kt 第 82 行
echo   var SERVER_URL = "https://abc123.ngrok.io"
echo.
echo 然后重新编译安装 App
echo.
echo ========================================
echo.
pause

ngrok http 8000
