"""
搜索关键词 Pydantic 模型
"""
from pydantic import BaseModel, Field
from typing import Optional
from datetime import datetime


class KeywordBase(BaseModel):
    """关键词基础模型"""
    keyword: str = Field(..., min_length=1, max_length=100, description="关键词文本")
    priority: int = Field(default=5, ge=1, le=10, description="优先级 1-10")
    enabled: bool = Field(default=True, description="是否启用")
    remark: Optional[str] = Field(None, description="备注")


class KeywordCreate(KeywordBase):
    """创建关键词"""
    pass


class KeywordUpdate(BaseModel):
    """更新关键词"""
    keyword: Optional[str] = Field(None, min_length=1, max_length=100)
    priority: Optional[int] = Field(None, ge=1, le=10)
    enabled: Optional[bool] = None
    remark: Optional[str] = None


class KeywordResponse(KeywordBase):
    """关键词响应"""
    id: int
    usage_count: int
    created_at: datetime
    updated_at: datetime
    
    class Config:
        from_attributes = True
