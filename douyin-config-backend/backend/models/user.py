"""
用户数据模型
"""
import uuid
from sqlalchemy import Boolean, Column, DateTime, Integer, String
from sqlalchemy.sql import func
from database import Base


class User(Base):
    """用户表（每个用户对应一个手机端 + 一个激活码）"""

    __tablename__ = "users"

    id = Column(Integer, primary_key=True, index=True)
    username = Column(String(50), unique=True, index=True, nullable=False, comment="用户名")
    password_hash = Column(String(128), nullable=False, comment="密码哈希")
    activation_code = Column(
        String(64), unique=True, index=True, nullable=False,
        default=lambda: uuid.uuid4().hex, comment="激活码（手机端使用）"
    )
    is_active = Column(Boolean, default=True, comment="账号是否有效")
    is_admin = Column(Boolean, default=False, comment="是否为管理员（激活码端专用）")
    created_at = Column(DateTime, server_default=func.now(), comment="注册时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")

    def __repr__(self):
        return f"<User(id={self.id}, username='{self.username}')>"
