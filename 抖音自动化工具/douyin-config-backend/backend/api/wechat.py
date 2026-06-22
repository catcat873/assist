"""
微信配置 API
"""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
import json
from database import get_db
from models.wechat_config import WechatConfig
from schemas.wechat_config import WechatConfigUpdate, WechatConfigResponse
from utils.response import success

router = APIRouter(prefix="/wechat", tags=["微信配置"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def get_wechat_config(db: Session = Depends(get_db)):
    """获取微信配置"""
    config = db.query(WechatConfig).first()
    
    if not config:
        # 如果没有配置，创建默认配置
        config = WechatConfig(
            primary_wechat="your_wechat_id",
            backup_wechats="[]",
            auto_rotate=False
        )
        db.add(config)
        db.commit()
        db.refresh(config)
    
    # 手动构建响应
    backup_list = []
    if config.backup_wechats:
        try:
            backup_list = json.loads(config.backup_wechats)
        except:
            backup_list = []
    
    return success({
        "id": config.id,
        "primary_wechat": config.primary_wechat,
        "backup_wechats": backup_list,
        "auto_rotate": config.auto_rotate,
        "created_at": config.created_at.isoformat() if config.created_at else None,
        "updated_at": config.updated_at.isoformat() if config.updated_at else None
    })


@router.put("", response_model=dict)
@router.put("/", response_model=dict)
async def update_wechat_config(
    config: WechatConfigUpdate,
    db: Session = Depends(get_db)
):
    """更新微信配置"""
    db_config = db.query(WechatConfig).first()
    
    if not db_config:
        # 创建新配置
        config_dict = config.dict()
        config_dict["backup_wechats"] = json.dumps(config_dict.get("backup_wechats", []))
        db_config = WechatConfig(**config_dict)
        db.add(db_config)
    else:
        # 更新现有配置
        update_data = config.dict(exclude_unset=True)
        if "backup_wechats" in update_data:
            update_data["backup_wechats"] = json.dumps(update_data["backup_wechats"])
        
        for field, value in update_data.items():
            setattr(db_config, field, value)
    
    db.commit()
    db.refresh(db_config)
    
    # 手动构建响应
    backup_list = []
    if db_config.backup_wechats:
        try:
            backup_list = json.loads(db_config.backup_wechats)
        except:
            backup_list = []
    
    return success({
        "id": db_config.id,
        "primary_wechat": db_config.primary_wechat,
        "backup_wechats": backup_list,
        "auto_rotate": db_config.auto_rotate,
        "created_at": db_config.created_at.isoformat() if db_config.created_at else None,
        "updated_at": db_config.updated_at.isoformat() if db_config.updated_at else None
    }, "更新成功")
