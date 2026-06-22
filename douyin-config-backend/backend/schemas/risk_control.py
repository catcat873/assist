"""
风控配置 Pydantic 模型
"""
from pydantic import BaseModel, Field
from typing import Optional
from datetime import datetime


class RiskControlBase(BaseModel):
    """风控配置基础模型"""
    device_id: Optional[str] = Field(None, description="设备ID，NULL表示默认配置")
    max_comments_per_day: int = Field(default=25, ge=1, description="每次评论上限")
    max_dm_per_day: int = Field(default=18, ge=1, description="每次私信上限（单次运行最多私信用户数）")
    comment_interval_min: int = Field(default=30, ge=1, description="评论最小间隔（秒）")
    comment_interval_max: int = Field(default=120, ge=1, description="评论最大间隔（秒）")
    dm_interval_min: int = Field(default=60, ge=1, description="私信最小间隔（秒）")
    dm_interval_max: int = Field(default=180, ge=1, description="私信最大间隔（秒）")
    click_offset_range: int = Field(default=10, ge=0, description="点击偏移范围（像素）")
    delay_range_min: int = Field(default=300, ge=0, description="延迟最小值（毫秒）")
    delay_range_max: int = Field(default=500, ge=0, description="延迟最大值（毫秒）")


class RiskControlUpdate(RiskControlBase):
    """更新风控配置"""
    pass


class RiskControlResponse(RiskControlBase):
    """风控配置响应"""
    id: int
    created_at: datetime
    updated_at: datetime
    
    class Config:
        from_attributes = True
