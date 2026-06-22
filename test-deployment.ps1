#!/usr/bin/env pwsh

Write-Host "Testing douyin-config-backend deployment..." -ForegroundColor Green

# Test backend API
Write-Host "Testing backend API..." -ForegroundColor Yellow
try {
    $backendResponse = Invoke-RestMethod -Uri "http://42.194.205.164:8000/docs" -Method Get -TimeoutSec 10
    Write-Host "✓ Backend API is accessible" -ForegroundColor Green
} catch {
    Write-Host "✗ Backend API test failed: $($_.Exception.Message)" -ForegroundColor Red
}

# Test frontend
Write-Host "Testing frontend..." -ForegroundColor Yellow
try {
    $frontendResponse = Invoke-WebRequest -Uri "http://42.194.205.164:3000" -Method Get -TimeoutSec 10
    if ($frontendResponse.StatusCode -eq 200) {
        Write-Host "✓ Frontend is accessible" -ForegroundColor Green
    } else {
        Write-Host "✗ Frontend returned status code: $($frontendResponse.StatusCode)" -ForegroundColor Red
    }
} catch {
    Write-Host "✗ Frontend test failed: $($_.Exception.Message)" -ForegroundColor Red
}

# Test API proxy through frontend
Write-Host "Testing API proxy through frontend..." -ForegroundColor Yellow
try {
    $apiResponse = Invoke-RestMethod -Uri "http://42.194.205.164:3000/api/keywords/search" -Method Get -TimeoutSec 10
    Write-Host "✓ API proxy is working" -ForegroundColor Green
} catch {
    Write-Host "✗ API proxy test failed: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host "Testing complete!" -ForegroundColor Green

Read-Host "Press Enter to continue..."