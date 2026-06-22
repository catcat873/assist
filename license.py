"""
激活码授权相关请求模型
"""
from pydantic import BaseModel, Field


class LicenseActivateRequest(BaseModel):
    code: str = Field(..., min_length=6, max_length=64)
    device_id: str = Field(..., min_length=4, max_length=128)


class LicenseValidateRequest(BaseModel):
    code: str = Field(..., min_length=6, max_length=64)
    device_id: str = Field(..., min_length=4, max_length=128)

