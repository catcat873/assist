"""
风控配置 API
"""
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional
from database import get_db
from models.risk_control import RiskControl
from schemas.risk_control import RiskControlUpdate, RiskControlResponse
from utils.response import success

router = APIRouter(prefix="/risk-control", tags=["风控配置"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def get_risk_control(
    device_id: Optional[str] = None,
    db: Session = Depends(get_db)
):
    """获取风控配置"""
    # 先查找设备专属配置
    if device_id:
        config = db.query(RiskControl).filter(RiskControl.device_id == device_id).first()
        if config:
            return success(RiskControlResponse.from_orm(config).dict())
    
    # 查找默认配置
    config = db.query(RiskControl).filter(RiskControl.device_id == None).first()
    
    if not config:
        # 如果没有默认配置，创建一个
        config = RiskControl(device_id=None)
        db.add(config)
        db.commit()
        db.refresh(config)
    
    return success(RiskControlResponse.from_orm(config).dict())


@router.put("", response_model=dict)
@router.put("/", response_model=dict)
async def update_risk_control(
    config: RiskControlUpdate,
    db: Session = Depends(get_db)
):
    """更新风控配置"""
    device_id = config.device_id
    
    # 查找现有配置
    db_config = db.query(RiskControl).filter(RiskControl.device_id == device_id).first()
    
    if not db_config:
        # 创建新配置
        db_config = RiskControl(**config.dict())
        db.add(db_config)
    else:
        # 更新现有配置
        update_data = config.dict()
        for field, value in update_data.items():
            setattr(db_config, field, value)
    
    db.commit()
    db.refresh(db_config)
    
    return success(RiskControlResponse.from_orm(db_config).dict(), "更新成功")
