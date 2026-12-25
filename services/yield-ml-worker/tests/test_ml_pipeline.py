"""Tests unitaires du pipeline XGBoost + Split Conformal 90 % + SHAP.

Donnees utilisees : [SYNTHETIC_TEST_DATA]
"""

import tempfile
import pytest

from app.ml_pipeline import YieldModelService


def _make_synthetic_records(years=range(2000, 2022), countries=("Morocco", "Spain"), horizons=(6, 3, 1)):
    # [SYNTHETIC_TEST_DATA]
    records = []
    for pays in countries:
        base = 1200.0 if pays == "Morocco" else 2200.0
        for year in years:
            for h in horizons:
                y1 = base + (year - 2000) * 15.0
                y2 = base + max(0, year - 2001) * 15.0
                pluie = 300.0 + (year % 5) * 40.0 + (10 - h) * 10.0
                target = y1 + (pluie - 350.0) * 1.2
                records.append(
                    {
                        "pays": pays,
                        "campaign_year": year,
                        "horizon_months": h,
                        "months_count": 12 - h,
                        "t2m_mean": 17.0,
                        "t2m_max_mean": 23.0,
                        "t2m_min_mean": 11.0,
                        "pluie_total_mm": pluie,
                        "rh2m_mean": 65.0,
                        "rayonnement_mean": 18.0,
                        "y1_kg_ha": y1,
                        "y2_kg_ha": y2,
                        "yield_kg_ha": target,
                    }
                )
    return records


def test_train_rejects_under_min_rows():
    with tempfile.TemporaryDirectory() as tmp:
        svc = YieldModelService(tmp)
        few = _make_synthetic_records(years=range(2010, 2013))  # 18 lignes < 50
        with pytest.raises(ValueError, match="Volume minimal insuffisant"):
            svc.train(few, min_rows=50)


def test_train_and_predict_conformal_and_shap():
    with tempfile.TemporaryDirectory() as tmp:
        svc = YieldModelService(tmp)
        records = _make_synthetic_records()
        meta = svc.train(records, train_end_year=2012, cal_end_year=2017, min_rows=50)

        assert meta["scope"] == "NATIONALE"
        assert "splitSizes" in meta
        assert meta["splitSizes"]["train"] > 0
        assert meta["splitSizes"]["calibration"] > 0
        assert meta["splitSizes"]["test"] > 0
        assert "6" in meta["byHorizon"] and "3" in meta["byHorizon"] and "1" in meta["byHorizon"]
        assert "Morocco" in meta["byCountry"] and "Spain" in meta["byCountry"]
        assert 0.0 <= meta["actualCoverage90"] <= 1.0
        assert "y1" in " ".join(meta["limitations"]).lower()

        pred = svc.predict(records[-1])
        assert pred["lowerBound90"] <= pred["predictedYieldKgHa"] <= pred["upperBound90"]
        assert isinstance(pred["shapValues"], dict)
        assert pred["modelVersion"] == meta["modelVersion"]

        # Rechargement depuis disque
        reloaded = YieldModelService(tmp)
        assert reloaded.is_loaded
        assert reloaded.model_version == meta["modelVersion"]
