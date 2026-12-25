from typing import Any, Dict, List, Optional

from pydantic import BaseModel


class HealthResponse(BaseModel):
    status: str
    modelLoaded: bool
    modelVersion: Optional[str] = None


class GroupMetrics(BaseModel):
    n: int
    mae: float
    rmse: float
    r2: Optional[float]
    baselineY1Mae: float
    baselineY1Rmse: float
    baselineY1R2: Optional[float]
    actualCoverage90: float


class TrainResponse(BaseModel):
    modelVersion: str
    scope: str
    disclaimer: str
    limitations: List[str]
    samplesCount: int
    splitSizes: Dict[str, int]
    splitYears: Dict[str, str]
    rmse: float
    mae: float
    r2: Optional[float]
    baselineY1Rmse: float
    baselineY1Mae: float
    baselineY1R2: Optional[float]
    conformalQ90: float
    actualCoverage90: float
    byHorizon: Dict[str, GroupMetrics]
    byCountry: Dict[str, GroupMetrics]
    featureColumns: List[str]
    rawMetrics: Optional[Dict[str, Any]] = None
