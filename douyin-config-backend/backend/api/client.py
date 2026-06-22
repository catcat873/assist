"""
客户端配置拉取 API（手机端使用激活码鉴权）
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
from models.user import User
from dependencies import get_user_by_code
from utils.response import success

router = APIRouter(prefix="/client", tags=["客户端"])


@router.get("/config", response_model=dict)
async def get_client_config(
    db: Session = Depends(get_db),
    current_user: User = Depends(get_user_by_code),
):
    """
    获取客户端完整配置（需要 X-Activation-Code 请求头）
    """
    uid = current_user.id

    # 1. 搜索关键词
    keywords = db.query(SearchKeyword).filter(
        SearchKeyword.user_id == uid, SearchKeyword.enabled == True
    ).order_by(SearchKeyword.priority.desc()).all()
    search_keywords = [kw.keyword for kw in keywords]
    search_keywords_full = [
        {"id": kw.id, "keyword": kw.keyword, "priority": kw.priority, "usage_count": kw.usage_count or 0}
        for kw in keywords
    ]

    # 2. 话术模板（按类型分组，返回完整对象供手机端选择）
    scripts = db.query(ScriptTemplate).filter(
        ScriptTemplate.user_id == uid, ScriptTemplate.enabled == True
    ).all()
    scripts_by_category: dict = {}
    scripts_full: list = []
    for s in scripts:
        scripts_by_category.setdefault(s.category, []).append(s.content)
        scripts_full.append({"id": s.id, "category": s.category, "content": s.content, "usage_count": s.usage_count or 0})

    # 3. 意向关键词
    intent_keywords = db.query(IntentKeyword).filter(
        IntentKeyword.user_id == uid, IntentKeyword.enabled == True
    ).all()
    intent_keywords_list = [{"keyword": kw.keyword, "score": kw.score} for kw in intent_keywords]

    # 4. 风控配置
    risk_config = db.query(RiskControl).filter(RiskControl.user_id == uid).first()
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

    # 5. 微信配置
    wechat_config = db.query(WechatConfig).filter(WechatConfig.user_id == uid).first()
    wechat_dict = {}
    if wechat_config:
        backup_wechats = []
        if wechat_config.backup_wechats:
            try:
                backup_wechats = json.loads(wechat_config.backup_wechats)
            except Exception:
                pass
        wechat_dict = {
            "primary": wechat_config.primary_wechat,
            "backups": backup_wechats,
            "auto_rotate": wechat_config.auto_rotate,
        }

    config = {
        "version": "v2.0.0",
        "updated": True,
        "config": {
            "search_keywords": search_keywords,
            "search_keywords_full": search_keywords_full,
            "scripts": scripts_by_category,
            "scripts_full": scripts_full,
            "intent_keywords": intent_keywords_list,
            "risk_control": risk_control_dict,
            "wechat": wechat_dict,
        },
    }
    return success(config)
