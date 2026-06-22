@echo off
echo 正在修复云服务器上的 douyin-config-backend...

ssh ubuntu@42.194.205.164 "cd ~/douyin-config-backend/frontend && sed -i 's|http://douyin-backend:8000|http://42.194.205.164:8000|g' nginx.conf && cd ~/douyin-config-backend && sudo docker compose down && sudo docker compose build --no-cache frontend && sudo docker compose up -d && sudo docker compose ps"

echo 修复完成！
echo 前端地址: http://42.194.205.164:3000
echo 后端地址: http://42.194.205.164:8000

pause
