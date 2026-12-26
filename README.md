# OliveSmart [OLV-5]

OliveSmart est une application de gestion agricole oléicole composée d'une interface web, de trois services Java, d'un worker de machine learning et d'une infrastructure PostgreSQL/PostGIS + RabbitMQ.

Le projet couvre principalement :

- P1 : authentification, exploitations, parcelles PostGIS, récoltes et validation agronomique.
- P2 : préparation des données, entraînement XGBoost, prévisions avec intervalle conforme à 90 % et explication SHAP.
- P3 : scénarios de planification, ressources nécessaires et alertes sur les écarts entre prévision et rendement réel.

> Les prévisions produites sont des estimations à l'échelle nationale. Elles ne constituent pas une mesure du rendement propre à une parcelle.

## Architecture

```text
Navigateur
   |
   +--> Next.js  :3000
             |
             +--> farm-harvest-service :18081   (API, JWT RS256)
             +--> data-feature-service :8082     (CSV, features, données externes)
             +--> forecast-planning-service :8083 (prévisions P2, planification P3)
             +--> yield-ml-worker :8090          (FastAPI, XGBoost)

RabbitMQ :5672 / Management :15672
PostgreSQL + PostGIS :5432
```

### Composants

| Composant | Rôle |
|---|---|
| `frontend/` | Interface Next.js 15 / React 19 / Leaflet |
| `services/farm-harvest-service/` | Authentification RS256, exploitations, parcelles, récoltes |
| `services/data-feature-service/` | Import CSV, NASA POWER, FAOSTAT et génération de features |
| `services/yield-ml-worker/` | Entraînement XGBoost, intervalle conforme et valeurs SHAP |
| `services/forecast-planning-service/` | Prévisions, scénarios, planning et notifications |
| `infra/postgres/` | Initialisation des bases PostgreSQL/PostGIS |
| `keys/` | Clés privée/publique RSA utilisées par les JWT RS256 |
| `data/raw/` | Jeux de données locaux |

## Structure du dépôt

```text
.
├── docker-compose.yml
├── .env.example
├── PLAN_EXECUTION.md
├── data/
│   └── raw/
│       └── dataset_10pays.csv
├── frontend/
│   ├── src/app/                 # Pages Next.js
│   ├── src/components/          # Composants UI et carte Leaflet
│   ├── src/context/             # Contexte d'authentification
│   └── src/lib/                 # Appels API et configuration
├── infra/
│   └── postgres/
│       └── init-databases.sql
├── keys/
│   ├── private.pem
│   └── public.pem
└── services/
    ├── farm-harvest-service/
    ├── data-feature-service/
    ├── forecast-planning-service/
    └── yield-ml-worker/
```

Chaque service Java suit une organisation Spring Boot séparée :

```text
src/main/java/ma/olivesmart/<service>/
├── domain/       # Entités métier
├── repository/   # Accès aux données
├── service/      # Règles métier
├── messaging/    # Configuration RabbitMQ et événements
├── security/     # Vérification JWT RS256
├── web/          # Contrôleurs REST
└── <Application>.java
```

## Technologies

- Java 21 / Spring Boot 3.4.3 / Maven
- PostgreSQL 16 / PostGIS 3.4
- RabbitMQ 3.13
- Python 3.11 / FastAPI / XGBoost / SHAP
- Node.js 22 / Next.js 15 / React 19 / TypeScript / Leaflet
- Docker Engine / Docker Compose

## Prérequis

- Docker Desktop avec Docker Compose v2
- 4 à 6 Go de mémoire disponibles pour Docker
- Optionnel pour un lancement sans Docker :
  - JDK 21
  - Maven 3.9+
  - Python 3.11
  - Node.js 22
- Accès internet pour récupérer les images Docker et, selon les actions, les données NASA POWER/FAOSTAT

Sur Windows, les commandes ci-dessous doivent être exécutées depuis PowerShell dans le dossier racine du projet.

## Lancement avec Docker Compose

### 1. Copier la configuration

```powershell
Copy-Item .env.example .env
```

L'étape est facultative : les valeurs par défaut du `docker-compose.yml` sont suffisantes pour un environnement local.

### 2. Vérifier les clés RSA

Le dossier `keys/` doit contenir `private.pem` et `public.pem`. Si elles doivent être régénérées :

```powershell
openssl genrsa -out keys/private.pem 2048
openssl rsa -in keys/private.pem -pubout -out keys/public.pem
```

La clé privée ne doit être montée que dans `farm-harvest-service`. Ne jamais la publier dans Git.

### 3. Construire et démarrer toute la stack

```powershell
docker compose up -d --build
```

Vérifier l'état des conteneurs :

```powershell
docker compose ps
```

Tous les services applicatifs doivent être `Up (healthy)`. Le premier démarrage peut prendre plusieurs minutes.

### 4. Accéder à l'application

| Interface | URL |
|---|---|
| Application web | http://localhost:3000 |
| Farm / Harvest API | http://localhost:18081 |
| Data / Feature API | http://localhost:8082 |
| Forecast / Planning API | http://localhost:8083 |
| ML Worker | http://localhost:8090 |
| RabbitMQ Management | http://localhost:15672 |

Pour RabbitMQ, utiliser les identifiants définis dans `.env` (`olivesmart` / `olivesmart_mq` par défaut).

### 5. Arrêter le projet

```powershell
docker compose down
```

Pour supprimer aussi les bases, les modèles et les files persistées :

```powershell
docker compose down -v
```

## Comptes de démonstration

Ces utilisateurs sont créés automatiquement au démarrage du service de récoltes :

| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| `farmer1` | `farmer123` | AGRICULTEUR |
| `agronomist1` | `agro123` | AGRONOME |
| `ds1` | `ds123` | DATA_SCIENTIST |
| `admin1` | `admin123` | ADMIN |

## Variables d'environnement importantes

Les valeurs locales par défaut sont disponibles dans `.env.example`.

| Variable | Usage |
|---|---|
| `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` | Connexion PostgreSQL |
| `RABBITMQ_DEFAULT_USER`, `RABBITMQ_DEFAULT_PASS` | Connexion RabbitMQ |
| `NASA_POWER_API_URL` | API climatique NASA POWER |
| `FAOSTAT_API_URL` | API des rendements FAOSTAT |
| `DATA_FEATURE_URL` | URL du dataset utilisée par le worker ML |
| `PLANNING_KG_PER_WORKER_DAY` | Capacité journalière de travail P3 |
| `PLANNING_KG_PER_WORKER_HOUR` | Capacité horaire de travail P3 |

## Endpoints principaux

### Farm / Harvest

- `POST /api/auth/login`
- `POST /api/auth/register`
- `GET|POST /api/farms`
- `GET|POST /api/parcels`
- `GET|POST /api/harvests`
- `GET /actuator/health`

### Data / Feature

- `POST /api/data/import-csv`
- `POST /api/data/sync/nasa-power`
- `POST /api/data/sync/faostat`
- `GET /api/data/jobs`
- `GET /api/data/training-dataset`
- `POST|GET /api/feature-sets`
- `GET /actuator/health`

### ML Worker

- `GET /health`
- `POST /ml/train`
- `GET /ml/metrics`

### Forecast / Planning

- `POST|GET /api/yield-forecasts`
- `POST /api/plans/generate`
- `GET /api/plans/{campaignYear}`
- `GET /api/notifications`
- `GET /actuator/health`

## Cycle P1 → P2 → P3

1. Se connecter avec un compte autorisé.
2. Créer une exploitation et une parcelle avec sa géométrie.
3. Déclarer une récolte P1.
4. Faire valider la récolte par un `AGRONOME`.
5. Importer le CSV et synchroniser les données externes via l'écran Data.
6. Entraîner le modèle XGBoost en tant que `DATA_SCIENTIST` ou `ADMIN`.
7. Créer une prévision P2 pour une parcelle et une année de campagne.
8. Consulter le rendement estimé, l'intervalle à 90 % et les valeurs SHAP.
9. Générer les scénarios P3 prudent, médian et optimiste.
10. Comparer une récolte réelle à une prévision ; un écart supérieur à 15 % génère une notification.

## Lancement des tests

Depuis PowerShell, à la racine du dépôt :

### Tests des services Java

```powershell
Push-Location services/farm-harvest-service
mvn test
Pop-Location

Push-Location services/data-feature-service
mvn test
Pop-Location

Push-Location services/forecast-planning-service
mvn test
Pop-Location
```

### Tests du worker ML

```powershell
Push-Location services/yield-ml-worker
pytest -v
Pop-Location
```

### Tests et build du frontend

```powershell
Push-Location frontend
npm install
npm test
npm run build
Pop-Location
```

## Développement local sans Docker Compose

Infrastructure minimale :

```powershell
docker compose up -d postgres rabbitmq
```

Créer les bases est géré automatiquement par `infra/postgres/init-databases.sql`.

Puis démarrer chaque service dans un terminal séparé :

```powershell
mvn spring-boot:run
```

exécuté depuis chacun des trois dossiers `services/*-service`.

Pour le worker :

```powershell
cd services/yield-ml-worker
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8090 --reload
```

Pour le frontend :

```powershell
cd frontend
npm install
npm run dev
```

L'interface sera disponible sur http://localhost:3000.

## Dépannage

### Un conteneur reste en état `unhealthy`

```powershell
docker compose ps
docker compose logs --tail=100 <nom-du-service>
```

Exemples :

```powershell
docker compose logs --tail=100 farm-harvest-service
docker compose logs --tail=100 postgres
docker compose logs --tail=100 rabbitmq
```

### Recréer complètement les données locales

```powershell
docker compose down -v
docker compose up -d --build
```

Cette commande supprime les données PostgreSQL, les files RabbitMQ et les modèles ML persistés.

### Problème de compilation Next.js

```powershell
cd frontend
Remove-Item -Recurse -Force node_modules,.next -ErrorAction SilentlyContinue
npm install
npm run build
```

### Vérifier PostGIS

```powershell
docker compose exec postgres psql -U olivesmart -d farm_harvest_db -c "SELECT PostGIS_Version();"
```

### Vérifier RabbitMQ

```powershell
docker compose exec rabbitmq rabbitmqctl status
```

## Points importants

- Ne modifiez pas le fichier CSV brut `data/raw/dataset_10pays.csv`.
- Les features temporelles doivent rester strictement antérieures à la date de prévision.
- Le worker ML n'accède pas directement à PostgreSQL : il récupère le dataset via `data-feature-service`.
- Les services vérifient les JWT localement avec `public.pem`.
- Seul `farm-harvest-service` utilise `private.pem` pour signer les tokens.
- Les alertes sont persistées en base et affichées dans l'interface ; aucun envoi SMTP n'est prévu.
