# PLAN_EXECUTION.md — OliveSmart [OLV-5] (Édition Simplifiée)

> **RÈGLES IMPÉRATIVES POUR L'EXÉCUTANT**
> 1. **Suivre les étapes dans l'ordre**, une seule étape à la fois (ne jamais anticiper l'étape suivante).
> 2. **Ne pas ajouter de fonctionnalité** et **ne pas modifier un contrat** (schéma DB, API, DTO, événement, rôle) sans l'accord explicite de l'utilisateur.
> 3. **Ne passer à l'étape suivante que si tous les tests de l'étape courante passent réellement** (aucun test ignoré, aucun résultat simulé ou supposé).
> 4. **S'arrêter immédiatement et poser une question** à l'utilisateur en cas d'ambiguïté, de donnée manquante (ex. : schéma réel de `dataset10pays.csv`) ou de blocage technique.
> 5. **Ne jamais inventer de données ni de résultats** (aucun chiffre de rendement, aucune métrique ML, aucune sortie de commande fabriquée). Les jeux de données de test doivent être explicitement marqués `[SYNTHETIC_TEST_DATA]` et confinés aux répertoires de tests.

---

## Suivi d'avancement global

- [x] **Étape 1** — Socle d'infrastructure (Docker Compose, PostgreSQL/PostGIS, RabbitMQ, clés RS256, arborescence)
- [x] **Étape 2** — `farm-harvest-service` (Auth JWT RS256, exploitations, parcelles PostGIS, récoltes P1)
- [x] **Étape 3** — `data-feature-service` (Ingestion CSV `dataset10pays`, NASA POWER, FAOSTAT, features anti-fuite)
- [x] **Étape 4** — `yield-ml-worker` (FastAPI, XGBoost, Split Conformal 90 %, SHAP, RabbitMQ, JWT RS256)
- [x] **Étape 5** — `forecast-planning-service` (Prévisions P2 `202 Accepted`, scénarios P3, écarts et notifications)
- [x] **Étape 6** — `frontend` (Next.js 15, TypeScript, Tailwind CSS, Leaflet, intégration API)
- [ ] **Étape 7** — Test de bout en bout (Scénario complet P1 → P2 → P3, vérification sécurité et résilience)

---

## 1. Périmètre, choix techniques et arborescence

### 1.1 Périmètre retenu et écarts par rapport au cahier des charges (README)

Le projet implémente le cœur métier d'OliveSmart [OLV-5] en **français** avec **3 microservices Spring Boot**, **1 worker ML FastAPI**, **1 frontend Next.js**, **PostgreSQL/PostGIS** et **RabbitMQ**.

**Éléments du README explicitement exclus du périmètre (décision utilisateur — Option A) :**
- **Sécurité / Infra Spring Cloud** : Keycloak, Spring Cloud Gateway, Netflix Eureka, Spring Cloud Config Server, Redis (rate limiting) sont remplacés par une authentification **JWT RS256** portée par `farm-harvest-service` et vérifiée localement par chaque service.
- **Stockage & MLops & Observabilité** : MinIO, MLflow, Prometheus, Grafana, Zipkin, MailHog (pas d'envoi d'e-mail SMTP ; les alertes sont persistées en base et affichées dans l'UI), CI/CD GitHub Actions DevSecOps (CycloneDX, Trivy, Semgrep).
- **Sources de données externes exclues** : FAO WaPOR, Sentinel-2. Seules les sources **CSV local (`dataset10pays`) + NASA POWER + FAOSTAT** sont implémentées.
- **Modèles et protocoles ML exclus** : Optuna, CatBoost, PyTorch MLP, études d'ablation, comparaison multi-modèles et analyse de biais régional. Seul **XGBoost** est utilisé, accompagné d'un **intervalle conforme à 90 %** et des **valeurs SHAP**.

**Point d'attention / Données & alignement :**
- Le fichier source réel est **`data/raw/dataset_10pays.csv`** (3 960 lignes × 18 colonnes, 330 campagnes `(pays, recolte)` × 12 mois). Le CSV brut ne doit **jamais** être modifié.
- **Correction Maroc (non confirmée par API FAOSTAT QCL)** : `fenixservices.fao.org` a renvoyé un timeout puis HTTP `521` (via `POST /api/data/sync/faostat`) et `faostatservices.fao.org` un HTTP `401` lors de la vérification des rendements 1995–1997. La correction est appliquée dans le pipeline (sans modifier le CSV brut) : réalignement `recolte == annee_fao` (fenêtre climatique `nov(Y-1) → oct(Y)` associée à `annee_fao = Y`). Résultat : **329 campagnes alignées**, puis **309 campagnes valides** après exclusion des campagnes sans `y1` ou `y2` réels (9 pays × 31 `[1992–2022]` + Maroc × 30 `[1992–2021]`).
- **Limite importante sur `y1`** : le rendement national `y1` (campagne `N-1`) peut ne pas être encore publié officiellement par FAOSTAT à la date de prévision de la campagne `N` (en particulier à l'horizon `6m`, le 1er mai).
- **Avertissement obligatoire** : L'API, l'interface et le `README.md` doivent indiquer explicitement que la prévision issue de ce modèle est une **estimation à l'échelle nationale**, pas une mesure propre à la parcelle.

### 1.2 Stack et versions exactes

| Composant | Technologie & Version exacte |
|---|---|
| Langage Backend Java | **Java 21 (Eclipse Temurin JDK 21)**, **Maven 3.9.9** |
| Framework Backend Java | **Spring Boot 3.4.3** (`spring-boot-starter-web`, `data-jpa`, `security`, `amqp`, `validation`, `actuator`) |
| Base de données | **PostgreSQL 16.6 + PostGIS 3.4** (`postgis/postgis:16-3.4`) |
| Migrations SQL | **Flyway** (intégré Spring Boot) |
| Géospatial Java | **Hibernate Spatial** + **JTS Core 1.20.0** |
| JWT Java | **`jjwt 0.12.6`** avec signature **RS256** |
| Broker de messages | **RabbitMQ 3.13-management** (`rabbitmq:3.13-management`) |
| Langage & API Worker ML | **Python 3.11.11**, **FastAPI 0.115.6**, **Uvicorn 0.34.0**, **Pydantic 2.10.4** |
| ML & Explainabilité | **xgboost 2.1.3**, **scikit-learn 1.6.1**, **shap 0.46.0**, **pandas 2.2.3**, **numpy 2.0.2** |
| RabbitMQ & HTTP Python | **pika 1.3.2**, **httpx 0.28.1**, **PyJWT[crypto] 2.10.1** |
| Frontend | **Node.js 22 LTS**, **Next.js 15.1.6**, **React 19.0.0**, **TypeScript 5.7.3**, **Tailwind CSS 3.4.17**, **Leaflet 1.9.4**, **react-leaflet 5.0.0** |
| Tests | **JUnit 5 + Mockito + Testcontainers 1.20.4** (Java), **pytest 8.3.4** (Python), **Vitest 2.1.8 / Playwright 1.49.1** (Frontend / E2E) |
| Conteneurisation | **Docker Engine + Docker Compose v2** |

### 1.3 Arborescence cible du dépôt

```text
projet/
├── PLAN_EXECUTION.md
├── .env.example
├── .gitignore
├── docker-compose.yml
├── keys/                          # Clés RSA générées en local (non commitées sauf .gitkeep)
│   ├── private.pem                # Uniquement monté dans farm-harvest-service
│   └── public.pem                 # Monté dans tous les services
├── infra/
│   └── postgres/
│       └── init-databases.sql     # Crée farm_harvest_db, data_feature_db, forecast_planning_db + PostGIS
├── data/
│   └── raw/
│       └── dataset_10pays.csv     # CSV brut (ne jamais modifier, non commité)
├── services/
│   ├── farm-harvest-service/
│   │   ├── Dockerfile
│   │   ├── pom.xml
│   │   └── src/...
│   ├── data-feature-service/
│   │   ├── Dockerfile
│   │   ├── pom.xml
│   │   └── src/...
│   ├── forecast-planning-service/
│   │   ├── Dockerfile
│   │   ├── pom.xml
│   │   └── src/...
│   └── yield-ml-worker/
│       ├── Dockerfile
│       ├── requirements.txt
│       ├── app/
│       │   ├── main.py
│       │   ├── config.py
│       │   ├── auth.py
│       │   ├── ml_pipeline.py
│       │   ├── consumer.py
│       │   └── schemas.py
│       ├── models/                # Volume persistant pour xgb_model.json + model_meta.json
│       └── tests/
├── frontend/
│   ├── Dockerfile
│   ├── package.json
│   └── src/...
└── scripts/
    └── e2e_verify.ps1             # Script de vérification bout en bout P1 -> P2 -> P3
```

---

## 2. Contrats techniques

### 2.1 Contrats de sécurité (JWT RS256 & Droits par rôle)

- **Algorithme** : `RS256` (paire de clés RSA 2048 bits).
- **Émetteur** : `farm-harvest-service` signe le JWT avec `keys/private.pem`.
- **Vérificateurs** : `farm-harvest-service`, `data-feature-service`, `forecast-planning-service` et `yield-ml-worker` vérifient la signature avec `keys/public.pem`.
- **Structure des claims JWT** :
```json
{
  "sub": "550e8400-e29b-41d4-a716-446655440001",
  "username": "farmer1",
  "role": "AGRICULTEUR",
  "parcel_ids": [
    "550e8400-e29b-41d4-a716-446655440101",
    "550e8400-e29b-41d4-a716-446655440102"
  ],
  "iat": 1766680000,
  "exp": 1766766400
}
```
- **Règle d'accès parcelle** :
  - `AGRICULTEUR` : accès autorisé **uniquement** si `parcelId` ∈ `parcel_ids` du JWT (sinon `403 Forbidden`).
  - `AGRONOME`, `DATA_SCIENTIST`, `ADMIN` : `parcel_ids` vaut `["*"]` (accès à toutes les parcelles selon la matrice ci-dessous).

**Matrice des droits par rôle :**

| Action / Endpoint | `AGRICULTEUR` | `AGRONOME` | `DATA_SCIENTIST` | `ADMIN` |
|---|---|---|---|---|
| `POST /api/auth/login` | Public | Public | Public | Public |
| `POST /api/auth/register`, affecter parcelles | Non | Non | Non | Oui |
| `GET /api/farms`, `GET /api/parcels` | Ses parcelles | Toutes | Toutes | Toutes |
| `POST / PUT /api/farms`, `/api/parcels` | Non | Oui | Non | Oui |
| `POST /api/harvests` | Ses parcelles | Oui | Non | Oui |
| `PATCH /api/harvests/{id}/validate` | Non | Oui | Non | Oui |
| `POST /api/data/import-csv`, `sync/*` | Non | Non | Oui | Oui |
| `GET /api/data/training-dataset` | Non | Non | Oui (ou interne) | Oui |
| `POST /api/feature-sets` | Ses parcelles | Oui | Oui | Oui |
| `POST /api/yield-forecasts` | Ses parcelles | Oui | Oui | Oui |
| `GET /api/yield-forecasts*` | Ses parcelles | Toutes | Toutes | Toutes |
| `POST /api/plans/generate` | Non | Oui | Non | Oui |
| `GET /api/plans/{campaignYear}` | Ses parcelles | Toutes | Toutes | Toutes |
| `GET / PATCH /api/notifications*` | Ses parcelles (`parcel_ids`, vérifié aussi sur `PATCH`) | Toutes | Ses notifs | Toutes |
| `POST /ml/train` (FastAPI) | Non | Non | Oui | Oui |
| `GET /ml/metrics` (FastAPI) | Oui | Oui | Oui | Oui |

---

### 2.2 Schémas de bases de données (PostgreSQL 16 + PostGIS)

#### Base 1 : `farm_harvest_db` (`farm-harvest-service`)
- **`users`** : `id UUID PK`, `username VARCHAR(64) UNIQUE NOT NULL`, `password_hash VARCHAR(255) NOT NULL`, `email VARCHAR(120) UNIQUE NOT NULL`, `role VARCHAR(32) NOT NULL` (`AGRICULTEUR|AGRONOME|DATA_SCIENTIST|ADMIN`), `created_at TIMESTAMPTZ NOT NULL`.
- **`farms`** : `id UUID PK`, `name VARCHAR(120) NOT NULL`, `region VARCHAR(80) NOT NULL`, `owner_id UUID REFERENCES users(id)`, `created_at TIMESTAMPTZ NOT NULL`.
- **`parcels`** : `id UUID PK`, `farm_id UUID NOT NULL REFERENCES farms(id)`, `name VARCHAR(120) NOT NULL`, `variety VARCHAR(60) NOT NULL`, `irrigation_mode VARCHAR(30) NOT NULL` (`PLUVIAL|GOUTTE_A_GOUTTE|GRAVITAIRE`), `tree_count INTEGER NOT NULL CHECK (tree_count > 0)`, `area_ha DOUBLE PRECISION NOT NULL CHECK (area_ha > 0)`, `geometry GEOMETRY(Polygon, 4326) NOT NULL`, `centroid_lat DOUBLE PRECISION NOT NULL`, `centroid_lon DOUBLE PRECISION NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
- **`user_parcels`** : `user_id UUID REFERENCES users(id)`, `parcel_id UUID REFERENCES parcels(id)`, `PRIMARY KEY (user_id, parcel_id)`.
- **`harvest_records`** : `id UUID PK`, `parcel_id UUID NOT NULL REFERENCES parcels(id)`, `campaign_year INTEGER NOT NULL`, `harvest_date DATE NOT NULL`, `quantity_kg DOUBLE PRECISION NOT NULL CHECK (quantity_kg >= 0)`, `yield_kg_ha DOUBLE PRECISION NOT NULL`, `plausibility_status VARCHAR(20) NOT NULL` (`OK|AVERTISSEMENT|ANOMALIE`), `validation_status VARCHAR(20) NOT NULL` (`EN_ATTENTE|VALIDEE|REJETEE`), `validated_by UUID REFERENCES users(id)`, `validated_at TIMESTAMPTZ`, `comment TEXT`, `created_at TIMESTAMPTZ NOT NULL`.
  - *Règle plausibilité automatique (kg/ha)* : `< 200` ou `> 15000` ⇒ `ANOMALIE` ; `[200, 500[` ou `]10000, 15000]` ⇒ `AVERTISSEMENT` ; `[500, 10000]` ⇒ `OK`.

#### Base 2 : `data_feature_db` (`data-feature-service`)
- **`parcel_replicas`** (synchronisée via `parcel.created` / `parcel.updated`) : `parcel_id UUID PK`, `name VARCHAR(120)`, `region VARCHAR(80)`, `variety VARCHAR(60)`, `irrigation_mode VARCHAR(30)`, `tree_count INTEGER`, `area_ha DOUBLE PRECISION`, `centroid_lat DOUBLE PRECISION NOT NULL`, `centroid_lon DOUBLE PRECISION NOT NULL`, `updated_at TIMESTAMPTZ NOT NULL`.
- **`validated_harvest_history`** (synchronisée via `harvest.validated`) : `harvest_id UUID PK`, `parcel_id UUID NOT NULL`, `campaign_year INTEGER NOT NULL`, `harvest_date DATE NOT NULL`, `yield_kg_ha DOUBLE PRECISION NOT NULL`, `received_at TIMESTAMPTZ NOT NULL`.
- **`data_ingestion_jobs`** : `id UUID PK`, `source_type VARCHAR(20) NOT NULL` (`CSV|NASA_POWER|FAOSTAT`), `status VARCHAR(20) NOT NULL` (`EN_COURS|TERMINE|ECHEC`), `records_count INTEGER NOT NULL DEFAULT 0`, `started_at TIMESTAMPTZ NOT NULL`, `finished_at TIMESTAMPTZ`, `error_message TEXT`.
- **`climate_observations`** : `id UUID PK`, `parcel_id UUID NOT NULL`, `observation_date DATE NOT NULL`, `temp_mean DOUBLE PRECISION`, `temp_min DOUBLE PRECISION`, `temp_max DOUBLE PRECISION`, `precipitation_mm DOUBLE PRECISION`, `solar_radiation DOUBLE PRECISION`, `humidity DOUBLE PRECISION`, `source VARCHAR(20) NOT NULL`, `UNIQUE (parcel_id, observation_date, source)`.
- **`faostat_references`** : `id UUID PK`, `country_code VARCHAR(20) NOT NULL`, `year INTEGER NOT NULL`, `item VARCHAR(80) NOT NULL`, `yield_kg_ha DOUBLE PRECISION`, `production_tonnes DOUBLE PRECISION`, `UNIQUE (country_code, year, item)`.
- **`csv_training_rows`** : `id UUID PK`, `source_file VARCHAR(120) NOT NULL`, `region VARCHAR(80)`, `campaign_year INTEGER NOT NULL`, `features_json JSONB NOT NULL`, `yield_kg_ha DOUBLE PRECISION NOT NULL CHECK (yield_kg_ha > 0)`, `imported_at TIMESTAMPTZ NOT NULL`.
- **`feature_sets`** : `id UUID PK`, `parcel_id UUID NOT NULL`, `campaign_year INTEGER NOT NULL`, `forecast_date DATE NOT NULL`, `horizon_months INTEGER NOT NULL CHECK (horizon_months IN (1, 3, 6))`, `features_json JSONB NOT NULL`, `created_at TIMESTAMPTZ NOT NULL`.

#### Base 3 : `forecast_planning_db` (`forecast-planning-service`)
- **`yield_forecasts`** : `id UUID PK`, `parcel_id UUID NOT NULL`, `campaign_year INTEGER NOT NULL`, `forecast_date DATE NOT NULL`, `horizon_months INTEGER NOT NULL`, `feature_set_id UUID NOT NULL`, `country VARCHAR(80)`, `status VARCHAR(20) NOT NULL` (`EN_ATTENTE|TERMINE|ECHEC`), `predicted_yield_kg_ha DOUBLE PRECISION`, `baseline_y1_kg_ha DOUBLE PRECISION`, `lower_bound_90 DOUBLE PRECISION`, `upper_bound_90 DOUBLE PRECISION`, `shap_values_json JSONB`, `warnings_json JSONB`, `model_version VARCHAR(64)`, `error_message TEXT`, `created_at TIMESTAMPTZ NOT NULL`, `completed_at TIMESTAMPTZ`.
- **`harvest_plans`** : `id UUID PK`, `parcel_id UUID NOT NULL`, `campaign_year INTEGER NOT NULL`, `forecast_id UUID NOT NULL REFERENCES yield_forecasts(id)`, `area_ha DOUBLE PRECISION NOT NULL`, `created_at TIMESTAMPTZ NOT NULL`, `UNIQUE (parcel_id, campaign_year)`.
- **`harvest_scenarios`** : `id UUID PK`, `plan_id UUID NOT NULL REFERENCES harvest_plans(id) ON DELETE CASCADE`, `scenario_type VARCHAR(20) NOT NULL` (`PRUDENT|MEDIAN|OPTIMISTE`), `yield_kg_ha DOUBLE PRECISION NOT NULL`, `estimated_kg DOUBLE PRECISION NOT NULL`, `estimated_workers INTEGER NOT NULL`, `estimated_days INTEGER NOT NULL`, `logistics_notes TEXT`.
- **`notifications`** : `id UUID PK`, `user_id UUID`, `parcel_id UUID NOT NULL`, `event_type VARCHAR(40) NOT NULL`, `title VARCHAR(160) NOT NULL`, `message TEXT NOT NULL`, `is_read BOOLEAN NOT NULL DEFAULT FALSE`, `idempotency_key VARCHAR(120) UNIQUE NOT NULL`, `created_at TIMESTAMPTZ NOT NULL`.

---

### 2.3 Contrats d'API REST et format d'erreur

**Format d'erreur standardisé (RFC 7807 / JSON uniforme sur tous les services) :**
```json
{
  "timestamp": "2026-12-25T18:10:00Z",
  "status": 403,
  "error": "ACCES_REFUSE",
  "message": "Vous n'avez pas accès à la parcelle 550e8400-e29b-41d4-a716-446655440103",
  "path": "/api/harvests"
}
```
Codes HTTP utilisés : `200`, `201`, `202`, `400` (validation DTO), `401` (JWT absent/invalide), `403` (rôle ou `parcel_ids` non autorisé), `404` (ressource introuvable), `409` (conflit/doublon), `422` (règle métier ou volume minimal ML insuffisant), `502` (erreur API externe NASA POWER/FAOSTAT).

#### Exemples clés par service

1. **`farm-harvest-service` (interne `:8081`, hôte / frontend `http://localhost:18081`)**
   - `POST /api/auth/login`
     - Requête : `{"username":"farmer1","password":"farmer123"}`
     - Réponse `200` : `{"token":"eyJhbGciOiJSUzI1NiJ9...","role":"AGRICULTEUR","parcelIds":["..."]}`
   - `POST /api/parcels`
     - Requête : `{"farmId":"...","name":"Parcelle Nord","variety":"Picholine Marocaine","irrigationMode":"GOUTTE_A_GOUTTE","treeCount":450,"areaHa":3.5,"geoJsonPolygon":{"type":"Polygon","coordinates":[[[-7.98,31.62],[-7.97,31.62],[-7.97,31.63],[-7.98,31.63],[-7.98,31.62]]]}}`
     - Réponse `201` : objet parcelle complet avec `centroidLat`, `centroidLon` calculés via PostGIS. Publie `parcel.created`.
   - `POST /api/harvests`
     - Requête : `{"parcelId":"...","campaignYear":2026,"harvestDate":"2026-11-15","quantityKg":14000}`
     - Réponse `201` : `{"id":"...","yieldKgHa":4000.0,"plausibilityStatus":"OK","validationStatus":"EN_ATTENTE"}`
   - `PATCH /api/harvests/{id}/validate`
     - Requête : `{"approved":true,"comment":"Rendement conforme aux observations terrain"}`
     - Réponse `200` : statut `VALIDEE`, publie `harvest.validated`.

2. **`data-feature-service` (`:8082`)**
   - `POST /api/data/import-csv` (multipart `file` ou chemin serveur configuré `data/raw/dataset_10pays.csv`) → **synchrone, renvoie `200`** avec résumé `DataIngestionJob`. Ne modifie pas le CSV brut ; applique le réalignement Maroc (`recolte == annee_fao`, noté non confirmé par FAOSTAT QCL).
   - `POST /api/data/sync/nasa-power`
     - Requête : `{"parcelId":"...","startDate":"2025-01-01","endDate":"2026-10-31"}`
     - Réponse `200` : nombre d'observations mensuelles/journalières insérées.
   - `POST /api/data/sync/faostat`
     - Requête : `{"countryCode":"MAR","startYear":2015,"endYear":2025}`
   - `GET /api/data/training-dataset` (appelé par `yield-ml-worker` avec JWT `DATA_SCIENTIST`/`ADMIN`)
     - Réponse `200` : liste JSON des campagnes agrégées (1 ligne par `(pays, recolte)`, 309 campagnes avec `y1`/`y2` réels recalculés par pays ; `NDVI`, `jours_froids`, `jours_30`, `jours_35` et `annee_fao` exclus).
   - `POST /api/feature-sets`
     - Requête : `{"parcelId":"...","campaignYear":2026,"forecastDate":"2026-08-01","horizonMonths":3}`
     - Droits : `AGRICULTEUR` autorisé uniquement pour ses parcelles (`parcel_ids` du JWT), `AGRONOME`, `DATA_SCIENTIST`, `ADMIN` pour toutes.
     - **`forecastDate` figées par horizon** : **`1er mai` (`6m`)**, **`1er août` (`3m`)**, **`1er octobre` (`1m`)** de l'année de récolte `N`. N'utilise que les mois depuis **novembre `N-1`** et **strictement `< forecastDate`**.
     - **Features retenues** : `t2m_mean`, `t2m_max_mean`, `t2m_min_mean`, `pluie_total_mm`, `rh2m_mean`, `rayonnement_mean`, `y1_kg_ha`, `y2_kg_ha`, `pays`, `horizon_months`.
     - **`y1_kg_ha` et `y2_kg_ha`** viennent **toujours des rendements nationaux FAOSTAT** (à l'entraînement comme à l'inférence), jamais mélangés avec les rendements de parcelle.
     - **Exclues** : `NDVI`, `jours_froids`, `jours_30`, `jours_35`, `annee_fao`.
     - Réponse `201` : `{"id":"...","parcelId":"...","scope":"NATIONALE","disclaimer":"Estimation a l'echelle nationale, pas une mesure propre a la parcelle.","features":{...}}` (si `parcel_replicas` absent, fallback synchrone `GET http://farm-harvest-service:8081/api/parcels/{id}` avec propagation du header `Authorization`).

3. **`forecast-planning-service` (`:8083`)**
   - `POST /api/yield-forecasts`
     - Requête : `{"parcelId":"...","campaignYear":2026,"forecastDate":"2026-09-01","horizonMonths":3}`
     - Réponse **`202 Accepted`** : `{"id":"...","status":"EN_ATTENTE"}` (appelle `POST /api/feature-sets` sur `data-feature-service`, crée l'enregistrement `EN_ATTENTE`, publie `forecast.requested`).
   - `GET /api/yield-forecasts/{id}`
     - Réponse `200` : `{"id":"...","status":"TERMINE","scope":"NATIONALE","disclaimer":"Estimation a l'echelle nationale, pas une mesure propre a la parcelle.","predictedYieldKgHa":3850.5,"baselineY1KgHa":3600.0,"lowerBound90":3120.0,"upperBound90":4581.0,"shapValues":{"precip_spring_mm":245.2,"temp_mean_summer":-110.4},"warnings":["...calcules dynamiquement depuis /ml/metrics..."],"modelVersion":"xgb-20261225-v1"}`
   - `POST /api/plans/generate`
     - Requête : `{"parcelId":"...","campaignYear":2026,"forecastId":"..."}`
     - Récupération de `areaHa` : `forecast-planning-service` appelle `GET http://farm-harvest-service:8081/api/parcels/{id}` en propageant le header `Authorization` (JWT).
     - Calcul des 3 scénarios : `PRUDENT` (`lowerBound90`), `MEDIAN` (`predictedYieldKgHa`), `OPTIMISTE` (`upperBound90`), avec `estimatedKg = yield * areaHa`.
     - Si `estimatedKg = 0`, alors `estimatedWorkers = 0` et `estimatedDays = 0`. Sinon : `estimatedWorkers = ceil(estimatedKg / 800)` et `estimatedDays = ceil(estimatedKg / (estimatedWorkers * 80))`. Les valeurs `800` et `80` sont configurables (propriétés Spring / variables d'environnement).
   - `GET /api/notifications` & `PATCH /api/notifications/{id}/read` (filtré par les `parcel_ids` du JWT pour `AGRICULTEUR` ; `AGRONOME` et `ADMIN` voient tout ; contrôle d'accès vérifié aussi sur `PATCH`).

4. **`yield-ml-worker` (`:8090`, FastAPI)**
   - `GET /health` (public) → `{"status":"ok","modelLoaded":true,"modelVersion":"xgb-..."}`
   - `POST /ml/train` (JWT `DATA_SCIENTIST` ou `ADMIN`)
     - Requête : corps vide `{}` (aucune URL passée par le client). Le worker utilise la variable d'environnement `DATA_FEATURE_URL` (ex. `http://data-feature-service:8082/api/data/training-dataset`) et transmet le token Bearer reçu pour appeler `data-feature-service`, sans jamais toucher aux bases PostgreSQL.
     - **Seuil minimal** : `>= 50` lignes valides (sinon `422`).
     - **Intervalle conforme 90 % & évaluation** : découpage temporel train / calibration / test **par année (`recolte`)**, calcul des résidus $|y_i - \hat{y}_i|$ sur calibration, quantile $q_{0.90}$ avec facteur fini $\lceil (n+1) \cdot 0.90 \rceil / n$, sauvegardé dans `model_meta.json`. Compare **XGBoost** à la **baseline `y1`** et rapporte la **couverture réelle de l'intervalle 90 %** sur le test, même si les résultats sont faibles.
     - Réponse `200` : `{"modelVersion":"...","scope":"NATIONALE","disclaimer":"Estimation a l'echelle nationale, pas une mesure propre a la parcelle.","samplesCount":309,"rmse":...,"mae":...,"r2":...,"baselineY1Rmse":...,"baselineY1Mae":...,"conformalQ90":...,"actualCoverage90":...}`
   - `GET /ml/metrics` (JWT authentifié) → retourne `model_meta.json`.

---

### 2.4 Contrats d'événements RabbitMQ

- **Exchange** : `olive.events` (type `topic`, durable `true`).
- **DLQ** : `olive.dlq` liée via `olive.dlq.exchange` (les queues configurent `x-dead-letter-exchange`).
- **Aucun événement interne** (pas de `plan.gap.detected` sur RabbitMQ : la détection d'écart prévu/réel et la création d'alerte se font dans la transaction locale de `forecast-planning-service` à la réception de `harvest.validated`).

| Routing Key | Producteur → Consommateur(s) | Payload JSON exact |
|---|---|---|
| `parcel.created` | `farm-harvest-service` → `data-feature-service` | `{"eventId":"uuid","occurredAt":"ISO-8601","parcelId":"uuid","name":"...","region":"...","variety":"...","irrigationMode":"...","treeCount":450,"areaHa":3.5,"centroidLat":31.625,"centroidLon":-7.975}` (`region` provient d'une jointure avec `farms`) |
| `parcel.updated` | `farm-harvest-service` → `data-feature-service` | Même schéma que `parcel.created` |
| `harvest.validated` | `farm-harvest-service` → `data-feature-service`, `forecast-planning-service` | `{"eventId":"uuid","occurredAt":"ISO-8601","harvestId":"uuid","parcelId":"uuid","campaignYear":2026,"harvestDate":"2026-11-15","quantityKg":14000.0,"yieldKgHa":4000.0}` |
| `forecast.requested` | `forecast-planning-service` → `yield-ml-worker` | `{"eventId":"uuid","occurredAt":"ISO-8601","forecastId":"uuid","parcelId":"uuid","campaignYear":2026,"horizonMonths":3,"features":{"area_ha":3.5,"tree_count":450,"precip_spring_mm":180.2}}` |
| `forecast.completed` | `yield-ml-worker` → `forecast-planning-service` | `{"eventId":"uuid","occurredAt":"ISO-8601","forecastId":"uuid","parcelId":"uuid","status":"TERMINE","predictedYieldKgHa":3850.5,"lowerBound90":3120.0,"upperBound90":4581.0,"shapValues":{"precip_spring_mm":245.2},"modelVersion":"xgb-v1","errorMessage":null}` |

---

## 3. Étapes d'exécution détaillées

### Étape 1 — Socle d'infrastructure
- [x] **Statut : Terminé**
- **Objectif** : Mettre en place l'arborescence, la configuration Docker Compose (PostgreSQL + PostGIS, RabbitMQ), les scripts d'initialisation des 3 bases et les clés RSA `RS256`.
- **Prérequis** : Docker Desktop et Docker Compose v2 fonctionnels.
- **Fichiers à créer** :
  - `.gitignore`, `.env.example`
  - `docker-compose.yml` (services `postgres`, `rabbitmq` dans un premier temps, extensible aux services applicatifs)
  - `infra/postgres/init-databases.sql`
  - `keys/private.pem`, `keys/public.pem` (générés via OpenSSL)
- **Tâches** :
  1. Créer `.gitignore` (exclure `.env`, `keys/*.pem`, `target/`, `node_modules/`, `.next/`, `models/`).
  2. Créer `.env.example` avec variables PostgreSQL, RabbitMQ, URLs NASA POWER & FAOSTAT, secret/chemins clés RSA.
  3. Créer `infra/postgres/init-databases.sql` créant `farm_harvest_db`, `data_feature_db`, `forecast_planning_db` et activant `CREATE EXTENSION IF NOT EXISTS postgis;` dans `farm_harvest_db`.
  4. Créer `docker-compose.yml` avec healthchecks sur `postgres` et `rabbitmq`.
  5. Générer la paire RSA 2048 bits dans `keys/`.
- **Tests** : Vérification de la création des 3 bases, de l'extension PostGIS et de l'interface RabbitMQ.
- **Commandes de vérification** :
  - `docker compose up -d postgres rabbitmq`
  - `docker compose exec postgres psql -U olivesmart -d farm_harvest_db -c "SELECT PostGIS_Version();"`
  - `docker compose exec rabbitmq rabbitmqctl status`
- **Résultat attendu** : Les 3 bases existent, PostGIS répond sa version `3.4`, RabbitMQ est `healthy`.
- **Message de commit** : `chore: initialiser le socle docker-compose postgres postgis rabbitmq et cles rsa`

---

### Étape 2 — `farm-harvest-service` (Auth RS256, Exploitations, Parcelles PostGIS, Récoltes P1)
- [x] **Statut : Terminé**
- **Objectif** : Implémenter l'authentification JWT RS256, le CRUD exploitations/parcelles PostGIS, la déclaration et validation des récoltes (P1) avec publication RabbitMQ (`parcel.created`, `parcel.updated`, `harvest.validated`).
- **Prérequis** : Étape 1 validée.
- **Fichiers à créer** :
  - `services/farm-harvest-service/pom.xml`, `Dockerfile`, `src/main/resources/application.yml`
  - `src/main/resources/db/migration/V1__init_farm_harvest.sql` (tables + utilisateurs de démo `farmer1`, `agronomist1`, `ds1`, `admin1`)
  - Couches `security/` (génération/validation JWT RS256, filtre, contrôle `parcel_ids`), `domain/`, `repository/`, `service/`, `messaging/`, `web/`
  - `src/test/java/...` (tests unitaires plausibilité/JWT + tests d'intégration API)
- **Tâches** :
  1. Configurer Spring Security stateless avec RS256 (`private.pem` pour signer, `public.pem` pour vérifier).
  2. Implémenter `POST /api/auth/login` et `POST /api/auth/register`.
  3. Implémenter `/api/farms` et `/api/parcels` avec conversion GeoJSON ↔ PostGIS `Polygon` et calcul du centroïde (`centroidLat`, `centroidLon`).
  4. Implémenter `/api/harvests` (calcul `yield_kg_ha`, règle de plausibilité, validation `AGRONOME` et publication `harvest.validated`).
  5. Ajouter `farm-harvest-service` dans `docker-compose.yml`.
- **Tests** :
  - Tests unitaires sur le calcul de plausibilité (`ANOMALIE` / `AVERTISSEMENT` / `OK`) et la génération JWT RS256.
  - Tests d'intégration (`@SpringBootTest` + MockMvc / Testcontainers) : login, restriction `403` si `AGRICULTEUR` accède à une autre parcelle, création parcelle, déclaration et validation récolte.
- **Commandes de vérification** :
  - `cd services/farm-harvest-service; mvn test`
  - `docker compose up -d --build farm-harvest-service`
- **Résultat attendu** : `mvn test` passe à 100 %, le conteneur démarre et `/actuator/health` retourne `UP`.
- **Message de commit** : `feat(farm-harvest): implementer auth rs256 parcelles postgis et recoltes p1`

---

### Étape 3 — `data-feature-service` (CSV `dataset10pays`, NASA POWER, FAOSTAT, Features anti-fuite)
- [x] **Statut : Terminé**
- **Objectif** : Recevoir les données (`dataset10pays.csv`, API NASA POWER, API FAOSTAT), consommer `parcel.created`/`parcel.updated`/`harvest.validated`, exposer `/api/data/training-dataset` et construire les `FeatureSet` strictement `< forecastDate`.
- **Prérequis** : Étape 2 validée + fichier `data/raw/dataset10pays.csv` placé par l'utilisateur.
- **Point d'arrêt obligatoire** : Lire les 5 premières lignes de `data/raw/dataset10pays.csv` avant de coder le parseur. Si le schéma réel nécessite un mapping particulier, demander confirmation à l'utilisateur.
- **Fichiers à créer** :
  - `services/data-feature-service/pom.xml`, `Dockerfile`, `src/main/resources/application.yml`
  - `src/main/resources/db/migration/V1__init_data_feature.sql`
  - Consumers RabbitMQ (`parcel.created`, `parcel.updated`, `harvest.validated`)
  - Clients HTTP `NasaPowerClient`, `FaostatClient`, parseur CSV, service `FeatureEngineeringService` (garantie anti-fuite `< forecastDate`)
  - `src/test/java/...`
- **Tâches** :
  1. Vérifier les colonnes de `data/raw/dataset10pays.csv`, figer le mapping exact des features avec l'accord de l'utilisateur, puis implémenter `POST /api/data/import-csv` (synchrone, `200`).
  2. Implémenter `POST /api/data/sync/nasa-power` et `POST /api/data/sync/faostat` (avec gestion d'erreur `502` si API externe indisponible).
  3. Implémenter `GET /api/data/training-dataset` (protégé `DATA_SCIENTIST`/`ADMIN`).
  4. Implémenter `POST /api/feature-sets` avec filtre temporel strict `< forecastDate` et fallback HTTP vers `farm-harvest-service` si `parcel_replicas` absent.
  5. Ajouter `data-feature-service` dans `docker-compose.yml`.
- **Tests** :
  - Tests unitaires anti-fuite temporelle (vérifier qu'une observation à `date >= forecastDate` est exclue).
  - Tests d'import CSV et clients NASA POWER / FAOSTAT mockés (`MockRestServiceServer` ou WireMock).
- **Commandes de vérification** :
  - `cd services/data-feature-service; mvn test`
  - `docker compose up -d --build data-feature-service`
- **Résultat attendu** : Tous les tests passent, le service démarre et consomme les événements RabbitMQ.
- **Message de commit** : `feat(data-feature): implementer ingestion csv nasa-power faostat et features anti-fuite`

---

### Étape 4 — `yield-ml-worker` (FastAPI, XGBoost, Split Conformal 90 %, SHAP)
- [x] **Statut : Terminé**
- **Objectif** : Implémenter le worker Python FastAPI qui entraîne un modèle **XGBoost** via `GET /api/data/training-dataset` (sans accès PostgreSQL), calcule l'intervalle conforme à 90 % et les valeurs SHAP, et traite `forecast.requested` → `forecast.completed`.
- **Prérequis** : Étape 3 validée.
- **Fichiers à créer** :
  - `services/yield-ml-worker/requirements.txt`, `Dockerfile`
  - `app/config.py`, `app/auth.py` (vérification JWT RS256 via `public.pem`), `app/schemas.py`
  - `app/ml_pipeline.py` (XGBoost, Split Conformal 90 %, SHAP `TreeExplainer`, vérification seuil minimal `>= 50` lignes)
  - `app/consumer.py` (Pika RabbitMQ avec gestion DLQ), `app/main.py`
  - `tests/test_ml_pipeline.py`, `tests/test_api.py` (jeux de test marqués `[SYNTHETIC_TEST_DATA]`)
- **Tâches** :
  1. Protéger `POST /ml/train` (`DATA_SCIENTIST`/`ADMIN`) et `GET /ml/metrics` (authentifié) en RS256.
  2. Implémenter l'entraînement XGBoost + Split Conformal 90 % + sauvegarde locale `xgb_model.json` et `model_meta.json`.
  3. Implémenter le consumer RabbitMQ sur `forecast.requested` publiant `forecast.completed` (ou statut `ECHEC` si modèle absent).
  4. Ajouter `yield-ml-worker` dans `docker-compose.yml` avec volume persistant pour `/app/models`.
- **Tests** :
  - `pytest` : rejet `422` si `< 50` lignes, entraînement réussi sur `[SYNTHETIC_TEST_DATA]`, vérification que `lowerBound90 <= predictedYield <= upperBound90`, vérification `401`/`403` sans JWT valide.
- **Commandes de vérification** :
  - `cd services/yield-ml-worker; pytest -v`
  - `docker compose up -d --build yield-ml-worker`
- **Résultat attendu** : `pytest` passe à 100 %, `/health` retourne `200`.
- **Message de commit** : `feat(ml-worker): implementer worker fastapi xgboost conformal-90 et shap`

---

### Étape 5 — `forecast-planning-service` (Prévisions P2, Scénarios P3, Alertes)
- [x] **Statut : Terminé**
- **Objectif** : Orchestrer les prévisions asynchrones (`202 Accepted`), générer les scénarios `PRUDENT`/`MÉDIAN`/`OPTIMISTE`, détecter les écarts prévu/réel à la réception de `harvest.validated` et créer les notifications idempotentes.
- **Prérequis** : Étape 4 validée.
- **Fichiers à créer** :
  - `services/forecast-planning-service/pom.xml`, `Dockerfile`, `src/main/resources/application.yml`
  - `src/main/resources/db/migration/V1__init_forecast_planning.sql`
  - Sécurité RS256 + contrôle `parcel_ids`, client HTTP vers `data-feature-service` (`POST /api/feature-sets`)
  - Consumers RabbitMQ (`forecast.completed`, `harvest.validated`) avec idempotence sur `idempotency_key`
  - Services `ForecastOrchestrationService`, `HarvestPlanningService`, `NotificationService`
  - `src/test/java/...`
- **Tâches** :
  1. Implémenter `POST /api/yield-forecasts` (`202 Accepted`) + `GET /api/yield-forecasts/{id}`.
  2. Consommer `forecast.completed` pour mettre à jour la prévision et créer une notification.
  3. Implémenter `POST /api/plans/generate` et `GET /api/plans/{campaignYear}`.
  4. À la réception de `harvest.validated`, comparer `yieldKgHa` réel vs `predictedYieldKgHa` ; si écart relatif `> 15 %`, insérer une alerte idempotente dans `notifications`.
  5. Ajouter `forecast-planning-service` dans `docker-compose.yml`.
- **Tests** :
  - Tests unitaires calcul des 3 scénarios et détection d'écart (`> 15 %`).
  - Tests d'idempotence (double réception d'un même événement ne crée qu'une seule notification).
- **Commandes de vérification** :
  - `cd services/forecast-planning-service; mvn test`
  - `docker compose up -d --build forecast-planning-service`
- **Résultat attendu** : `mvn test` passe à 100 %, le conteneur est sain.
- **Message de commit** : `feat(forecast-planning): implementer previsions p2 scenarios p3 et alertes idempotentes`

---

### Étape 6 — `frontend` (Next.js 15, TypeScript, Leaflet)
- [x] **Statut : Terminé**
- **Objectif** : Construire l'interface web en français couvrant connexion JWT, carte Leaflet des parcelles, récoltes P1, import/sync données, prévisions P2 (intervalle 90 % + graphique SHAP), scénarios P3 et centre d'alertes.
  - Note URL backend depuis le navigateur / hôte : `farm-harvest-service` est exposé sur `http://localhost:18081` (port interne Docker `8081`).
- **Prérequis** : Étape 5 validée.
- **Fichiers à créer** :
  - `frontend/package.json`, `Dockerfile`, `tsconfig.json`, `tailwind.config.ts`
  - `src/lib/api.ts` (client HTTP avec gestion JWT et erreurs), `src/context/AuthContext.tsx`
  - Pages App Router : `/login`, `/` (tableau de bord + carte Leaflet), `/harvests` (P1), `/data` (CSV/NASA/FAOSTAT + entraînement ML), `/forecasts` (P2 + SHAP), `/planning` (P3), `/notifications`
  - Tests composants (`Vitest`)
- **Tâches** :
  1. Mettre en place l'authentification et le routage par rôle.
  2. Intégrer la carte Leaflet affichant les polygones GeoJSON des parcelles.
  3. Implémenter les écrans P1, P2, P3, Data/ML et Notifications connectés aux 3 services + `yield-ml-worker`.
  4. Ajouter `frontend` dans `docker-compose.yml`.
- **Tests** :
  - Tests unitaires/composants Vitest + build production Next.js sans erreur TypeScript.
- **Commandes de vérification** :
  - `cd frontend; npm test`
  - `cd frontend; npm run build`
  - `docker compose up -d --build frontend`
- **Résultat attendu** : `npm test` et `npm run build` réussissent ; l'application est accessible sur `http://localhost:3000`.
- **Message de commit** : `feat(frontend): implementer interface nextjs leaflet p1 p2 p3 et alertes`

---

### Étape 7 — Test de bout en bout (P1 → P2 → P3)
- [ ] **Statut : À faire**
- **Objectif** : Valider l'ensemble de la chaîne événementielle et sécuritaire sur la stack Docker Compose complète.
- **Prérequis** : Étapes 1 à 6 validées.
- **Fichiers à créer** :
  - `scripts/e2e_verify.ps1`
- **Tâches** :
  1. Démarrer toute la stack (`docker compose up -d`).
  2. Exécuter le scénario complet via API :
     - Connexion `admin1` / `agronomist1` / `ds1` / `farmer1`.
     - Vérification `403` si `farmer1` accède à une parcelle non assignée.
     - Import `dataset10pays.csv` + entraînement `POST /ml/train`.
     - Création parcelle (`parcel.created`) + sync NASA POWER.
     - **P1** : Déclaration récolte + validation (`harvest.validated`).
     - **P2** : Demande prévision (`202 Accepted`) → attente statut `TERMINE` avec intervalle 90 % et SHAP.
     - **P3** : Génération scénarios → déclaration/validation d'une récolte avec écart `> 15 %` → vérification création de l'alerte dans `GET /api/notifications`.
- **Tests** : Exécution complète de `scripts/e2e_verify.ps1` avec codes de retour `0`.
- **Commandes de vérification** :
  - `docker compose ps`
  - `.\scripts\e2e_verify.ps1`
- **Résultat attendu** : Toutes les assertions du script E2E passent sans erreur ni timeout.
- **Message de commit** : `test(e2e): ajouter et valider le script de verification bout en bout p1 p2 p3`
