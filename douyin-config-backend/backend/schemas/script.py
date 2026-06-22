"""
话术模板 Pydantic 模型
"""
from pydantic import BaseModel, Field
from typing import Optional
from datetime import datetime


class ScriptBase(BaseModel):
    """话术基础模型"""
    category: str = Field(..., description="话术类型: greeting/introduce/wechat/guide")
    content: str = Field(..., min_length=1, description="话术内容")
    enabled: bool = Field(default=True, description="是否启用")
    remark: Optional[str] = Field(None, description="备注")


class ScriptCreate(ScriptBase):
    """创建话术"""
    pass


class ScriptUpdate(BaseModel):
    """更新话术"""
    category: Optional[str] = None
    content: Optional[str] = Field(None, min_length=1)
    enabled: Optional[bool] = None
    remark: Optional[str] = None


class ScriptResponse(ScriptBase):
    """话术响应"""
    id: int
    usage_count: int
    created_at: datetime
    updated_at: datetime
    
    class Config:
        from_attributes = True
