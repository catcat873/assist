"""
意向关键词 API
"""
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional
from database import get_db
from models.intent_keyword import IntentKeyword
from models.user import User
from schemas.intent_keyword import IntentKeywordCreate, IntentKeywordUpdate, IntentKeywordResponse
from dependencies import get_current_user
from utils.response import success

router = APIRouter(prefix="/keywords/intent", tags=["意向关键词"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def list_intent_keywords(
    category: Optional[str] = None,
    enabled: Optional[bool] = None,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    query = db.query(IntentKeyword).filter(IntentKeyword.user_id == current_user.id)
    if category:
        query = query.filter(IntentKeyword.category == category)
    if enabled is not None:
        query = query.filter(IntentKeyword.enabled == enabled)
    items = query.order_by(IntentKeyword.score.desc()).all()
    return success({"items": [IntentKeywordResponse.from_orm(item).dict() for item in items]})


@router.post("", response_model=dict)
@router.post("/", response_model=dict)
async def create_intent_keyword(
    keyword: IntentKeywordCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_keyword = IntentKeyword(**keyword.dict(), user_id=current_user.id)
    db.add(db_keyword)
    db.commit()
    db.refresh(db_keyword)
    return success(IntentKeywordResponse.from_orm(db_keyword).dict(), "创建成功")


@router.put("/{keyword_id}", response_model=dict)
async def update_intent_keyword(
    keyword_id: int,
    keyword: IntentKeywordUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_keyword = db.query(IntentKeyword).filter(
        IntentKeyword.id == keyword_id, IntentKeyword.user_id == current_user.id
    ).first()
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    for field, value in keyword.dict(exclude_unset=True).items():
        setattr(db_keyword, field, value)
    db.commit()
    db.refresh(db_keyword)
    return success(IntentKeywordResponse.from_orm(db_keyword).dict(), "更新成功")


@router.delete("/{keyword_id}", response_model=dict)
async def delete_intent_keyword(
    keyword_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_keyword = db.query(IntentKeyword).filter(
        IntentKeyword.id == keyword_id, IntentKeyword.user_id == current_user.id
    ).first()
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    db.delete(db_keyword)
    db.commit()
    return success(None, "删除成功")
