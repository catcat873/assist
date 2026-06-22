# 抖音自动化配置管理后台

一个用于管理抖音自动化流程配置的 Web 后台系统，支持搜索关键词、话术模板、意向关键词、风控参数等配置的可视化管理。

## 技术栈

### 后端
- **FastAPI** - 高性能 Python Web 框架
- **SQLAlchemy** - ORM 框架
- **SQLite** - 轻量级数据库
- **Pydantic** - 数据验证

### 前端
- **React 18** - UI 框架
- **TypeScript** - 类型安全
- **Ant Design** - UI 组件库
- **Vite** - 构建工具
- **Axios** - HTTP 客户端

## 快速开始

### 方式1：Docker 部署（推荐）

```bash
# 克隆项目
cd douyin-config-backend

# 启动服务
docker-compose up -d

# 查看日志
docker-compose logs -f
```

访问地址：
- 前端：http://localhost:3000
- 后端 API：http://localhost:8000
- API 文档：http://localhost:8000/docs

### 方式2：本地开发

#### 后端启动

```bash
cd backend

# 创建虚拟环境
python -m venv venv

# 激活虚拟环境
# Windows:
venv\Scripts\activate
# Linux/Mac:
source venv/bin/activate

# 安装依赖
pip install -r requirements.txt

# 启动服务
python main.py
```

后端将在 http://localhost:8000 启动

#### 前端启动

```bash
cd frontend

# 安装依赖
npm install

# 启动开发服务器
npm run dev
```

前端将在 http://localhost:3000 启动

## 功能特性

### ✅ 已实现（MVP）

- **搜索关键词管理**
  - 增删改查
  - 优先级设置
  - 启用/禁用
  - 使用统计

- **话术模板管理**
  - 4种类型（打招呼、介绍、微信引导、通用）
  - 支持变量替换
  - 启用/禁用

- **意向关键词管理**
  - 分数设置
  - 分类管理（高/中/低）
  - 匹配统计

- **风控配置**
  - 操作频率控制
  - 随机化参数
  - 设备专属配置

- **微信配置**
  - 主微信号
  - 备用微信号
  - 自动轮换

- **客户端配置拉取 API**
  - 统一配置接口
  - 设备专属配置
  - 版本控制

### 🚧 开发中

- 配置历史记录和回滚
- 批量操作
- 数据统计和可视化
- WebSocket 实时推送

## API 文档

启动后端后，访问 http://localhost:8000/docs 查看完整的 API 文档（Swagger UI）

### 主要接口

- `GET /api/keywords/search` - 获取关键词列表
- `POST /api/keywords/search` - 创建关键词
- `GET /api/scripts` - 获取话术列表
- `GET /api/client/config` - 客户端配置拉取

## 项目结构

```
douyin-config-backend/
├── backend/                 # 后端代码
│   ├── api/                # API 路由
│   ├── models/             # 数据模型
│   ├── schemas/            # Pydantic 模型
│   ├── utils/              # 工具函数
│   ├── main.py             # 应用入口
│   ├── database.py         # 数据库配置
│   └── requirements.txt    # Python 依赖
├── frontend/               # 前端代码
│   ├── src/
│   │   ├── api/           # API 调用
│   │   ├── components/    # 组件
│   │   ├── pages/         # 页面
│   │   ├── hooks/         # 自定义 Hooks
│   │   └── types/         # TypeScript 类型
│   └── package.json       # Node 依赖
├── data/                  # 数据库文件（自动生成）
├── docker-compose.yml     # Docker 编排
└── README.md             # 项目文档
```

## 开发指南

### 添加新的 API

1. 在 `backend/models/` 创建数据模型
2. 在 `backend/schemas/` 创建 Pydantic 模型
3. 在 `backend/api/` 创建路由
4. 在 `backend/main.py` 注册路由

### 添加新的页面

1. 在 `frontend/src/types/` 定义类型
2. 在 `frontend/src/api/` 创建 API 调用
3. 在 `frontend/src/hooks/` 创建自定义 Hook
4. 在 `frontend/src/pages/` 创建页面组件
5. 在 `frontend/src/App.tsx` 添加路由

## 常见问题

### 1. 数据库文件在哪里？

数据库文件位于 `data/config.db`，首次启动会自动创建。

### 2. 如何重置数据库？

删除 `data/config.db` 文件，重启后端即可重新初始化。

### 3. 如何修改端口？

- 后端：修改 `backend/main.py` 中的端口号
- 前端：修改 `frontend/vite.config.ts` 中的端口号
- Docker：修改 `docker-compose.yml` 中的端口映射

### 4. 如何添加测试数据？

后端启动时会自动插入示例数据，或者通过 API 文档手动添加。

## 贡献指南

欢迎提交 Issue 和 Pull Request！

## 许可证

MIT License

## 联系方式

如有问题，请提交 Issue。
