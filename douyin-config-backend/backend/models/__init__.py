"""
数据模型包
"""
from models.keyword import SearchKeyword
from models.script import ScriptTemplate
from models.intent_keyword import IntentKeyword
from models.license import LicenseCode
from models.risk_control import RiskControl
from models.wechat_config import WechatConfig

__all__ = [
    "SearchKeyword",
    "ScriptTemplate",
    "IntentKeyword",
    "LicenseCode",
    "RiskControl",
    "WechatConfig",
]
