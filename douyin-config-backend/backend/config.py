"""
配置文件
"""
from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    """应用配置"""
    
    # 应用信息
    APP_NAME: str = "抖音自动化配置管理后台"
    APP_VERSION: str = "1.0.0"
    
    # 数据库配置
    DATABASE_URL: str = "sqlite+aiosqlite:///./data/config.db"
    
    # CORS 配置
    CORS_ORIGINS: list = ["http://localhost:3000", "http://localhost:5173"]
    
    # API 配置
    API_PREFIX: str = "/api"

    # JWT 认证
    JWT_SECRET: str = "douyin-auto-secret-change-in-production-2025"
    JWT_ALGORITHM: str = "HS256"
    JWT_EXPIRE_HOURS: int = 24 * 7  # 7天
    
    class Config:
        env_file = ".env"


settings = Settings()
