@echo off
chcp 65001 >nul
echo ========================================
echo 抖音自动化配置后台启动脚本
echo ========================================
echo.

echo [1/3] 获取本机 IP 地址...

REM 获取 WLAN (WiFi) 网卡的 IP
for /f "tokens=14" %%a in ('ipconfig ^| findstr /C:"Wireless LAN adapter WLAN" /A:5 ^| findstr "IPv4"') do (
    set IP=%%a
    goto :found
)

REM 如果没找到 WLAN，尝试获取第一个 192.168 或 10. 开头的 IP（排除虚拟网卡）
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /C:"IPv4"') do (
    set TEMP_IP=%%a
    set TEMP_IP=!TEMP_IP:~1!
    echo !TEMP_IP! | findstr /B "192.168" >nul && (
        set IP=!TEMP_IP!
        goto :found
    )
    echo !TEMP_IP! | findstr /B "10." >nul && (
        set IP=!TEMP_IP!
        goto :found
    )
)

:found
set IP=%IP:~1%
echo 本机 IP: %IP%
echo.

echo [2/3] 启动 Docker 容器...
docker-compose up -d

if %errorlevel% neq 0 (
    echo.
    echo [错误] Docker 启动失败
    echo 请确保 Docker Desktop 正在运行
    pause
    exit /b 1
)

echo.
echo [3/3] 服务已启动！
echo.
echo ========================================
echo 访问地址：
echo ========================================
echo.
echo 📱 Web 配置界面:
echo    http://localhost:3000
echo    http://%IP%:3000  (手机访问)
echo.
echo 🔧 API 文档:
echo    http://localhost:8000/docs
echo    http://%IP%:8000/docs  (手机访问)
echo.
echo 📱 Android 客户端配置:
echo    ConfigManager.init("http://%IP%:8000")
echo.
echo ========================================
echo 其他命令：
echo ========================================
echo.
echo 查看日志: docker-compose logs -f
echo 停止服务: docker-compose down
echo 重启服务: docker-compose restart
echo.
echo ========================================
echo.
echo 提示：请确保手机和电脑连接同一个 WiFi
echo.
pause
