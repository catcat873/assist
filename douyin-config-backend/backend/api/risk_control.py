"""
风控配置 API
"""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from database import get_db
from models.risk_control import RiskControl
from models.user import User
from schemas.risk_control import RiskControlUpdate, RiskControlResponse
from dependencies import get_current_user
from utils.response import success

router = APIRouter(prefix="/risk-control", tags=["风控配置"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def get_risk_control(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """获取当前用户的风控配置"""
    config = db.query(RiskControl).filter(RiskControl.user_id == current_user.id).first()
    if not config:
        config = RiskControl(user_id=current_user.id)
        db.add(config)
        db.commit()
        db.refresh(config)
    return success(RiskControlResponse.from_orm(config).dict())


@router.put("", response_model=dict)
@router.put("/", response_model=dict)
async def update_risk_control(
    config: RiskControlUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    """更新当前用户的风控配置"""
    db_config = db.query(RiskControl).filter(RiskControl.user_id == current_user.id).first()
    if not db_config:
        db_config = RiskControl(user_id=current_user.id)
        db.add(db_config)

    update_data = config.dict(exclude_unset=True)
    update_data.pop("device_id", None)
    for field, value in update_data.items():
        setattr(db_config, field, value)

    db.commit()
    db.refresh(db_config)
    return success(RiskControlResponse.from_orm(db_config).dict(), "更新成功")
