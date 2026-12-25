import json
import math
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import numpy as np
import pandas as pd
import shap
import xgboost as xgb
from sklearn.metrics import mean_absolute_error, mean_squared_error, r2_score

DISCLAIMER = "Estimation a l'echelle nationale, pas une mesure propre a la parcelle."
LIMITATIONS = [
    "Le modele est entraine sur des rendements nationaux FAOSTAT, pas sur des rendements parcellaires.",
    "Le rendement national y1 peut ne pas etre encore publie a la date de prevision.",
    "La correction Maroc (recolte == annee_fao) n'est pas confirmee par l'API FAOSTAT QCL (inaccessible).",
    "NDVI, jours_froids, jours_30, jours_35 et annee_fao sont exclus des features.",
]
NUMERIC_FEATURES = [
    "t2m_mean",
    "t2m_max_mean",
    "t2m_min_mean",
    "pluie_total_mm",
    "rh2m_mean",
    "rayonnement_mean",
    "y1_kg_ha",
    "y2_kg_ha",
    "horizon_months",
]


def _compute_group_metrics(
    y_true: np.ndarray,
    y_pred: np.ndarray,
    y_base: np.ndarray,
    q90: float,
) -> Dict[str, Any]:
    lower = np.maximum(0.0, y_pred - q90)
    upper = y_pred + q90
    cov = float(np.mean((y_true >= lower) & (y_true <= upper)))
    r2_val = float(r2_score(y_true, y_pred)) if len(y_true) >= 2 and np.var(y_true) > 0 else None
    base_r2_val = float(r2_score(y_true, y_base)) if len(y_true) >= 2 and np.var(y_true) > 0 else None
    return {
        "n": int(len(y_true)),
        "mae": round(float(mean_absolute_error(y_true, y_pred)), 3),
        "rmse": round(float(math.sqrt(mean_squared_error(y_true, y_pred))), 3),
        "r2": round(r2_val, 4) if r2_val is not None else None,
        "baselineY1Mae": round(float(mean_absolute_error(y_true, y_base)), 3),
        "baselineY1Rmse": round(float(math.sqrt(mean_squared_error(y_true, y_base))), 3),
        "baselineY1R2": round(base_r2_val, 4) if base_r2_val is not None else None,
        "actualCoverage90": round(cov, 4),
    }


def _conformal_quantile_90(y_true: np.ndarray, y_pred: np.ndarray) -> float:
    residuals = np.abs(y_true - y_pred)
    n = len(residuals)
    if n == 0:
        raise ValueError("Ensemble de calibration vide pour Split Conformal 90 %")
    k = min(n, int(math.ceil((n + 1) * 0.90)))
    return float(np.sort(residuals)[k - 1])


class YieldModelService:
    def __init__(self, model_dir: str):
        self.model_dir = Path(model_dir)
        self.model_path = self.model_dir / "xgb_model.json"
        self.meta_path = self.model_dir / "model_meta.json"
        self.model: Optional[xgb.Booster] = None
        self.meta: Optional[Dict[str, Any]] = None
        self.explainer: Optional[shap.TreeExplainer] = None
        self.load_if_exists()

    def load_if_exists(self) -> None:
        if self.model_path.exists() and self.meta_path.exists():
            booster = xgb.Booster()
            booster.load_model(str(self.model_path))
            meta = json.loads(self.meta_path.read_text(encoding="utf-8"))
            self.model = booster
            self.meta = meta
            self.explainer = shap.TreeExplainer(booster)

    @property
    def is_loaded(self) -> bool:
        return self.model is not None and self.meta is not None

    @property
    def model_version(self) -> Optional[str]:
        return self.meta.get("modelVersion") if self.meta else None

    def _build_design_matrix(
        self, df: pd.DataFrame, feature_columns: Optional[List[str]] = None
    ) -> Tuple[pd.DataFrame, List[str]]:
        work = df.copy()
        for col in NUMERIC_FEATURES:
            work[col] = pd.to_numeric(work[col], errors="coerce")
        dummies = pd.get_dummies(work["pays"].astype(str), prefix="pays", dtype=float)
        X = pd.concat([work[NUMERIC_FEATURES], dummies], axis=1)
        if feature_columns is None:
            cols = sorted(list(X.columns))
            return X[cols], cols
        for col in feature_columns:
            if col not in X.columns:
                X[col] = 0.0
        return X[feature_columns], feature_columns

    def train(
        self,
        records: List[Dict[str, Any]],
        train_end_year: int = 2012,
        cal_end_year: int = 2017,
        min_rows: int = 50,
    ) -> Dict[str, Any]:
        if len(records) < min_rows:
            raise ValueError(
                f"Volume minimal insuffisant: {len(records)} lignes recues (minimum requis: {min_rows})"
            )

        df = pd.DataFrame(records)
        required = NUMERIC_FEATURES + ["pays", "campaign_year", "yield_kg_ha"]
        missing = [c for c in required if c not in df.columns]
        if missing:
            raise ValueError(f"Colonnes manquantes dans training-dataset: {missing}")

        df = df.dropna(subset=required).copy()
        df["campaign_year"] = df["campaign_year"].astype(int)
        df["yield_kg_ha"] = df["yield_kg_ha"].astype(float)
        df = df[df["yield_kg_ha"] > 0].copy()
        if len(df) < min_rows:
            raise ValueError(
                f"Volume minimal insuffisant apres nettoyage: {len(df)} lignes valides (minimum requis: {min_rows})"
            )

        # Decoupage temporel strict par annee (campaign_year), sans melange aleatoire
        train_df = df[df["campaign_year"] <= train_end_year].copy()
        cal_df = df[(df["campaign_year"] > train_end_year) & (df["campaign_year"] <= cal_end_year)].copy()
        test_df = df[df["campaign_year"] > cal_end_year].copy()

        if len(train_df) < 20 or len(cal_df) < 10 or len(test_df) < 5:
            raise ValueError(
                f"Decoupage temporel insuffisant (train={len(train_df)}, cal={len(cal_df)}, test={len(test_df)})"
            )

        X_train, feature_columns = self._build_design_matrix(train_df)
        y_train = train_df["yield_kg_ha"].to_numpy()
        X_cal, _ = self._build_design_matrix(cal_df, feature_columns)
        y_cal = cal_df["yield_kg_ha"].to_numpy()
        X_test, _ = self._build_design_matrix(test_df, feature_columns)
        y_test = test_df["yield_kg_ha"].to_numpy()
        y_test_base = test_df["y1_kg_ha"].to_numpy()

        model = xgb.XGBRegressor(
            n_estimators=200,
            max_depth=4,
            learning_rate=0.05,
            subsample=0.8,
            colsample_bytree=0.8,
            random_state=42,
        )
        model.fit(X_train, y_train)

        y_cal_pred = model.predict(X_cal)
        q90 = _conformal_quantile_90(y_cal, y_cal_pred)

        y_test_pred = np.maximum(0.0, model.predict(X_test))
        overall = _compute_group_metrics(y_test, y_test_pred, y_test_base, q90)

        by_horizon: Dict[str, Dict[str, Any]] = {}
        for h in sorted(test_df["horizon_months"].astype(int).unique()):
            mask = (test_df["horizon_months"].astype(int) == h).to_numpy()
            by_horizon[str(h)] = _compute_group_metrics(
                y_test[mask], y_test_pred[mask], y_test_base[mask], q90
            )

        by_country: Dict[str, Dict[str, Any]] = {}
        for pays in sorted(test_df["pays"].astype(str).unique()):
            mask = (test_df["pays"].astype(str) == pays).to_numpy()
            by_country[pays] = _compute_group_metrics(
                y_test[mask], y_test_pred[mask], y_test_base[mask], q90
            )

        version = "xgb-" + datetime.now(timezone.utc).strftime("%Y%m%d%H%M%S")
        meta: Dict[str, Any] = {
            "modelVersion": version,
            "scope": "NATIONALE",
            "disclaimer": DISCLAIMER,
            "limitations": LIMITATIONS,
            "samplesCount": int(len(df)),
            "splitSizes": {
                "train": int(len(train_df)),
                "calibration": int(len(cal_df)),
                "test": int(len(test_df)),
            },
            "splitYears": {
                "train": f"{int(train_df['campaign_year'].min())}-{int(train_df['campaign_year'].max())}",
                "calibration": f"{int(cal_df['campaign_year'].min())}-{int(cal_df['campaign_year'].max())}",
                "test": f"{int(test_df['campaign_year'].min())}-{int(test_df['campaign_year'].max())}",
            },
            "rmse": overall["rmse"],
            "mae": overall["mae"],
            "r2": overall["r2"],
            "baselineY1Rmse": overall["baselineY1Rmse"],
            "baselineY1Mae": overall["baselineY1Mae"],
            "baselineY1R2": overall["baselineY1R2"],
            "conformalQ90": round(q90, 3),
            "actualCoverage90": overall["actualCoverage90"],
            "byHorizon": by_horizon,
            "byCountry": by_country,
            "featureColumns": feature_columns,
        }

        booster = model.get_booster()
        self.model_dir.mkdir(parents=True, exist_ok=True)
        booster.save_model(str(self.model_path))
        self.meta_path.write_text(json.dumps(meta, indent=2), encoding="utf-8")

        self.model = booster
        self.meta = meta
        self.explainer = shap.TreeExplainer(booster)
        return meta

    def predict(self, features: Dict[str, Any]) -> Dict[str, Any]:
        if not self.is_loaded:
            raise RuntimeError("Aucun modele XGBoost charge")
        assert self.model is not None and self.meta is not None and self.explainer is not None

        df = pd.DataFrame([features])
        feature_columns: List[str] = self.meta["featureColumns"]
        X, _ = self._build_design_matrix(df, feature_columns)

        dmatrix = xgb.DMatrix(X)
        pred = max(0.0, float(self.model.predict(dmatrix)[0]))
        q90 = float(self.meta["conformalQ90"])
        lower = max(0.0, pred - q90)
        upper = pred + q90

        shap_vals = self.explainer.shap_values(X)[0]
        shap_dict: Dict[str, float] = {}
        for col, val in zip(feature_columns, shap_vals):
            if abs(float(val)) > 0.01:
                shap_dict[col] = round(float(val), 3)

        return {
            "predictedYieldKgHa": round(pred, 3),
            "lowerBound90": round(lower, 3),
            "upperBound90": round(upper, 3),
            "shapValues": shap_dict,
            "modelVersion": self.meta["modelVersion"],
        }
