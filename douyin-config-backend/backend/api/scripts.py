"""
话术模板 API
"""
from fastapi import APIRouter, Depends, HTTPException, Header
from sqlalchemy.orm import Session
from typing import Optional
from database import get_db
from models.script import ScriptTemplate
from models.user import User
from schemas.script import ScriptCreate, ScriptUpdate, ScriptResponse
from dependencies import get_current_user, get_user_by_code
from utils.response import success

router = APIRouter(prefix="/scripts", tags=["话术模板"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def list_scripts(
    category: Optional[str] = None,
    enabled: Optional[bool] = None,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    query = db.query(ScriptTemplate).filter(ScriptTemplate.user_id == current_user.id)
    if category:
        query = query.filter(ScriptTemplate.category == category)
    if enabled is not None:
        query = query.filter(ScriptTemplate.enabled == enabled)
    items = query.order_by(ScriptTemplate.created_at.desc()).all()
    return success({"items": [ScriptResponse.from_orm(item).dict() for item in items]})


@router.post("", response_model=dict)
@router.post("/", response_model=dict)
async def create_script(
    script: ScriptCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_script = ScriptTemplate(**script.dict(), user_id=current_user.id)
    db.add(db_script)
    db.commit()
    db.refresh(db_script)
    return success(ScriptResponse.from_orm(db_script).dict(), "创建成功")


@router.put("/{script_id}", response_model=dict)
async def update_script(
    script_id: int,
    script: ScriptUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_script = db.query(ScriptTemplate).filter(
        ScriptTemplate.id == script_id, ScriptTemplate.user_id == current_user.id
    ).first()
    if not db_script:
        raise HTTPException(status_code=404, detail="话术不存在")
    for field, value in script.dict(exclude_unset=True).items():
        setattr(db_script, field, value)
    db.commit()
    db.refresh(db_script)
    return success(ScriptResponse.from_orm(db_script).dict(), "更新成功")


@router.delete("/{script_id}", response_model=dict)
async def delete_script(
    script_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_script = db.query(ScriptTemplate).filter(
        ScriptTemplate.id == script_id, ScriptTemplate.user_id == current_user.id
    ).first()
    if not db_script:
        raise HTTPException(status_code=404, detail="话术不存在")
    db.delete(db_script)
    db.commit()
    return success(None, "删除成功")


@router.post("/{script_id}/use", response_model=dict)
async def mark_script_used(
    script_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_user_by_code),
):
    """手机端调用：记录话术使用次数 +1（激活码鉴权）"""
    db_script = db.query(ScriptTemplate).filter(
        ScriptTemplate.id == script_id, ScriptTemplate.user_id == current_user.id
    ).first()
    if not db_script:
        raise HTTPException(status_code=404, detail="话术不存在")
    db_script.usage_count = (db_script.usage_count or 0) + 1
    db.commit()
    return success({"usage_count": db_script.usage_count}, "使用次数已更新")
