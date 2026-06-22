"""
搜索关键词 API
"""
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional
from database import get_db
from models.keyword import SearchKeyword
from models.user import User
from schemas.keyword import KeywordCreate, KeywordUpdate, KeywordResponse
from dependencies import get_current_user, get_user_by_code
from utils.response import success, error

router = APIRouter(prefix="/keywords/search", tags=["搜索关键词"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def list_keywords(
    enabled: Optional[bool] = None,
    page: int = 1,
    size: int = 20,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    query = db.query(SearchKeyword).filter(SearchKeyword.user_id == current_user.id)
    if enabled is not None:
        query = query.filter(SearchKeyword.enabled == enabled)
    query = query.order_by(SearchKeyword.priority.desc(), SearchKeyword.created_at.desc())
    total = query.count()
    items = query.offset((page - 1) * size).limit(size).all()
    return success({"total": total, "page": page, "size": size,
                    "items": [KeywordResponse.from_orm(item).dict() for item in items]})


@router.post("", response_model=dict)
@router.post("/", response_model=dict)
async def create_keyword(
    keyword: KeywordCreate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_keyword = SearchKeyword(**keyword.dict(), user_id=current_user.id)
    db.add(db_keyword)
    db.commit()
    db.refresh(db_keyword)
    return success(KeywordResponse.from_orm(db_keyword).dict(), "创建成功")


@router.put("/{keyword_id}", response_model=dict)
async def update_keyword(
    keyword_id: int,
    keyword: KeywordUpdate,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_keyword = db.query(SearchKeyword).filter(
        SearchKeyword.id == keyword_id, SearchKeyword.user_id == current_user.id
    ).first()
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    for field, value in keyword.dict(exclude_unset=True).items():
        setattr(db_keyword, field, value)
    db.commit()
    db.refresh(db_keyword)
    return success(KeywordResponse.from_orm(db_keyword).dict(), "更新成功")


@router.delete("/{keyword_id}", response_model=dict)
async def delete_keyword(
    keyword_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
):
    db_keyword = db.query(SearchKeyword).filter(
        SearchKeyword.id == keyword_id, SearchKeyword.user_id == current_user.id
    ).first()
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    db.delete(db_keyword)
    db.commit()
    return success(None, "删除成功")


@router.post("/{keyword_id}/use", response_model=dict)
async def mark_keyword_used(
    keyword_id: int,
    db: Session = Depends(get_db),
    current_user: User = Depends(get_user_by_code),
):
    """手机端调用：记录关键词使用次数 +1（激活码鉴权）"""
    db_keyword = db.query(SearchKeyword).filter(
        SearchKeyword.id == keyword_id, SearchKeyword.user_id == current_user.id
    ).first()
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    db_keyword.usage_count = (db_keyword.usage_count or 0) + 1
    db.commit()
    return success({"id": db_keyword.id, "usage_count": db_keyword.usage_count}, "记录成功")
