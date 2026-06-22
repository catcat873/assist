"""
意向关键词 API
"""
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional
from database import get_db
from models.intent_keyword import IntentKeyword
from schemas.intent_keyword import IntentKeywordCreate, IntentKeywordUpdate, IntentKeywordResponse
from utils.response import success

router = APIRouter(prefix="/keywords/intent", tags=["意向关键词"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def list_intent_keywords(
    category: Optional[str] = None,
    enabled: Optional[bool] = None,
    db: Session = Depends(get_db)
):
    """获取意向关键词列表"""
    query = db.query(IntentKeyword)
    
    if category:
        query = query.filter(IntentKeyword.category == category)
    if enabled is not None:
        query = query.filter(IntentKeyword.enabled == enabled)
    
    items = query.order_by(IntentKeyword.score.desc()).all()
    
    return success({
        "items": [IntentKeywordResponse.from_orm(item).dict() for item in items]
    })


@router.post("", response_model=dict)
@router.post("/", response_model=dict)
async def create_intent_keyword(
    keyword: IntentKeywordCreate,
    db: Session = Depends(get_db)
):
    """创建意向关键词"""
    db_keyword = IntentKeyword(**keyword.dict())
    db.add(db_keyword)
    db.commit()
    db.refresh(db_keyword)
    
    return success(IntentKeywordResponse.from_orm(db_keyword).dict(), "创建成功")


@router.put("/{keyword_id}", response_model=dict)
async def update_intent_keyword(
    keyword_id: int,
    keyword: IntentKeywordUpdate,
    db: Session = Depends(get_db)
):
    """更新意向关键词"""
    db_keyword = db.query(IntentKeyword).filter(IntentKeyword.id == keyword_id).first()
    
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    
    update_data = keyword.dict(exclude_unset=True)
    for field, value in update_data.items():
        setattr(db_keyword, field, value)
    
    db.commit()
    db.refresh(db_keyword)
    
    return success(IntentKeywordResponse.from_orm(db_keyword).dict(), "更新成功")


@router.delete("/{keyword_id}", response_model=dict)
async def delete_intent_keyword(
    keyword_id: int,
    db: Session = Depends(get_db)
):
    """删除意向关键词"""
    db_keyword = db.query(IntentKeyword).filter(IntentKeyword.id == keyword_id).first()
    
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    
    db.delete(db_keyword)
    db.commit()
    
    return success(None, "删除成功")
