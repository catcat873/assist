"""
搜索关键词数据模型
"""
from sqlalchemy import Column, Integer, String, Boolean, DateTime, Text, ForeignKey
from sqlalchemy.sql import func
from database import Base


class SearchKeyword(Base):
    """搜索关键词表"""
    
    __tablename__ = "search_keywords"
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=True, index=True, comment="所属用户")
    keyword = Column(String(100), nullable=False, comment="关键词文本")
    priority = Column(Integer, default=5, comment="优先级 1-10")
    enabled = Column(Boolean, default=True, comment="是否启用")
    usage_count = Column(Integer, default=0, comment="使用次数")
    remark = Column(Text, comment="备注")
    created_at = Column(DateTime, server_default=func.now(), comment="创建时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")
    
    def __repr__(self):
        return f"<SearchKeyword(id={self.id}, keyword='{self.keyword}')>"
