"""
意向关键词 Pydantic 模型
"""
from pydantic import BaseModel, Field
from typing import Optional
from datetime import datetime


class IntentKeywordBase(BaseModel):
    """意向关键词基础模型"""
    keyword: str = Field(..., min_length=1, max_length=50, description="关键词")
    score: int = Field(..., ge=1, le=100, description="意向分数 1-100")
    category: str = Field(..., description="分类: high/medium/low")
    enabled: bool = Field(default=True, description="是否启用")


class IntentKeywordCreate(IntentKeywordBase):
    """创建意向关键词"""
    pass


class IntentKeywordUpdate(BaseModel):
    """更新意向关键词"""
    keyword: Optional[str] = Field(None, min_length=1, max_length=50)
    score: Optional[int] = Field(None, ge=1, le=100)
    category: Optional[str] = None
    enabled: Optional[bool] = None


class IntentKeywordResponse(IntentKeywordBase):
    """意向关键词响应"""
    id: int
    match_count: int
    created_at: datetime
    updated_at: datetime
    
    class Config:
        from_attributes = True
