# 抖音自动化配置管理后台 - 设计文档

## 1. 技术架构概览

### 1.1 整体架构

```
┌─────────────────────────────────────────────────────────┐
│                    用户浏览器                            │
│              (Chrome/Firefox/Safari)                    │
└────────────────────┬────────────────────────────────────┘
                     │ HTTP/HTTPS
                     ↓
┌─────────────────────────────────────────────────────────┐
│                  前端 (React SPA)                        │
│  - React 18 + TypeScript                                │
│  - Ant Design 5.x                                       │
│  - Axios (HTTP Client)                                  │
│  - React Router (路由)                                   │
└────────────────────┬────────────────────────────────────┘
                     │ REST API (JSON)
                     ↓
┌─────────────────────────────────────────────────────────┐
│                 后端 (FastAPI)                           │
│  - FastAPI 0.104+                                       │
│  - Pydantic (数据验证)                                   │
│  - SQLAlchemy (ORM)                                     │
│  - CORS 中间件                                           │
└────────────────────┬────────────────────────────────────┘
                     │ SQL
                     ↓
┌─────────────────────────────────────────────────────────┐
│                数据库 (SQLite)                           │
│  - config.db                                            │
│  - 轻量级，无需额外安装                                   │
└─────────────────────────────────────────────────────────┘
```

### 1.2 技术选型理由

| 技术 | 选择理由 |
|------|---------|
| **FastAPI** | 高性能、自动生成API文档、类型安全、异步支持 |
| **SQLite** | 轻量级、零配置、适合单机部署、易于备份 |
| **React** | 组件化、生态丰富、开发效率高 |
| **Ant Design** | 企业级UI组件、开箱即用、中文友好 |
| **TypeScript** | 类型安全、减少运行时错误、IDE支持好 |

---

## 2. 后端设计

### 2.1 项目结构

```
backend/
├── main.py                 # FastAPI 应用入口
├── requirements.txt        # Python 依赖
├── config.py              # 配置文件
├── database.py            # 数据库连接
├── models/                # SQLAlchemy 数据模型
│   ├── __init__.py
│   ├── keyword.py         # 搜索关键词模型
│   ├── script.py          # 话术模板模型
│   ├── intent_keyword.py  # 意向关键词模型
│   ├── risk_control.py    # 风控配置模型
│   ├── wechat_config.py   # 微信配置模型
│   └── config_version.py  # 配置版本模型
├── schemas/               # Pydantic 数据验证模型
│   ├── __init__.py
│   ├── keyword.py
│   ├── script.py
│   ├── intent_keyword.py
│   ├── risk_control.py
│   └── wechat_config.py
├── api/                   # API 路由
│   ├── __init__.py
│   ├── keywords.py        # 关键词管理 API
│   ├── scripts.py         # 话术管理 API
│   ├── intent_keywords.py # 意向关键词 API
│   ├── risk_control.py    # 风控配置 API
│   ├── wechat.py          # 微信配置 API
│   └── client.py          # 客户端配置拉取 API
├── services/              # 业务逻辑层
│   ├── __init__.py
│   ├── keyword_service.py
│   ├── script_service.py
│   └── config_service.py  # 配置聚合服务
└── utils/                 # 工具函数
    ├── __init__.py
    └── response.py        # 统一响应格式
```

### 2.2 数据库设计

#### 2.2.1 表结构设计

**1. search_keywords - 搜索关键词表**
```sql
CREATE TABLE search_keywords (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    keyword VARCHAR(100) NOT NULL,
    priority INTEGER DEFAULT 5,
    enabled BOOLEAN DEFAULT TRUE,
    usage_count INTEGER DEFAULT 0,
    remark TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_keyword_enabled ON search_keywords(enabled);
CREATE INDEX idx_keyword_priority ON search_keywords(priority DESC);
```

**2. script_templates - 话术模板表**
```sql
CREATE TABLE script_templates (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    category VARCHAR(50) NOT NULL,  -- greeting/introduce/wechat/guide
    content TEXT NOT NULL,
    enabled BOOLEAN DEFAULT TRUE,
    usage_count INTEGER DEFAULT 0,
    remark TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_script_category ON script_templates(category);
CREATE INDEX idx_script_enabled ON script_templates(enabled);
```

**3. intent_keywords - 意向关键词表**
```sql
CREATE TABLE intent_keywords (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    keyword VARCHAR(50) NOT NULL,
    score INTEGER NOT NULL,
    category VARCHAR(20) NOT NULL,  -- high/medium/low
    enabled BOOLEAN DEFAULT TRUE,
    match_count INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_intent_category ON intent_keywords(category);
CREATE INDEX idx_intent_score ON intent_keywords(score DESC);
```

**4. risk_controls - 风控配置表**
```sql
CREATE TABLE risk_controls (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    device_id VARCHAR(100),  -- NULL表示默认配置
    max_comments_per_day INTEGER DEFAULT 25,
    max_dm_per_day INTEGER DEFAULT 18,
    comment_interval_min INTEGER DEFAULT 30,
    comment_interval_max INTEGER DEFAULT 120,
    dm_interval_min INTEGER DEFAULT 60,
    dm_interval_max INTEGER DEFAULT 180,
    click_offset_range INTEGER DEFAULT 10,
    delay_range_min INTEGER DEFAULT 300,
    delay_range_max INTEGER DEFAULT 500,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_device_id ON risk_controls(device_id);
```

**5. wechat_configs - 微信配置表**
```sql
CREATE TABLE wechat_configs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    primary_wechat VARCHAR(50) NOT NULL,
    backup_wechats TEXT,  -- JSON array
    auto_rotate BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

**6. config_versions - 配置版本表**
```sql
CREATE TABLE config_versions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    version VARCHAR(20) NOT NULL,
    config_type VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,  -- JSON
    operator VARCHAR(50),
    remark TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_version_type ON config_versions(config_type);
CREATE INDEX idx_version_time ON config_versions(created_at DESC);
```

### 2.3 API 设计

#### 2.3.1 统一响应格式

```python
# utils/response.py
from typing import Any, Optional
from pydantic import BaseModel

class Response(BaseModel):
    code: int = 200
    message: str = "success"
    data: Optional[Any] = None

def success(data: Any = None, message: str = "success"):
    return Response(code=200, message=message, data=data)

def error(message: str, code: int = 400):
    return Response(code=code, message=message, data=None)
```

#### 2.3.2 API 路由设计

**搜索关键词 API**
```python
# api/keywords.py
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

router = APIRouter(prefix="/api/keywords/search", tags=["搜索关键词"])

@router.get("/")
async def list_keywords(
    enabled: Optional[bool] = None,
    page: int = 1,
    size: int = 20,
    db: Session = Depends(get_db)
):
    """获取关键词列表"""
    pass

@router.post("/")
async def create_keyword(
    keyword: KeywordCreate,
    db: Session = Depends(get_db)
):
    """创建关键词"""
    pass

@router.put("/{keyword_id}")
async def update_keyword(
    keyword_id: int,
    keyword: KeywordUpdate,
    db: Session = Depends(get_db)
):
    """更新关键词"""
    pass

@router.delete("/{keyword_id}")
async def delete_keyword(
    keyword_id: int,
    db: Session = Depends(get_db)
):
    """删除关键词"""
    pass
```

### 2.4 数据模型定义

**SQLAlchemy 模型示例**
```python
# models/keyword.py
from sqlalchemy import Column, Integer, String, Boolean, DateTime, Text
from sqlalchemy.sql import func
from database import Base

class SearchKeyword(Base):
    __tablename__ = "search_keywords"
    
    id = Column(Integer, primary_key=True, index=True)
    keyword = Column(String(100), nullable=False)
    priority = Column(Integer, default=5)
    enabled = Column(Boolean, default=True)
    usage_count = Column(Integer, default=0)
    remark = Column(Text)
    created_at = Column(DateTime, server_default=func.now())
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now())
```

**Pydantic Schema 示例**
```python
# schemas/keyword.py
from pydantic import BaseModel, Field
from typing import Optional
from datetime import datetime

class KeywordBase(BaseModel):
    keyword: str = Field(..., min_length=1, max_length=100)
    priority: int = Field(default=5, ge=1, le=10)
    enabled: bool = True
    remark: Optional[str] = None

class KeywordCreate(KeywordBase):
    pass

class KeywordUpdate(BaseModel):
    keyword: Optional[str] = Field(None, min_length=1, max_length=100)
    priority: Optional[int] = Field(None, ge=1, le=10)
    enabled: Optional[bool] = None
    remark: Optional[str] = None

class KeywordResponse(KeywordBase):
    id: int
    usage_count: int
    created_at: datetime
    updated_at: datetime
    
    class Config:
        from_attributes = True
```

---

## 3. 前端设计

### 3.1 项目结构

```
frontend/
├── public/
│   └── index.html
├── src/
│   ├── App.tsx              # 应用入口
│   ├── main.tsx             # React 入口
│   ├── routes.tsx           # 路由配置
│   ├── api/                 # API 调用
│   │   ├── client.ts        # Axios 配置
│   │   ├── keywords.ts      # 关键词 API
│   │   ├── scripts.ts       # 话术 API
│   │   ├── intentKeywords.ts
│   │   ├── riskControl.ts
│   │   └── wechat.ts
│   ├── components/          # 通用组件
│   │   ├── Layout/
│   │   │   ├── MainLayout.tsx
│   │   │   ├── Sidebar.tsx
│   │   │   └── Header.tsx
│   │   ├── Table/
│   │   │   └── DataTable.tsx
│   │   └── Form/
│   │       └── FormModal.tsx
│   ├── pages/               # 页面组件
│   │   ├── Keywords/
│   │   │   ├── index.tsx
│   │   │   ├── KeywordList.tsx
│   │   │   └── KeywordForm.tsx
│   │   ├── Scripts/
│   │   │   ├── index.tsx
│   │   │   ├── ScriptList.tsx
│   │   │   └── ScriptForm.tsx
│   │   ├── IntentKeywords/
│   │   │   └── index.tsx
│   │   ├── RiskControl/
│   │   │   └── index.tsx
│   │   └── Wechat/
│   │       └── index.tsx
│   ├── hooks/               # 自定义 Hooks
│   │   ├── useKeywords.ts
│   │   ├── useScripts.ts
│   │   └── useRequest.ts
│   ├── types/               # TypeScript 类型
│   │   ├── keyword.ts
│   │   ├── script.ts
│   │   └── api.ts
│   ├── utils/               # 工具函数
│   │   ├── request.ts
│   │   └── format.ts
│   └── styles/              # 样式文件
│       └── global.css
├── package.json
├── tsconfig.json
└── vite.config.ts
```

### 3.2 核心组件设计

#### 3.2.1 布局组件

```tsx
// components/Layout/MainLayout.tsx
import { Layout, Menu } from 'antd';
import { Outlet, useNavigate } from 'react-router-dom';

const { Sider, Content } = Layout;

export const MainLayout = () => {
  const navigate = useNavigate();
  
  const menuItems = [
    { key: '/keywords', label: '搜索关键词' },
    { key: '/scripts', label: '话术模板' },
    { key: '/intent-keywords', label: '意向关键词' },
    { key: '/risk-control', label: '风控配置' },
    { key: '/wechat', label: '微信配置' },
  ];
  
  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider>
        <div style={{ padding: '16px', color: 'white' }}>
          抖音配置管理
        </div>
        <Menu
          theme="dark"
          items={menuItems}
          onClick={({ key }) => navigate(key)}
        />
      </Sider>
      <Content style={{ padding: '24px' }}>
        <Outlet />
      </Content>
    </Layout>
  );
};
```

#### 3.2.2 关键词列表页面

```tsx
// pages/Keywords/index.tsx
import { useState } from 'react';
import { Table, Button, Space, Switch, message } from 'antd';
import { useKeywords } from '@/hooks/useKeywords';
import { KeywordForm } from './KeywordForm';

export const KeywordsPage = () => {
  const [modalOpen, setModalOpen] = useState(false);
  const { data, loading, refresh, updateKeyword, deleteKeyword } = useKeywords();
  
  const columns = [
    { title: '关键词', dataIndex: 'keyword', key: 'keyword' },
    { title: '优先级', dataIndex: 'priority', key: 'priority' },
    {
      title: '状态',
      dataIndex: 'enabled',
      key: 'enabled',
      render: (enabled: boolean, record: any) => (
        <Switch
          checked={enabled}
          onChange={(checked) => updateKeyword(record.id, { enabled: checked })}
        />
      ),
    },
    { title: '使用次数', dataIndex: 'usage_count', key: 'usage_count' },
    {
      title: '操作',
      key: 'action',
      render: (_: any, record: any) => (
        <Space>
          <Button type="link">编辑</Button>
          <Button type="link" danger onClick={() => deleteKeyword(record.id)}>
            删除
          </Button>
        </Space>
      ),
    },
  ];
  
  return (
    <div>
      <div style={{ marginBottom: 16 }}>
        <Button type="primary" onClick={() => setModalOpen(true)}>
          添加关键词
        </Button>
      </div>
      <Table
        columns={columns}
        dataSource={data}
        loading={loading}
        rowKey="id"
      />
      <KeywordForm
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        onSuccess={refresh}
      />
    </div>
  );
};
```

### 3.3 API 调用封装

```typescript
// api/client.ts
import axios from 'axios';

const client = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8000',
  timeout: 10000,
});

// 请求拦截器
client.interceptors.request.use(
  (config) => {
    // 可以在这里添加 token
    return config;
  },
  (error) => Promise.reject(error)
);

// 响应拦截器
client.interceptors.response.use(
  (response) => response.data,
  (error) => {
    // 统一错误处理
    return Promise.reject(error);
  }
);

export default client;
```

```typescript
// api/keywords.ts
import client from './client';
import type { Keyword, KeywordCreate, KeywordUpdate } from '@/types/keyword';

export const keywordsApi = {
  list: (params?: { enabled?: boolean; page?: number; size?: number }) =>
    client.get<{ total: number; items: Keyword[] }>('/api/keywords/search', { params }),
  
  create: (data: KeywordCreate) =>
    client.post<Keyword>('/api/keywords/search', data),
  
  update: (id: number, data: KeywordUpdate) =>
    client.put<Keyword>(`/api/keywords/search/${id}`, data),
  
  delete: (id: number) =>
    client.delete(`/api/keywords/search/${id}`),
};
```

### 3.4 自定义 Hooks

```typescript
// hooks/useKeywords.ts
import { useState, useEffect } from 'react';
import { message } from 'antd';
import { keywordsApi } from '@/api/keywords';
import type { Keyword, KeywordUpdate } from '@/types/keyword';

export const useKeywords = () => {
  const [data, setData] = useState<Keyword[]>([]);
  const [loading, setLoading] = useState(false);
  
  const fetchData = async () => {
    setLoading(true);
    try {
      const response = await keywordsApi.list();
      setData(response.items);
    } catch (error) {
      message.error('获取数据失败');
    } finally {
      setLoading(false);
    }
  };
  
  const updateKeyword = async (id: number, data: KeywordUpdate) => {
    try {
      await keywordsApi.update(id, data);
      message.success('更新成功');
      fetchData();
    } catch (error) {
      message.error('更新失败');
    }
  };
  
  const deleteKeyword = async (id: number) => {
    try {
      await keywordsApi.delete(id);
      message.success('删除成功');
      fetchData();
    } catch (error) {
      message.error('删除失败');
    }
  };
  
  useEffect(() => {
    fetchData();
  }, []);
  
  return {
    data,
    loading,
    refresh: fetchData,
    updateKeyword,
    deleteKeyword,
  };
};
```

---

## 4. 部署方案

### 4.1 Docker 部署

**后端 Dockerfile**
```dockerfile
# backend/Dockerfile
FROM python:3.11-slim

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

EXPOSE 8000

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
```

**前端 Dockerfile**
```dockerfile
# frontend/Dockerfile
FROM node:18-alpine AS builder

WORKDIR /app

COPY package*.json ./
RUN npm ci

COPY . .
RUN npm run build

FROM nginx:alpine
COPY --from=builder /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
```

**docker-compose.yml**
```yaml
version: '3.8'

services:
  backend:
    build: ./backend
    ports:
      - "8000:8000"
    volumes:
      - ./data:/app/data
    environment:
      - DATABASE_URL=sqlite:///./data/config.db
    restart: unless-stopped

  frontend:
    build: ./frontend
    ports:
      - "3000:80"
    depends_on:
      - backend
    restart: unless-stopped
```

### 4.2 本地开发

**后端启动**
```bash
cd backend
python -m venv venv
source venv/bin/activate  # Windows: venv\Scripts\activate
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
```

**前端启动**
```bash
cd frontend
npm install
npm run dev
```

---

## 5. 安全设计

### 5.1 CORS 配置

```python
# main.py
from fastapi.middleware.cors import CORSMiddleware

app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:3000"],  # 生产环境改为实际域名
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)
```

### 5.2 数据验证

- 使用 Pydantic 进行输入验证
- 关键词长度限制：1-100字符
- 优先级范围：1-10
- 话术长度建议：< 100字符

### 5.3 数据备份

```python
# utils/backup.py
import shutil
from datetime import datetime

def backup_database():
    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    src = "data/config.db"
    dst = f"backups/config_{timestamp}.db"
    shutil.copy2(src, dst)
```

---

## 6. 性能优化

### 6.1 数据库优化

- 为常用查询字段添加索引
- 使用分页查询，避免一次加载大量数据
- 定期清理历史版本数据

### 6.2 前端优化

- 使用 React.memo 避免不必要的重渲染
- 使用虚拟滚动处理大列表
- 图片懒加载
- 代码分割（React.lazy）

### 6.3 API 优化

- 使用 FastAPI 的异步特性
- 实现 API 响应缓存
- 压缩响应数据（gzip）

---

## 7. 测试策略

### 7.1 后端测试

```python
# tests/test_keywords.py
import pytest
from fastapi.testclient import TestClient
from main import app

client = TestClient(app)

def test_create_keyword():
    response = client.post(
        "/api/keywords/search",
        json={"keyword": "测试关键词", "priority": 8}
    )
    assert response.status_code == 200
    assert response.json()["data"]["keyword"] == "测试关键词"

def test_list_keywords():
    response = client.get("/api/keywords/search")
    assert response.status_code == 200
    assert "items" in response.json()["data"]
```

### 7.2 前端测试

```typescript
// tests/Keywords.test.tsx
import { render, screen, fireEvent } from '@testing-library/react';
import { KeywordsPage } from '@/pages/Keywords';

test('renders keywords page', () => {
  render(<KeywordsPage />);
  expect(screen.getByText('添加关键词')).toBeInTheDocument();
});

test('opens modal on button click', () => {
  render(<KeywordsPage />);
  fireEvent.click(screen.getByText('添加关键词'));
  expect(screen.getByText('新建关键词')).toBeInTheDocument();
});
```

---

## 8. 监控和日志

### 8.1 日志配置

```python
# main.py
import logging

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s',
    handlers=[
        logging.FileHandler('logs/app.log'),
        logging.StreamHandler()
    ]
)

logger = logging.getLogger(__name__)
```

### 8.2 错误追踪

- 记录所有 API 错误
- 记录数据库操作失败
- 前端使用 Error Boundary 捕获错误

---

## 9. 扩展性设计

### 9.1 未来扩展方向

1. **WebSocket 实时推送**
   - 配置修改后实时通知客户端
   - 使用 FastAPI WebSocket 支持

2. **多用户权限管理**
   - 添加用户表
   - 实现 JWT 认证
   - 角色权限控制（管理员/运营）

3. **配置 A/B 测试**
   - 支持多版本配置
   - 按比例分配流量
   - 效果数据统计

4. **数据统计和可视化**
   - 关键词使用趋势
   - 话术转化率分析
   - 风控效果评估

### 9.2 数据库迁移方案

如果未来需要迁移到 PostgreSQL/MySQL：
- 使用 Alembic 进行数据库迁移
- SQLAlchemy 支持多种数据库
- 只需修改连接字符串

---

## 10. 开发规范

### 10.1 代码规范

**Python (后端)**
- 遵循 PEP 8
- 使用 Black 格式化
- 使用 Pylint 检查

**TypeScript (前端)**
- 遵循 Airbnb 规范
- 使用 ESLint + Prettier
- 严格模式（strict: true）

### 10.2 Git 提交规范

```
feat: 新功能
fix: 修复bug
docs: 文档更新
style: 代码格式调整
refactor: 重构
test: 测试相关
chore: 构建/工具相关
```

### 10.3 API 文档

FastAPI 自动生成 Swagger 文档：
- 访问 `http://localhost:8000/docs`
- 提供交互式 API 测试
- 自动生成 OpenAPI 规范

---

## 11. 总结

本设计文档定义了抖音自动化配置管理后台的完整技术实现方案，包括：

✅ 清晰的技术架构（前后端分离）
✅ 详细的数据库设计（6个表 + 索引）
✅ 完整的 API 设计（RESTful）
✅ 前端组件化设计（React + Ant Design）
✅ Docker 部署方案
✅ 安全和性能优化
✅ 测试和监控策略
✅ 扩展性设计

**下一步**：根据本设计文档创建详细的任务分解（tasks.md），开始 MVP 阶段的开发。
