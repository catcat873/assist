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
from api import keywords, scripts, intent_keywords, risk_control, wechat, client, license

# 创建 FastAPI 应用（禁用自动重定向）
app = FastAPI(
    title=settings.APP_NAME,
    version=settings.APP_VERSION,
    description="抖音自动化配置管理后台 API",
    docs_url="/docs",
    redoc_url="/redoc",
    redirect_slashes=False  # 禁用自动添加斜杠的重定向
)

# 配置 CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.CORS_ORIGINS,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# 注册路由
app.include_router(keywords.router, prefix=settings.API_PREFIX)
app.include_router(scripts.router, prefix=settings.API_PREFIX)
app.include_router(intent_keywords.router, prefix=settings.API_PREFIX)
app.include_router(risk_control.router, prefix=settings.API_PREFIX)
app.include_router(wechat.router, prefix=settings.API_PREFIX)
app.include_router(client.router, prefix=settings.API_PREFIX)
app.include_router(license.router, prefix=settings.API_PREFIX)


@app.on_event("startup")
async def startup_event():
    """应用启动时执行"""
    # 确保 data 目录存在
    os.makedirs("data", exist_ok=True)
    
    # 初始化数据库
    init_db()
    print("✅ 数据库初始化完成")
    
    # 兼容旧库：确保 search_keywords.usage_count 字段存在
    with engine.connect() as conn:
        columns = conn.execute(text("PRAGMA table_info(search_keywords)")).fetchall()
        has_usage_count = any(col[1] == "usage_count" for col in columns)
        if not has_usage_count:
            conn.execute(text("ALTER TABLE search_keywords ADD COLUMN usage_count INTEGER DEFAULT 0"))
            conn.commit()
            print("✅ 已补齐字段 search_keywords.usage_count")
    
    # 插入测试数据（仅在开发环境）
    from database import SessionLocal
    from models.keyword import SearchKeyword
    from models.script import ScriptTemplate
    from models.intent_keyword import IntentKeyword
    from models.risk_control import RiskControl
    from models.wechat_config import WechatConfig
    
    db = SessionLocal()
    
    # 检查是否已有数据
    if db.query(SearchKeyword).count() == 0:
        # 插入示例关键词
        keywords = [
            SearchKeyword(keyword="短视频 创业 副业", priority=8, enabled=True),
            SearchKeyword(keyword="抖音 变现 项目", priority=7, enabled=True),
            SearchKeyword(keyword="自媒体 赚钱", priority=6, enabled=False),
        ]
        db.add_all(keywords)
        
        # 插入示例话术
        scripts = [
            ScriptTemplate(category="greeting", content="嗨，看到你也在关注这个领域，方便的话可以聊聊~", enabled=True),
            ScriptTemplate(category="greeting", content="哈喽～看你对这个话题也很感兴趣，有机会交流一下", enabled=True),
            ScriptTemplate(category="introduce", content="我这边整理了一套从起号到变现的完整流程，有时间可以发你看看", enabled=True),
            ScriptTemplate(category="wechat", content="后面有空可以详细聊聊，资料都在微信上，你可以加我微信：", enabled=True),
            ScriptTemplate(category="guide", content="有意向的话可以加上我的微信，备注一下就好，给你发一份详细资料～", enabled=True),
        ]
        db.add_all(scripts)
        
        # 插入示例意向关键词
        intent_keywords = [
            IntentKeyword(keyword="创业", score=30, category="high", enabled=True),
            IntentKeyword(keyword="微信", score=30, category="high", enabled=True),
            IntentKeyword(keyword="合作", score=30, category="high", enabled=True),
            IntentKeyword(keyword="副业", score=20, category="medium", enabled=True),
            IntentKeyword(keyword="赚钱", score=20, category="medium", enabled=True),
            IntentKeyword(keyword="学习", score=10, category="low", enabled=True),
        ]
        db.add_all(intent_keywords)
        
        # 插入默认风控配置
        risk_control = RiskControl(device_id=None)
        db.add(risk_control)
        
        # 插入默认微信配置
        wechat_config = WechatConfig(
            primary_wechat="your_wechat_id",
            backup_wechats="[]",
            auto_rotate=False
        )
        db.add(wechat_config)
        
        db.commit()
        print("✅ 测试数据插入完成")
    
    db.close()


@app.get("/")
async def root():
    """根路径"""
    return {
        "message": "抖音自动化配置管理后台 API",
        "version": settings.APP_VERSION,
        "docs": "/docs"
    }


@app.get("/health")
async def health_check():
    """健康检查"""
    return {"status": "ok"}


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)
