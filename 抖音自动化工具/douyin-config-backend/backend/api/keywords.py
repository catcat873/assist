"""
搜索关键词 API
"""
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from typing import Optional, List
from database import get_db
from models.keyword import SearchKeyword
from schemas.keyword import KeywordCreate, KeywordUpdate, KeywordResponse
from utils.response import success, error

router = APIRouter(prefix="/keywords/search", tags=["搜索关键词"])


@router.get("", response_model=dict)
@router.get("/", response_model=dict)
async def list_keywords(
    enabled: Optional[bool] = None,
    page: int = 1,
    size: int = 20,
    db: Session = Depends(get_db)
):
    """获取关键词列表"""
    query = db.query(SearchKeyword)
    
    # 筛选
    if enabled is not None:
        query = query.filter(SearchKeyword.enabled == enabled)
    
    # 排序
    query = query.order_by(SearchKeyword.priority.desc(), SearchKeyword.created_at.desc())
    
    # 分页
    total = query.count()
    items = query.offset((page - 1) * size).limit(size).all()
    
    return success({
        "total": total,
        "page": page,
        "size": size,
        "items": [KeywordResponse.from_orm(item).dict() for item in items]
    })


@router.post("", response_model=dict)
@router.post("/", response_model=dict)
async def create_keyword(
    keyword: KeywordCreate,
    db: Session = Depends(get_db)
):
    """创建关键词"""
    db_keyword = SearchKeyword(**keyword.dict())
    db.add(db_keyword)
    db.commit()
    db.refresh(db_keyword)
    
    return success(KeywordResponse.from_orm(db_keyword).dict(), "创建成功")


@router.put("/{keyword_id}", response_model=dict)
async def update_keyword(
    keyword_id: int,
    keyword: KeywordUpdate,
    db: Session = Depends(get_db)
):
    """更新关键词"""
    db_keyword = db.query(SearchKeyword).filter(SearchKeyword.id == keyword_id).first()
    
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    
    # 更新字段
    update_data = keyword.dict(exclude_unset=True)
    for field, value in update_data.items():
        setattr(db_keyword, field, value)
    
    db.commit()
    db.refresh(db_keyword)
    
    return success(KeywordResponse.from_orm(db_keyword).dict(), "更新成功")


@router.delete("/{keyword_id}", response_model=dict)
async def delete_keyword(
    keyword_id: int,
    db: Session = Depends(get_db)
):
    """删除关键词"""
    db_keyword = db.query(SearchKeyword).filter(SearchKeyword.id == keyword_id).first()
    
    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")
    
    db.delete(db_keyword)
    db.commit()
    
    return success(None, "删除成功")


@router.post("/{keyword_id}/use", response_model=dict)
async def mark_keyword_used(
    keyword_id: int,
    db: Session = Depends(get_db)
):
    """记录关键词使用次数 +1"""
    db_keyword = db.query(SearchKeyword).filter(SearchKeyword.id == keyword_id).first()

    if not db_keyword:
        raise HTTPException(status_code=404, detail="关键词不存在")

    db_keyword.usage_count = (db_keyword.usage_count or 0) + 1
    db.commit()
    db.refresh(db_keyword)

    return success(
        {
            "id": db_keyword.id,
            "keyword": db_keyword.keyword,
            "usage_count": db_keyword.usage_count
        },
        "记录成功"
    )
