"""
鉴权依赖
- get_current_user : 管理端 JWT 验证 → User
- get_user_by_code : 手机端激活码验证 → User
"""
from fastapi import Depends, HTTPException, Header, status
from fastapi.security import HTTPBearer, HTTPAuthorizationCredentials
from sqlalchemy.orm import Session
from typing import Optional
from jose import JWTError, jwt
from database import get_db
from models.user import User
from config import settings

bearer_scheme = HTTPBearer(auto_error=False)


def _decode_token(token: str) -> Optional[int]:
    """解析 JWT，返回 user_id（整数），失败返回 None"""
    try:
        payload = jwt.decode(token, settings.JWT_SECRET, algorithms=[settings.JWT_ALGORITHM])
        sub = payload.get("sub")
        return int(sub) if sub is not None else None
    except (JWTError, ValueError, TypeError):
        return None


def get_current_user(
    credentials: Optional[HTTPAuthorizationCredentials] = Depends(bearer_scheme),
    db: Session = Depends(get_db),
) -> User:
    """
    管理端鉴权：从 Authorization: Bearer <token> 提取用户。
    未认证或 token 无效时返回 401。
    """
    if credentials is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="请先登录")

    user_id = _decode_token(credentials.credentials)
    if user_id is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Token 无效或已过期")

    user = db.query(User).filter(User.id == user_id, User.is_active == True).first()
    if user is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="用户不存在或已被禁用")

    return user


def get_user_by_code(
    x_activation_code: Optional[str] = Header(default=None, alias="X-Activation-Code"),
    db: Session = Depends(get_db),
) -> User:
    """
    手机端鉴权：从请求头 X-Activation-Code 提取用户。
    激活码无效时返回 401。
    """
    if not x_activation_code:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="缺少激活码")

    user = db.query(User).filter(
        User.activation_code == x_activation_code,
        User.is_active == True,
    ).first()

    if user is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="激活码无效或已过期")

    return user
