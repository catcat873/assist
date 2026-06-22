# PowerShell 启动脚本 - 自动获取正确的 WiFi IP
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "抖音自动化配置后台启动脚本" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "[1/3] 获取本机 IP 地址..." -ForegroundColor Yellow

# 获取 WiFi 网卡的 IPv4 地址（排除虚拟网卡）
$ip = Get-NetIPAddress -AddressFamily IPv4 | 
    Where-Object { 
        $_.InterfaceAlias -match "WLAN|Wi-Fi|无线" -and 
        $_.IPAddress -notmatch "^169\." -and
        $_.IPAddress -notmatch "^127\."
    } | 
    Select-Object -First 1 -ExpandProperty IPAddress

# 如果没找到 WiFi，尝试获取以太网
if (-not $ip) {
    $ip = Get-NetIPAddress -AddressFamily IPv4 | 
        Where-Object { 
            $_.InterfaceAlias -match "以太网|Ethernet" -and 
            $_.IPAddress -match "^(192\.168|10\.|172\.(1[6-9]|2[0-9]|3[01])\.)" -and
            $_.IPAddress -notmatch "^169\."
        } | 
        Select-Object -First 1 -ExpandProperty IPAddress
}

# 如果还是没找到，获取第一个 192.168 或 10. 开头的 IP
if (-not $ip) {
    $ip = Get-NetIPAddress -AddressFamily IPv4 | 
        Where-Object { 
            $_.IPAddress -match "^(192\.168|10\.)" -and
            $_.InterfaceAlias -notmatch "VMware|Hyper-V|Mihomo|VirtualBox|vEthernet"
        } | 
        Select-Object -First 1 -ExpandProperty IPAddress
}

if (-not $ip) {
    Write-Host "❌ 无法获取本机 IP 地址" -ForegroundColor Red
    Write-Host "请手动运行 ipconfig 查看 WiFi 网卡的 IPv4 地址" -ForegroundColor Yellow
    pause
    exit 1
}

Write-Host "本机 IP: $ip" -ForegroundColor Green
Write-Host ""

Write-Host "[2/3] 启动 Docker 容器..." -ForegroundColor Yellow
docker-compose up -d

if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "[错误] Docker 启动失败" -ForegroundColor Red
    Write-Host "请确保 Docker Desktop 正在运行" -ForegroundColor Yellow
    pause
    exit 1
}

Write-Host ""
Write-Host "[3/3] 服务已启动！" -ForegroundColor Green
Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "访问地址：" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "📱 Web 配置界面:" -ForegroundColor White
Write-Host "   http://localhost:3000" -ForegroundColor Gray
Write-Host "   http://${ip}:3000  (手机访问)" -ForegroundColor Green
Write-Host ""
Write-Host "🔧 API 文档:" -ForegroundColor White
Write-Host "   http://localhost:8000/docs" -ForegroundColor Gray
Write-Host "   http://${ip}:8000/docs  (手机访问)" -ForegroundColor Green
Write-Host ""
Write-Host "📱 Android 客户端配置:" -ForegroundColor White
Write-Host "   ConfigManager.init(`"http://${ip}:8000`")" -ForegroundColor Green
Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "其他命令：" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "查看日志: docker-compose logs -f" -ForegroundColor Gray
Write-Host "停止服务: docker-compose down" -ForegroundColor Gray
Write-Host "重启服务: docker-compose restart" -ForegroundColor Gray
Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "提示：请确保手机和电脑连接同一个 WiFi" -ForegroundColor Yellow
Write-Host ""
pause
