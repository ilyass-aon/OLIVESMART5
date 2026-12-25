CREATE TABLE users (
    id UUID PRIMARY KEY,
    username VARCHAR(64) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    email VARCHAR(120) UNIQUE NOT NULL,
    role VARCHAR(32) NOT NULL CHECK (role IN ('AGRICULTEUR', 'AGRONOME', 'DATA_SCIENTIST', 'ADMIN')),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE farms (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    region VARCHAR(80) NOT NULL,
    owner_id UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE parcels (
    id UUID PRIMARY KEY,
    farm_id UUID NOT NULL REFERENCES farms(id),
    name VARCHAR(120) NOT NULL,
    variety VARCHAR(60) NOT NULL,
    irrigation_mode VARCHAR(30) NOT NULL CHECK (irrigation_mode IN ('PLUVIAL', 'GOUTTE_A_GOUTTE', 'GRAVITAIRE')),
    tree_count INTEGER NOT NULL CHECK (tree_count > 0),
    area_ha DOUBLE PRECISION NOT NULL CHECK (area_ha > 0),
    geometry GEOMETRY(Polygon, 4326) NOT NULL,
    centroid_lat DOUBLE PRECISION NOT NULL,
    centroid_lon DOUBLE PRECISION NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE user_parcels (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    parcel_id UUID NOT NULL REFERENCES parcels(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, parcel_id)
);

CREATE TABLE harvest_records (
    id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL REFERENCES parcels(id),
    campaign_year INTEGER NOT NULL,
    harvest_date DATE NOT NULL,
    quantity_kg DOUBLE PRECISION NOT NULL CHECK (quantity_kg >= 0),
    yield_kg_ha DOUBLE PRECISION NOT NULL,
    plausibility_status VARCHAR(20) NOT NULL CHECK (plausibility_status IN ('OK', 'AVERTISSEMENT', 'ANOMALIE')),
    validation_status VARCHAR(20) NOT NULL CHECK (validation_status IN ('EN_ATTENTE', 'VALIDEE', 'REJETEE')),
    validated_by UUID REFERENCES users(id),
    validated_at TIMESTAMPTZ,
    comment TEXT,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_parcels_farm_id ON parcels(farm_id);
CREATE INDEX idx_harvest_records_parcel_id ON harvest_records(parcel_id);
CREATE INDEX idx_harvest_records_campaign ON harvest_records(campaign_year);
