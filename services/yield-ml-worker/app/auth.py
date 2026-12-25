from pathlib import Path
from typing import Any, Dict, List

import jwt
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.config import settings

bearer_scheme = HTTPBearer(auto_error=False)


def _load_public_key() -> str:
    path = Path(settings.JWT_PUBLIC_KEY_PATH)
    if not path.exists():
        raise RuntimeError(f"Cle publique RSA introuvable: {path}")
    return path.read_text(encoding="utf-8")


def verify_token(
    credentials: HTTPAuthorizationCredentials = Depends(bearer_scheme),
) -> Dict[str, Any]:
    if credentials is None or credentials.scheme.lower() != "bearer":
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Authentification requise",
        )
    token = credentials.credentials
    try:
        public_key = _load_public_key()
        payload = jwt.decode(token, public_key, algorithms=["RS256"])
        payload["_raw_token"] = token
        return payload
    except jwt.PyJWTError as exc:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail=f"Token JWT RS256 invalide: {exc}",
        ) from exc


def require_roles(allowed_roles: List[str]):
    def checker(payload: Dict[str, Any] = Depends(verify_token)) -> Dict[str, Any]:
        role = payload.get("role")
        if role not in allowed_roles:
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="Droits insuffisants pour cette operation",
            )
        return payload

    return checker
