from contextlib import asynccontextmanager

from fastapi import FastAPI, HTTPException, Request
from fastapi.responses import JSONResponse

from app.config import settings
from app.database import Base, SessionLocal, engine
from app.routers.erp import router as erp_router
from app.seed import seed_if_empty


@asynccontextmanager
async def lifespan(_: FastAPI):
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        seed_if_empty(db)
    finally:
        db.close()
    yield


app = FastAPI(
    title=settings.app_title,
    version=settings.app_version,
    description=(
        "Mock University ERP API for K. R. MANGALAM UNIVERSITY used for CampusFlow external "
        "academic integration testing. Protected by development-only bearer token auth."
    ),
    lifespan=lifespan,
)


@app.exception_handler(HTTPException)
async def http_exception_handler(_: Request, exc: HTTPException):
    return JSONResponse(
        status_code=exc.status_code,
        content={
            "error": True,
            "status_code": exc.status_code,
            "detail": exc.detail,
        },
        headers=exc.headers,
    )


@app.get("/health", tags=["Health"])
def health_check():
    return {
        "status": "ok",
        "service": settings.source_system,
        "university_id": settings.university_id,
        "university_name": settings.university_name,
    }


app.include_router(erp_router)
