"""
微信配置 Pydantic 模型
"""
from pydantic import BaseModel, Field
from typing import Optional, List
from datetime import datetime


class WechatConfigBase(BaseModel):
    """微信配置基础模型"""
    primary_wechat: str = Field(..., min_length=6, max_length=50, description="主微信号")
    backup_wechats: Optional[List[str]] = Field(default=[], description="备用微信号列表")
    auto_rotate: bool = Field(default=False, description="是否自动轮换")


class WechatConfigUpdate(WechatConfigBase):
    """更新微信配置"""
    primary_wechat: Optional[str] = Field(None, min_length=6, max_length=50)


class WechatConfigResponse(WechatConfigBase):
    """微信配置响应"""
    id: int
    created_at: datetime
    updated_at: datetime
    
    class Config:
        from_attributes = True
