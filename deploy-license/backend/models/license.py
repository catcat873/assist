"""
激活码授权数据模型
"""
from sqlalchemy import Boolean, Column, DateTime, Integer, String
from sqlalchemy.sql import func
from database import Base


class LicenseCode(Base):
    """激活码表"""

    __tablename__ = "license_codes"

    id = Column(Integer, primary_key=True, index=True)
    code = Column(String(64), unique=True, index=True, nullable=False, comment="激活码")
    plan = Column(String(20), nullable=False, default="month", comment="套餐: month/year")
    duration_days = Column(Integer, nullable=False, default=30, comment="有效天数")
    is_active = Column(Boolean, nullable=False, default=True, comment="是否可用")
    bound_device_id = Column(String(128), nullable=True, comment="绑定设备ID")
    activated_at = Column(DateTime, nullable=True, comment="激活时间(服务器时间)")
    expires_at = Column(DateTime, nullable=True, comment="到期时间(服务器时间)")
    created_at = Column(DateTime, server_default=func.now(), comment="创建时间")
    updated_at = Column(DateTime, server_default=func.now(), onupdate=func.now(), comment="更新时间")

    def __repr__(self):
        return f"<LicenseCode(id={self.id}, code='{self.code}', plan='{self.plan}')>"

