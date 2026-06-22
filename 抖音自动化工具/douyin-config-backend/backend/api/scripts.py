"""
话术模板 API
"""
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional
from database import get_db
from models.script import ScriptTemplate
from schemas.script import ScriptCreate, ScriptUpdate, ScriptResponse
from utils.response import success

router = APIRouter(prefix="/scripts", tags=["话术模板"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def list_scripts(
    category: Optional[str] = None,
    enabled: Optional[bool] = None,
    db: Session = Depends(get_db)
):
    """获取话术列表"""
    query = db.query(ScriptTemplate)
    
    if category:
        query = query.filter(ScriptTemplate.category == category)
    if enabled is not None:
        query = query.filter(ScriptTemplate.enabled == enabled)
    
    items = query.order_by(ScriptTemplate.created_at.desc()).all()
    
    return success({
        "items": [ScriptResponse.from_orm(item).dict() for item in items]
    })


@router.post("", response_model=dict)
@router.post("/", response_model=dict)
async def create_script(
    script: ScriptCreate,
    db: Session = Depends(get_db)
):
    """创建话术"""
    db_script = ScriptTemplate(**script.dict())
    db.add(db_script)
    db.commit()
    db.refresh(db_script)
    
    return success(ScriptResponse.from_orm(db_script).dict(), "创建成功")


@router.put("/{script_id}", response_model=dict)
async def update_script(
    script_id: int,
    script: ScriptUpdate,
    db: Session = Depends(get_db)
):
    """更新话术"""
    db_script = db.query(ScriptTemplate).filter(ScriptTemplate.id == script_id).first()
    
    if not db_script:
        raise HTTPException(status_code=404, detail="话术不存在")
    
    update_data = script.dict(exclude_unset=True)
    for field, value in update_data.items():
        setattr(db_script, field, value)
    
    db.commit()
    db.refresh(db_script)
    
    return success(ScriptResponse.from_orm(db_script).dict(), "更新成功")


@router.delete("/{script_id}", response_model=dict)
async def delete_script(
    script_id: int,
    db: Session = Depends(get_db)
):
    """删除话术"""
    db_script = db.query(ScriptTemplate).filter(ScriptTemplate.id == script_id).first()
    
    if not db_script:
        raise HTTPException(status_code=404, detail="话术不存在")
    
    db.delete(db_script)
    db.commit()
    
    return success(None, "删除成功")
