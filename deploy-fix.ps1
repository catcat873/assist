#!/usr/bin/env pwsh

Write-Host "Deploying fixed douyin-config-backend to server..." -ForegroundColor Green

# Copy the updated files to server
Write-Host "Uploading nginx.conf..." -ForegroundColor Yellow
scp douyin-config-backend/frontend/nginx.conf ubuntu@42.194.205.164:~/douyin-config-backend/frontend/

Write-Host "Uploading client.ts..." -ForegroundColor Yellow
scp douyin-config-backend/frontend/src/api/client.ts ubuntu@42.194.205.164:~/douyin-config-backend/frontend/src/api/

Write-Host "Files uploaded. Now connecting to server to rebuild containers..." -ForegroundColor Yellow

# Connect to server and rebuild
ssh ubuntu@42.194.205.164 @"
cd ~/douyin-config-backend
echo 'Stopping containers...'
sudo docker compose down
echo 'Rebuilding frontend container...'
sudo docker compose build --no-cache frontend
echo 'Starting containers...'
sudo docker compose up -d
echo 'Checking container status...'
sudo docker compose ps
"@

Write-Host "Deployment complete!" -ForegroundColor Green
Write-Host "Frontend should now be accessible at: http://42.194.205.164:3000" -ForegroundColor Cyan
Write-Host "Backend API at: http://42.194.205.164:8000" -ForegroundColor Cyan

Read-Host "Press Enter to continue..."