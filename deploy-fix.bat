@echo off
echo ========================================
echo 修复并部署 nginx 配置到云服务器
echo ========================================
echo.

echo [1/4] 上传修复后的 nginx.conf...
scp douyin-config-backend\frontend\nginx.conf ubuntu@42.194.205.164:~/douyin-config-backend/frontend/

echo.
echo [2/4] 停止容器...
ssh ubuntu@42.194.205.164 "cd ~/douyin-config-backend && sudo docker compose down"

echo.
echo [3/4] 重新构建并启动容器...
ssh ubuntu@42.194.205.164 "cd ~/douyin-config-backend && sudo docker compose up -d --build"

echo.
echo [4/4] 检查容器状态...
ssh ubuntu@42.194.205.164 "sudo docker compose ps"

echo.
echo ========================================
echo 部署完成！
echo 前端地址: http://42.194.205.164:3000
echo 后端地址: http://42.194.205.164:8000
echo ========================================
pause
