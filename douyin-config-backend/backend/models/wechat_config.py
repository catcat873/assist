"""
微信配置数据模型
"""
from sqlalchemy import Column, Integer, String, Boolean, DateTime, Text, ForeignKey
from sqlalchemy.sql import func
from database import Base


class WechatConfig(Base):
    """微信配置表"""
    
    __tablename__ = "wechat_configs"
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=True, index=True, comment="所属用户")
    primary_wechat = Column(String(50), nullable=False, default="", comment="主微信号")
    backup_wechats = Column(Text, comment="备用微信号列表（JSON）")
    auto_rotate = Column(Boolean, default=False, comment="是否自动轮换")
    created_at = Column(DateTime, server_default=func.now(), comment="创建时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")
    
    def __repr__(self):
        return f"<WechatConfig(id={self.id}, primary_wechat='{self.primary_wechat}')>"
