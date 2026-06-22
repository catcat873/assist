"""
激活码授权与管理 API
"""
from datetime import datetime, timedelta
import secrets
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


def _to_item(license_row: LicenseCode) -> dict:
    now = datetime.utcnow()
    expires_at = license_row.expires_at
    status = "unused"
    remaining_days = 0
    if not license_row.is_active:
        status = "disabled"
    elif expires_at:
        if now >= expires_at:
            status = "expired"
        else:
            status = "active"
            remaining_days = _remaining_days(expires_at)
    return {
        "id": license_row.id,
        "code": license_row.code,
        "plan": license_row.plan,
        "duration_days": license_row.duration_days,
        "is_active": license_row.is_active,
        "bound_device_id": license_row.bound_device_id,
        "activated_at": license_row.activated_at.isoformat() if license_row.activated_at else None,
        "expires_at": expires_at.isoformat() if expires_at else None,
        "created_at": license_row.created_at.isoformat() if license_row.created_at else None,
        "updated_at": license_row.updated_at.isoformat() if license_row.updated_at else None,
        "status": status,
        "remaining_days": remaining_days,
    }


def _new_code() -> str:
    # ymd + 12位大写字母数字
    alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    suffix = "".join(secrets.choice(alphabet) for _ in range(12))
    return f"ymd{suffix}"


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


@router.get("/codes")
async def list_license_codes(
    page: int = 1,
    size: int = 20,
    db: Session = Depends(get_db),
):
    page = max(1, page)
    size = max(1, min(size, 200))
    query = db.query(LicenseCode)
    total = query.count()
    rows = (
        query.order_by(LicenseCode.id.desc())
        .offset((page - 1) * size)
        .limit(size)
        .all()
    )
    return success(
        {
            "total": total,
            "page": page,
            "size": size,
            "items": [_to_item(row) for row in rows],
        }
    )


@router.post("/codes/generate")
async def generate_license_codes(
    count: int = 1,
    duration_days: int = 30,
    plan: str = "month",
    db: Session = Depends(get_db),
):
    count = max(1, min(count, 200))
    duration_days = max(1, min(duration_days, 3650))
    plan = (plan or "month").strip()[:20]
    created_rows = []
    for _ in range(count):
        code = _new_code()
        # 极小概率冲突，最多重试5次
        for _retry in range(5):
            exists = db.query(LicenseCode).filter(LicenseCode.code == code).first()
            if not exists:
                break
            code = _new_code()
        row = LicenseCode(
            code=code,
            plan=plan,
            duration_days=duration_days,
            is_active=True,
        )
        db.add(row)
        created_rows.append(row)
    db.commit()
    for row in created_rows:
        db.refresh(row)
    return success(
        {
            "count": len(created_rows),
            "items": [_to_item(row) for row in created_rows],
        },
        "生成成功",
    )


@router.post("/codes/{code}/disable")
async def disable_license_code(code: str, db: Session = Depends(get_db)):
    code = (code or "").strip()
    row = db.query(LicenseCode).filter(LicenseCode.code == code).first()
    if not row:
        return error("激活码不存在", 404)
    row.is_active = False
    db.commit()
    db.refresh(row)
    return success(_to_item(row), "已禁用")


@router.post("/codes/{code}/enable")
async def enable_license_code(code: str, db: Session = Depends(get_db)):
    code = (code or "").strip()
    row = db.query(LicenseCode).filter(LicenseCode.code == code).first()
    if not row:
        return error("激活码不存在", 404)
    row.is_active = True
    db.commit()
    db.refresh(row)
    return success(_to_item(row), "已启用")
