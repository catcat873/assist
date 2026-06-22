"""
意向关键词数据模型
"""
from sqlalchemy import Column, Integer, String, Boolean, DateTime, ForeignKey
from sqlalchemy.sql import func
from database import Base


class IntentKeyword(Base):
    """意向关键词表"""
    
    __tablename__ = "intent_keywords"
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=True, index=True, comment="所属用户")
    keyword = Column(String(50), nullable=False, comment="关键词")
    score = Column(Integer, nullable=False, comment="意向分数 1-100")
    category = Column(String(20), nullable=False, comment="分类: high/medium/low")
    enabled = Column(Boolean, default=True, comment="是否启用")
    match_count = Column(Integer, default=0, comment="匹配次数")
    created_at = Column(DateTime, server_default=func.now(), comment="创建时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")
    
    def __repr__(self):
        return f"<IntentKeyword(id={self.id}, keyword='{self.keyword}', score={self.score})>"
