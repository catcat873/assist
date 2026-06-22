"""
话术模板数据模型
"""
from sqlalchemy import Column, Integer, String, Boolean, DateTime, Text, ForeignKey
from sqlalchemy.sql import func
from database import Base


class ScriptTemplate(Base):
    """话术模板表"""
    
    __tablename__ = "script_templates"
    
    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=True, index=True, comment="所属用户")
    category = Column(String(50), nullable=False, comment="话术类型: greeting/introduce/wechat/guide")
    content = Column(Text, nullable=False, comment="话术内容")
    enabled = Column(Boolean, default=True, comment="是否启用")
    usage_count = Column(Integer, default=0, comment="使用次数")
    remark = Column(Text, comment="备注")
    created_at = Column(DateTime, server_default=func.now(), comment="创建时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")
    
    def __repr__(self):
        return f"<ScriptTemplate(id={self.id}, category='{self.category}')>"
