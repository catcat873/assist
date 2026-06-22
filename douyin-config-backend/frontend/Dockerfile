# 前端 Dockerfile
FROM node:18-alpine AS builder

WORKDIR /app

ARG VITE_LICENSE_PORTAL=false
ENV VITE_LICENSE_PORTAL=${VITE_LICENSE_PORTAL}

# 安装依赖
COPY package*.json ./
RUN npm install

# 复制代码并构建
COPY . .
RUN npm run build

# 生产环境
FROM nginx:alpine

# 复制构建产物
COPY --from=builder /app/dist /usr/share/nginx/html

# 复制 nginx 配置
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
