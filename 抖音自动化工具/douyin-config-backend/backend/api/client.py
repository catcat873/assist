"""
客户端配置拉取 API
"""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from typing import Optional
import json
from database import get_db
from models.keyword import SearchKeyword
from models.script import ScriptTemplate
from models.intent_keyword import IntentKeyword
from models.risk_control import RiskControl
from models.wechat_config import WechatConfig
from utils.response import success

router = APIRouter(prefix="/client", tags=["客户端"])


@router.get("/config", response_model=dict)
async def get_client_config(
    device_id: Optional[str] = None,
    version: Optional[str] = None,
    db: Session = Depends(get_db)
):
    """
    获取客户端完整配置
    
    Args:
        device_id: 设备ID（可选）
        version: 当前版本（可选，用于版本控制）
    """
    
    # 1. 获取搜索关键词
    keywords = db.query(SearchKeyword).filter(SearchKeyword.enabled == True).order_by(
        SearchKeyword.priority.desc()
    ).all()
    search_keywords = [kw.keyword for kw in keywords]
    
    # 2. 获取话术模板（按类型分组）
    scripts = db.query(ScriptTemplate).filter(ScriptTemplate.enabled == True).all()
    scripts_dict = {
        "greeting": [],
        "introduce": [],
        "wechat": [],
        "guide": []
    }
    for script in scripts:
        if script.category in scripts_dict:
            scripts_dict[script.category].append(script.content)
    
    # 3. 获取意向关键词
    intent_keywords = db.query(IntentKeyword).filter(IntentKeyword.enabled == True).all()
    intent_keywords_list = [
        {"keyword": kw.keyword, "score": kw.score}
        for kw in intent_keywords
    ]
    
    # 4. 获取风控配置（优先设备专属，否则默认）
    risk_config = None
    if device_id:
        risk_config = db.query(RiskControl).filter(RiskControl.device_id == device_id).first()
    if not risk_config:
        risk_config = db.query(RiskControl).filter(RiskControl.device_id == None).first()
    
    risk_control_dict = {}
    if risk_config:
        risk_control_dict = {
            "max_comments_per_day": risk_config.max_comments_per_day,
            "max_dm_per_day": risk_config.max_dm_per_day,
            "comment_interval_min": risk_config.comment_interval_min,
            "comment_interval_max": risk_config.comment_interval_max,
            "dm_interval_min": risk_config.dm_interval_min,
            "dm_interval_max": risk_config.dm_interval_max,
            "click_offset_range": risk_config.click_offset_range,
            "delay_range_min": risk_config.delay_range_min,
            "delay_range_max": risk_config.delay_range_max,
        }
    
    # 5. 获取微信配置
    wechat_config = db.query(WechatConfig).first()
    wechat_dict = {}
    if wechat_config:
        backup_wechats = []
        if wechat_config.backup_wechats:
            try:
                backup_wechats = json.loads(wechat_config.backup_wechats)
            except:
                pass
        
        wechat_dict = {
            "primary": wechat_config.primary_wechat,
            "backups": backup_wechats,
            "auto_rotate": wechat_config.auto_rotate
        }
    
    # 组装完整配置
    config = {
        "version": "v1.0.0",  # 可以从数据库读取或动态生成
        "updated": True,  # 可以通过版本号判断
        "config": {
            "search_keywords": search_keywords,
            "scripts": scripts_dict,
            "intent_keywords": intent_keywords_list,
            "risk_control": risk_control_dict,
            "wechat": wechat_dict
        }
    }
    
    return success(config)
