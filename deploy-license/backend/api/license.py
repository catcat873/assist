"""
激活码授权 API
"""
from datetime import datetime, timedelta
import re
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from database import get_db
from models.license import LicenseCode
from schemas.license import LicenseActivateRequest, LicenseValidateRequest
from utils.response import success, error

router = APIRouter(prefix="/license", tags=["授权"])

CODE_PATTERN = re.compile(r"^ymd[A-Za-z0-9]{12}$", re.IGNORECASE)


def _remaining_days(expires_at: datetime) -> int:
    now = datetime.utcnow()
    delta = expires_at - now
    if delta.total_seconds() <= 0:
        return 0
    return (delta.days + (1 if delta.seconds > 0 else 0))


@router.post("/activate")
async def activate_license(payload: LicenseActivateRequest, db: Session = Depends(get_db)):
    code = payload.code.strip()
    device_id = payload.device_id.strip()
    if not CODE_PATTERN.match(code):
        return error("激活码无效，请检查并重试。", 400)

    license_row = db.query(LicenseCode).filter(LicenseCode.code == code).first()
    if not license_row or not license_row.is_active:
        return error("激活码无效，请检查并重试。", 400)

    now = datetime.utcnow()
    if license_row.expires_at and now >= license_row.expires_at:
        return error("激活码无效，请检查并重试。", 400)

    if license_row.bound_device_id and license_row.bound_device_id != device_id:
        return error("激活码已绑定其他设备", 409)

    if not license_row.bound_device_id:
        license_row.bound_device_id = device_id
        license_row.activated_at = now
        duration_days = int(license_row.duration_days or 30)
        license_row.expires_at = now + timedelta(days=duration_days)
        db.commit()
        db.refresh(license_row)

    if not license_row.expires_at:
        return error("激活码无效，请检查并重试。", 400)

    return success(
        {
            "code": license_row.code,
            "plan": license_row.plan,
            "expires_at": license_row.expires_at.isoformat(),
            "remaining_days": _remaining_days(license_row.expires_at),
        }
    )


@router.post("/validate")
async def validate_license(payload: LicenseValidateRequest, db: Session = Depends(get_db)):
    code = payload.code.strip()
    device_id = payload.device_id.strip()

    license_row = db.query(LicenseCode).filter(LicenseCode.code == code).first()
    if not license_row or not license_row.is_active:
        return error("激活码无效，请检查并重试。", 400)
    if license_row.bound_device_id != device_id:
        return error("激活码已绑定其他设备", 409)
    if not license_row.expires_at or datetime.utcnow() >= license_row.expires_at:
        return error("激活码无效，请检查并重试。", 400)

    return success(
        {
            "code": license_row.code,
            "plan": license_row.plan,
            "expires_at": license_row.expires_at.isoformat(),
            "remaining_days": _remaining_days(license_row.expires_at),
        }
    )

