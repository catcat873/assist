"""
用户认证 API：注册 / 登录 / 当前用户 / 激活码验证
"""
import uuid
import bcrypt
from datetime import datetime, timedelta
from fastapi import APIRouter, Depends, HTTPException, status, Header
from sqlalchemy.orm import Session
from typing import Optional
from jose import jwt

from database import get_db
from models.user import User
from models.risk_control import RiskControl
from models.wechat_config import WechatConfig
from schemas.user import UserRegister, UserLogin, UserResponse, TokenResponse
from dependencies import get_current_user
from config import settings
from utils.response import success

router = APIRouter(prefix="/auth", tags=["认证"])


def _hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")


def _verify_password(plain: str, hashed: str) -> bool:
    return bcrypt.checkpw(plain.encode("utf-8"), hashed.encode("utf-8"))


def _create_token(user_id: int) -> str:
    expire = datetime.utcnow() + timedelta(hours=settings.JWT_EXPIRE_HOURS)
    payload = {"sub": str(user_id), "exp": expire}
    return jwt.encode(payload, settings.JWT_SECRET, algorithm=settings.JWT_ALGORITHM)


def _init_user_defaults(db: Session, user_id: int):
    """为新用户创建默认风控配置和微信配置"""
    db.add(RiskControl(user_id=user_id))
    db.add(WechatConfig(user_id=user_id, primary_wechat="", backup_wechats="[]", auto_rotate=False))
    db.commit()


@router.post("/register", response_model=dict)
async def register(body: UserRegister, db: Session = Depends(get_db)):
    """注册新用户，自动生成激活码"""
    if db.query(User).filter(User.username == body.username).first():
        raise HTTPException(status_code=400, detail="用户名已存在")

    user = User(
        username=body.username,
        password_hash=_hash_password(body.password),
        activation_code=uuid.uuid4().hex,
        is_admin=getattr(body, "is_admin", False),
    )
    db.add(user)
    db.commit()
    db.refresh(user)

    _init_user_defaults(db, user.id)

    token = _create_token(user.id)
    return success(
        TokenResponse(
            access_token=token,
            user=UserResponse.model_validate(user),
        ).model_dump(),
        "注册成功",
    )


@router.post("/login", response_model=dict)
async def login(body: UserLogin, db: Session = Depends(get_db)):
    """普通用户登录（仅允许非管理员账号，对应 3000 端口）"""
    user = db.query(User).filter(User.username == body.username).first()
    if not user or not _verify_password(body.password, user.password_hash):
        raise HTTPException(status_code=401, detail="用户名或密码错误")
    if not user.is_active:
        raise HTTPException(status_code=403, detail="账号已被禁用")
    if getattr(user, "is_admin", False):
        raise HTTPException(status_code=403, detail="管理员账号请前往管理端登录")

    token = _create_token(user.id)
    return success(
        TokenResponse(
            access_token=token,
            user=UserResponse.model_validate(user),
        ).model_dump(),
        "登录成功",
    )


@router.post("/admin-login", response_model=dict)
async def admin_login(body: UserLogin, db: Session = Depends(get_db)):
    """管理员登录（仅允许 is_admin=True 的账号，对应 3333 端口）"""
    user = db.query(User).filter(User.username == body.username).first()
    if not user or not _verify_password(body.password, user.password_hash):
        raise HTTPException(status_code=401, detail="用户名或密码错误")
    if not user.is_active:
        raise HTTPException(status_code=403, detail="账号已被禁用")
    if not getattr(user, "is_admin", False):
        raise HTTPException(status_code=403, detail="该账号无管理员权限")

    token = _create_token(user.id)
    return success(
        TokenResponse(
            access_token=token,
            user=UserResponse.model_validate(user),
        ).model_dump(),
        "登录成功",
    )


@router.get("/me", response_model=dict)
async def me(current_user: User = Depends(get_current_user)):
    """获取当前登录用户信息（含激活码）"""
    return success(UserResponse.model_validate(current_user).model_dump())


@router.post("/verify-code", response_model=dict)
async def verify_code(
    x_activation_code: Optional[str] = Header(default=None, alias="X-Activation-Code"),
    db: Session = Depends(get_db),
):
    """手机端验证激活码是否有效"""
    if not x_activation_code:
        raise HTTPException(status_code=400, detail="缺少激活码")

    user = db.query(User).filter(
        User.activation_code == x_activation_code,
        User.is_active == True,
    ).first()

    if not user:
        raise HTTPException(status_code=401, detail="激活码无效")

    return success({"valid": True, "username": user.username}, "激活码有效")
