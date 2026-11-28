from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.config import settings

# Development-only bearer authentication guard.
# Not intended as production security; CampusFlow production roles live in Firebase Auth + Firestore.
_bearer_scheme = HTTPBearer(auto_error=False)


def require_erp_token(
    credentials: HTTPAuthorizationCredentials | None = Depends(_bearer_scheme),
) -> str:
    if credentials is None or credentials.scheme.lower() != "bearer":
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Missing or malformed Authorization Bearer token.",
            headers={"WWW-Authenticate": "Bearer"},
        )
    if credentials.credentials != settings.bearer_token:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid mock ERP bearer token.",
            headers={"WWW-Authenticate": "Bearer"},
        )
    return credentials.credentials
