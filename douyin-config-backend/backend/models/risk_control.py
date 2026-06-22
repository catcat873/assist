"""
风控配置数据模型
"""
from sqlalchemy import Column, Integer, String, DateTime, ForeignKey
from sqlalchemy.sql import func
from database import Base


class RiskControl(Base):
    """风控配置表"""
    
    __tablename__ = "risk_controls"
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=True, index=True, comment="所属用户")
    device_id = Column(String(100), nullable=True, comment="设备ID（保留字段）")
    max_comments_per_day = Column(Integer, default=25, comment="每次评论上限")
    max_dm_per_day = Column(Integer, default=18, comment="每次私信上限（单次运行最多私信用户数）")
    comment_interval_min = Column(Integer, default=30, comment="评论最小间隔（秒）")
    comment_interval_max = Column(Integer, default=120, comment="评论最大间隔（秒）")
    dm_interval_min = Column(Integer, default=60, comment="私信最小间隔（秒）")
    dm_interval_max = Column(Integer, default=180, comment="私信最大间隔（秒）")
    click_offset_range = Column(Integer, default=10, comment="点击偏移范围（像素）")
    delay_range_min = Column(Integer, default=300, comment="延迟最小值（毫秒）")
    delay_range_max = Column(Integer, default=500, comment="延迟最大值（毫秒）")
    created_at = Column(DateTime, server_default=func.now(), comment="创建时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")
    
    def __repr__(self):
        return f"<RiskControl(id={self.id}, device_id='{self.device_id}')>"
