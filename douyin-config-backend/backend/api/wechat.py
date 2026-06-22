"""
微信配置 API
"""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
import json
from database import get_db
from models.wechat_config import WechatConfig
from models.user import User
from schemas.wechat_config import WechatConfigUpdate, WechatConfigResponse
from dependencies import get_current_user
from utils.response import success

router = APIRouter(prefix="/wechat", tags=["微信配置"])


def _build_response(config: WechatConfig) -> dict:
    backup_list = []
    if config.backup_wechats:
        try:
            backup_list = json.loads(config.backup_wechats)
        except Exception:
            backup_list = []
    return {
        "id": config.id,
        "primary_wechat": config.primary_wechat,
        "backup_wechats": backup_list,
        "auto_rotate": config.auto_rotate,
        "created_at": config.created_at.isoformat() if config.created_at else None,
        "updated_at": config.updated_at.isoformat() if config.updated_at else None,
    }


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def get_wechat_config(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    config = db.query(WechatConfig).filter(WechatConfig.user_id == current_user.id).first()
    if not config:
        config = WechatConfig(user_id=current_user.id, primary_wechat="", backup_wechats="[]", auto_rotate=False)
        db.add(config)
        db.commit()
        db.refresh(config)
    return success(_build_response(config))


@router.put("", response_model=dict)
@router.put("/", response_model=dict)
async def update_wechat_config(
    config: WechatConfigUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_config = db.query(WechatConfig).filter(WechatConfig.user_id == current_user.id).first()
    update_data = config.dict(exclude_unset=True)
    if "backup_wechats" in update_data:
        update_data["backup_wechats"] = json.dumps(update_data["backup_wechats"])

    if not db_config:
        db_config = WechatConfig(user_id=current_user.id, primary_wechat="", backup_wechats="[]", auto_rotate=False)
        db.add(db_config)

    for field, value in update_data.items():
        setattr(db_config, field, value)

    db.commit()
    db.refresh(db_config)
    return success(_build_response(db_config), "更新成功")
