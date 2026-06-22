# 抖音配置管理后台 - 云服务器部署指南

本指南说明如何将 `douyin-config-backend` 项目部署到云服务器（如 42.194.205.164）。

## 前置要求

- 云服务器已安装 Docker 和 Docker Compose
- 已通过 SSH 连接到服务器
- 服务器用户：`ubuntu`（或 `root`）

## 部署步骤

### 1. 上传项目文件到服务器

在本地机器上执行以下命令，将 `douyin-config-backend` 目录上传到服务器：

```bash
# 从本地项目根目录执行
scp -r douyin-config-backend ubuntu@42.194.205.164:~/
```

或者使用 rsync（更快，支持增量同步）：

```bash
rsync -avz --delete douyin-config-backend/ ubuntu@42.194.205.164:~/douyin-config-backend/
```

### 2. SSH 连接到服务器

```bash
ssh ubuntu@42.194.205.164
```

### 3. 进入项目目录

```bash
cd ~/douyin-config-backend
```

### 4. 启动 Docker 容器

```bash
# 构建并启动所有服务
sudo docker-compose up -d --build

# 查看启动日志
sudo docker-compose logs -f
```

### 5. 验证服务状态

```bash
# 查看运行中的容器
sudo docker-compose ps

# 查看后端日志
sudo docker-compose logs backend

# 查看前端日志
sudo docker-compose logs frontend
```

## 访问应用

部署完成后，可以通过以下地址访问：

- **前端 Web 界面**：http://42.194.205.164:3000
- **后端 API 文档**：http://42.194.205.164:8000/docs
- **后端 API 基础 URL**：http://42.194.205.164:8000

## 常见问题排查

### 问题 1：前端无法访问后端 API

**症状**：前端页面加载成功，但无法获取数据，浏览器控制台显示 CORS 或网络错误

**解决方案**：

1. 检查后端是否正常运行：
   ```bash
   sudo docker-compose logs backend
   ```

2. 检查前端 nginx 配置是否正确：
   ```bash
   sudo docker-compose logs frontend
   ```

3. 验证容器间网络连接：
   ```bash
   sudo docker-compose exec frontend ping douyin-backend
   ```

4. 如果 ping 失败，重启容器：
   ```bash
   sudo docker-compose restart
   ```

### 问题 2：容器启动失败

**症状**：`docker-compose up` 返回错误

**解决方案**：

1. 查看详细错误日志：
   ```bash
   sudo docker-compose logs
   ```

2. 检查端口是否被占用：
   ```bash
   sudo lsof -i :3000
   sudo lsof -i :8000
   ```

3. 如果端口被占用，修改 `docker-compose.yml` 中的端口映射

4. 清理旧容器并重新启动：
   ```bash
   sudo docker-compose down
   sudo docker-compose up -d --build
   ```

### 问题 3：数据库错误

**症状**：后端启动时出现数据库相关错误

**解决方案**：

1. 检查数据目录权限：
   ```bash
   ls -la data/
   ```

2. 如果需要重置数据库：
   ```bash
   sudo rm -rf data/config.db
   sudo docker-compose restart backend
   ```

## 常用命令

```bash
# 启动所有服务
sudo docker-compose up -d

# 停止所有服务
sudo docker-compose down

# 重启所有服务
sudo docker-compose restart

# 查看所有容器状态
sudo docker-compose ps

# 查看实时日志
sudo docker-compose logs -f

# 查看特定服务日志
sudo docker-compose logs -f backend
sudo docker-compose logs -f frontend

# 进入容器执行命令
sudo docker-compose exec backend bash
sudo docker-compose exec frontend bash

# 重新构建镜像
sudo docker-compose build --no-cache

# 重新构建并启动
sudo docker-compose up -d --build
```

## 性能优化建议

### 1. 使用 Docker 卷持久化数据

当前 `docker-compose.yml` 已配置数据卷：
```yaml
volumes:
  - ./data:/app/data
```

这确保数据库文件在容器重启后不会丢失。

### 2. 配置反向代理（可选）

如果需要在生产环境中使用 HTTPS 或自定义域名，可以在服务器上配置 Nginx 反向代理：

```nginx
server {
    listen 80;
    server_name your-domain.com;

    location / {
        proxy_pass http://localhost:3000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location /api {
        proxy_pass http://localhost:8000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 3. 配置 SSL/TLS（可选）

使用 Let's Encrypt 和 Certbot 配置 HTTPS：

```bash
sudo apt-get install certbot python3-certbot-nginx
sudo certbot certonly --standalone -d your-domain.com
```

## 更新部署

当本地代码有更新时，重新部署：

```bash
# 1. 本地上传更新的文件
rsync -avz --delete douyin-config-backend/ ubuntu@42.194.205.164:~/douyin-config-backend/

# 2. SSH 连接到服务器
ssh ubuntu@42.194.205.164

# 3. 进入项目目录
cd ~/douyin-config-backend

# 4. 重新构建并启动
sudo docker-compose up -d --build

# 5. 查看日志确认启动成功
sudo docker-compose logs -f
```

## 备份和恢复

### 备份数据库

```bash
# 从服务器备份到本地
scp -r ubuntu@42.194.205.164:~/douyin-config-backend/data ./backup/
```

### 恢复数据库

```bash
# 从本地恢复到服务器
scp -r ./backup/data ubuntu@42.194.205.164:~/douyin-config-backend/

# 重启后端服务
ssh ubuntu@42.194.205.164 "cd ~/douyin-config-backend && sudo docker-compose restart backend"
```

## 监控和日志

### 查看实时日志

```bash
# 所有服务日志
sudo docker-compose logs -f

# 后端日志（最后 100 行）
sudo docker-compose logs --tail=100 backend

# 前端日志（最后 100 行）
sudo docker-compose logs --tail=100 frontend
```

### 检查容器资源使用

```bash
# 查看容器 CPU 和内存使用情况
sudo docker stats
```

## 故障排除检查清单

- [ ] Docker 和 Docker Compose 已安装
- [ ] 项目文件已上传到服务器
- [ ] 已进入 `douyin-config-backend` 目录
- [ ] 执行了 `sudo docker-compose up -d --build`
- [ ] 容器状态为 "Up"（使用 `docker-compose ps` 检查）
- [ ] 后端日志无错误（使用 `docker-compose logs backend` 检查）
- [ ] 前端日志无错误（使用 `docker-compose logs frontend` 检查）
- [ ] 可以访问 http://42.194.205.164:3000
- [ ] 可以访问 http://42.194.205.164:8000/docs

## 获取帮助

如遇到问题，请：

1. 查看容器日志：`sudo docker-compose logs`
2. 检查网络连接：`sudo docker-compose exec frontend ping douyin-backend`
3. 验证端口映射：`sudo docker-compose ps`
4. 查看系统日志：`sudo journalctl -xe`

