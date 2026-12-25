CREATE TABLE parcel_replicas (
    parcel_id UUID PRIMARY KEY,
    name VARCHAR(120),
    region VARCHAR(80),
    variety VARCHAR(60),
    irrigation_mode VARCHAR(30),
    tree_count INTEGER,
    area_ha DOUBLE PRECISION,
    centroid_lat DOUBLE PRECISION NOT NULL,
    centroid_lon DOUBLE PRECISION NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE validated_harvest_history (
    harvest_id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL,
    campaign_year INTEGER NOT NULL,
    harvest_date DATE NOT NULL,
    yield_kg_ha DOUBLE PRECISION NOT NULL,
    received_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE data_ingestion_jobs (
    id UUID PRIMARY KEY,
    source_type VARCHAR(20) NOT NULL CHECK (source_type IN ('CSV', 'NASA_POWER', 'FAOSTAT')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('EN_COURS', 'TERMINE', 'ECHEC')),
    records_count INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    error_message TEXT
);

CREATE TABLE climate_observations (
    id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL,
    observation_date DATE NOT NULL,
    temp_mean DOUBLE PRECISION,
    temp_min DOUBLE PRECISION,
    temp_max DOUBLE PRECISION,
    precipitation_mm DOUBLE PRECISION,
    solar_radiation DOUBLE PRECISION,
    humidity DOUBLE PRECISION,
    source VARCHAR(20) NOT NULL,
    UNIQUE (parcel_id, observation_date, source)
);

CREATE TABLE faostat_references (
    id UUID PRIMARY KEY,
    country_code VARCHAR(20) NOT NULL,
    year INTEGER NOT NULL,
    item VARCHAR(80) NOT NULL,
    yield_kg_ha DOUBLE PRECISION,
    production_tonnes DOUBLE PRECISION,
    UNIQUE (country_code, year, item)
);

CREATE TABLE csv_training_rows (
    id UUID PRIMARY KEY,
    source_file VARCHAR(120) NOT NULL,
    region VARCHAR(80),
    campaign_year INTEGER NOT NULL,
    features_json JSONB NOT NULL,
    yield_kg_ha DOUBLE PRECISION NOT NULL CHECK (yield_kg_ha > 0),
    imported_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE feature_sets (
    id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL,
    campaign_year INTEGER NOT NULL,
    forecast_date DATE NOT NULL,
    horizon_months INTEGER NOT NULL CHECK (horizon_months IN (1, 3, 6)),
    features_json JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_climate_parcel_date ON climate_observations(parcel_id, observation_date);
CREATE INDEX idx_csv_rows_region_year ON csv_training_rows(region, campaign_year);
CREATE INDEX idx_feature_sets_parcel ON feature_sets(parcel_id, campaign_year);
