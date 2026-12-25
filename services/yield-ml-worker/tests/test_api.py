"""Tests API FastAPI (auth JWT RS256, RBAC, 422 volume minimal).

Donnees utilisees : [SYNTHETIC_TEST_DATA]
"""

import time
from unittest.mock import MagicMock, patch

import jwt
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from app import main as app_main
from app.config import settings
from tests.test_ml_pipeline import _make_synthetic_records


def _generate_rsa_pair():
    priv = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    priv_pem = priv.private_bytes(
        serialization.Encoding.PEM,
        serialization.PrivateFormat.PKCS8,
        serialization.NoEncryption(),
    ).decode("utf-8")
    pub_pem = priv.public_key().public_bytes(
        serialization.Encoding.PEM,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    ).decode("utf-8")
    return priv_pem, pub_pem


def _sign(priv_pem: str, role: str) -> str:
    now = int(time.time())
    payload = {
        "sub": "00000000-0000-0000-0000-000000000001",
        "username": "testuser",
        "role": role,
        "parcel_ids": ["*"],
        "iat": now,
        "exp": now + 3600,
    }
    return jwt.encode(payload, priv_pem, algorithm="RS256")


def test_health_is_public(tmp_path):
    settings.ENABLE_CONSUMER = False
    with TestClient(app_main.app) as client:
        r = client.get("/health")
        assert r.status_code == 200
        assert r.json()["status"] == "ok"


def test_metrics_requires_jwt(tmp_path):
    priv_pem, pub_pem = _generate_rsa_pair()
    pub_file = tmp_path / "public.pem"
    pub_file.write_text(pub_pem, encoding="utf-8")
    settings.JWT_PUBLIC_KEY_PATH = str(pub_file)
    settings.ENABLE_CONSUMER = False

    with TestClient(app_main.app) as client:
        r = client.get("/ml/metrics")
        assert r.status_code == 401


def test_train_rbac_and_422_and_200(tmp_path):
    priv_pem, pub_pem = _generate_rsa_pair()
    pub_file = tmp_path / "public.pem"
    pub_file.write_text(pub_pem, encoding="utf-8")
    settings.JWT_PUBLIC_KEY_PATH = str(pub_file)
    settings.ENABLE_CONSUMER = False

    old_service = app_main.model_service
    from app.ml_pipeline import YieldModelService

    app_main.model_service = YieldModelService(str(tmp_path / "models"))
    try:
        farmer_tok = _sign(priv_pem, "AGRICULTEUR")
        ds_tok = _sign(priv_pem, "DATA_SCIENTIST")

        with TestClient(app_main.app) as client:
            # 403 pour AGRICULTEUR
            r_forbidden = client.post(
                "/ml/train", headers={"Authorization": f"Bearer {farmer_tok}"}
            )
            assert r_forbidden.status_code == 403

            # 422 si < 50 lignes
            mock_resp_small = MagicMock()
            mock_resp_small.status_code = 200
            mock_resp_small.json.return_value = _make_synthetic_records(years=range(2010, 2012))
            with patch("app.main.httpx.get", return_value=mock_resp_small):
                r_422 = client.post(
                    "/ml/train", headers={"Authorization": f"Bearer {ds_tok}"}
                )
                assert r_422.status_code == 422

            # 200 avec jeu synthetique suffisant
            mock_resp_ok = MagicMock()
            mock_resp_ok.status_code = 200
            mock_resp_ok.json.return_value = _make_synthetic_records()
            with patch("app.main.httpx.get", return_value=mock_resp_ok):
                r_200 = client.post(
                    "/ml/train", headers={"Authorization": f"Bearer {ds_tok}"}
                )
                assert r_200.status_code == 200
                body = r_200.json()
                assert body["scope"] == "NATIONALE"
                assert "byHorizon" in body and "byCountry" in body

            # GET /ml/metrics accessible avec JWT valide
            r_metrics = client.get(
                "/ml/metrics", headers={"Authorization": f"Bearer {farmer_tok}"}
            )
            assert r_metrics.status_code == 200
            assert r_metrics.json()["modelVersion"] == body["modelVersion"]
    finally:
        app_main.model_service = old_service
