from contextlib import asynccontextmanager
from typing import Any, Dict

import httpx
from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware

from app.auth import require_roles, verify_token
from app.config import settings
from app.consumer import ForecastConsumer
from app.ml_pipeline import YieldModelService
from app.schemas import HealthResponse, TrainResponse

model_service = YieldModelService(settings.MODEL_DIR)
consumer: ForecastConsumer | None = None


@asynccontextmanager
async def lifespan(app: FastAPI):
    global consumer
    if settings.ENABLE_CONSUMER:
        consumer = ForecastConsumer(model_service)
        consumer.start()
    yield
    if consumer:
        consumer.stop()


app = FastAPI(
    title="OliveSmart Yield ML Worker",
    description="Worker FastAPI XGBoost + Split Conformal 90 % + SHAP (estimation a l'echelle nationale).",
    version="0.1.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:3000"],
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type"],
)


@app.get("/health", response_model=HealthResponse)
def health() -> HealthResponse:
    return HealthResponse(
        status="ok",
        modelLoaded=model_service.is_loaded,
        modelVersion=model_service.model_version,
    )


@app.post("/ml/train", response_model=TrainResponse)
def train_model(
    payload: Dict[str, Any] = Depends(require_roles(["DATA_SCIENTIST", "ADMIN"])),
) -> Dict[str, Any]:
    raw_token = payload["_raw_token"]
    try:
        resp = httpx.get(
            settings.DATA_FEATURE_URL,
            headers={"Authorization": f"Bearer {raw_token}"},
            timeout=30.0,
        )
        if resp.status_code != 200:
            raise HTTPException(
                status_code=status.HTTP_502_BAD_GATEWAY,
                detail=f"Impossible de recuperer le dataset d'entrainement: HTTP {resp.status_code}",
            )
        records = resp.json()
    except httpx.HTTPError as exc:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail=f"Erreur appel data-feature-service: {exc}",
        ) from exc

    try:
        return model_service.train(
            records=records,
            train_end_year=settings.TRAIN_END_YEAR,
            cal_end_year=settings.CAL_END_YEAR,
            min_rows=settings.MIN_TRAINING_ROWS,
        )
    except ValueError as exc:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
            detail=str(exc),
        ) from exc


@app.get("/ml/metrics", response_model=TrainResponse)
def get_metrics(
    _payload: Dict[str, Any] = Depends(verify_token),
) -> Dict[str, Any]:
    if not model_service.is_loaded or model_service.meta is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Aucun modele entraine disponible",
        )
    return model_service.meta
