"""
FastAPI 应用入口
"""
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import text
import os
from config import settings
from database import init_db, engine

# 导入所有路由
from api import keywords, scripts, intent_keywords, risk_control, wechat, client, license, auth

# 创建 FastAPI 应用（禁用自动重定向）
app = FastAPI(
    title=settings.APP_NAME,
    version=settings.APP_VERSION,
    description="抖音自动化配置管理后台 API",
    docs_url="/docs",
    redoc_url="/redoc",
    redirect_slashes=False,
)

# 配置 CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# 注册路由
app.include_router(auth.router, prefix=settings.API_PREFIX)
app.include_router(keywords.router, prefix=settings.API_PREFIX)
app.include_router(scripts.router, prefix=settings.API_PREFIX)
app.include_router(intent_keywords.router, prefix=settings.API_PREFIX)
app.include_router(risk_control.router, prefix=settings.API_PREFIX)
app.include_router(wechat.router, prefix=settings.API_PREFIX)
app.include_router(client.router, prefix=settings.API_PREFIX)
app.include_router(license.router, prefix=settings.API_PREFIX)


def _add_column_if_missing(conn, table: str, column: str, col_def: str, db_url: str):
    """为旧表补加列（兼容 SQLite 和 PostgreSQL）"""
    try:
        if "sqlite" in db_url:
            cols = conn.execute(text(f"PRAGMA table_info({table})")).fetchall()
            exists = any(c[1] == column for c in cols)
        else:
            # PostgreSQL
            result = conn.execute(text(
                f"SELECT column_name FROM information_schema.columns "
                f"WHERE table_name=:t AND column_name=:c"
            ), {"t": table, "c": column}).fetchone()
            exists = result is not None

        if not exists:
            conn.execute(text(f"ALTER TABLE {table} ADD COLUMN {column} {col_def}"))
            conn.commit()
            print(f"✅ 已补齐字段 {table}.{column}")
    except Exception as e:
        print(f"⚠️  迁移 {table}.{column} 时出错（可忽略）: {e}")


@app.on_event("startup")
async def startup_event():
    """应用启动时执行"""
    os.makedirs("data", exist_ok=True)

    # 初始化数据库（创建不存在的表，包括新增的 users 表）
    init_db()
    print("✅ 数据库初始化完成")

    # 兼容迁移：为旧表补加 user_id 等列（SQLite & PostgreSQL）
    db_url = str(settings.DATABASE_URL).lower()
    with engine.connect() as conn:
        _add_column_if_missing(conn, "search_keywords", "usage_count", "INTEGER DEFAULT 0", db_url)
        _add_column_if_missing(conn, "search_keywords", "user_id", "INTEGER REFERENCES users(id)", db_url)
        _add_column_if_missing(conn, "script_templates", "user_id", "INTEGER REFERENCES users(id)", db_url)
        _add_column_if_missing(conn, "intent_keywords", "user_id", "INTEGER REFERENCES users(id)", db_url)
        _add_column_if_missing(conn, "risk_controls", "user_id", "INTEGER REFERENCES users(id)", db_url)
        _add_column_if_missing(conn, "wechat_configs", "user_id", "INTEGER REFERENCES users(id)", db_url)
        _add_column_if_missing(conn, "users", "is_admin", "BOOLEAN DEFAULT FALSE", db_url)

    # 确保 root 账号始终是管理员
    try:
        with engine.connect() as conn:
            conn.execute(text("UPDATE users SET is_admin = TRUE WHERE username = 'root'"))
            conn.commit()
        print("✅ root 账号已设为管理员")
    except Exception as e:
        print(f"⚠️  设置 root 管理员时出错（可忽略）: {e}")

    print("✅ 数据库迁移检查完成")


@app.get("/")
async def root():
    return {
        "message": "抖音自动化配置管理后台 API",
        "version": settings.APP_VERSION,
        "docs": "/docs",
    }


@app.get("/health")
async def health_check():
    return {"status": "ok"}


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)
