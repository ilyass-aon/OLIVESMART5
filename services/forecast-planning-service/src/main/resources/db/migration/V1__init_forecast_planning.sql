CREATE TABLE yield_forecasts (
    id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL,
    campaign_year INTEGER NOT NULL,
    forecast_date DATE NOT NULL,
    horizon_months INTEGER NOT NULL,
    feature_set_id UUID NOT NULL,
    country VARCHAR(80),
    status VARCHAR(20) NOT NULL CHECK (status IN ('EN_ATTENTE', 'TERMINE', 'ECHEC')),
    predicted_yield_kg_ha DOUBLE PRECISION,
    baseline_y1_kg_ha DOUBLE PRECISION,
    lower_bound_90 DOUBLE PRECISION,
    upper_bound_90 DOUBLE PRECISION,
    shap_values_json JSONB,
    warnings_json JSONB,
    model_version VARCHAR(64),
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ
);

CREATE TABLE harvest_plans (
    id UUID PRIMARY KEY,
    parcel_id UUID NOT NULL,
    campaign_year INTEGER NOT NULL,
    forecast_id UUID NOT NULL REFERENCES yield_forecasts(id),
    area_ha DOUBLE PRECISION NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (parcel_id, campaign_year)
);

CREATE TABLE harvest_scenarios (
    id UUID PRIMARY KEY,
    plan_id UUID NOT NULL REFERENCES harvest_plans(id) ON DELETE CASCADE,
    scenario_type VARCHAR(20) NOT NULL CHECK (scenario_type IN ('PRUDENT', 'MEDIAN', 'OPTIMISTE')),
    yield_kg_ha DOUBLE PRECISION NOT NULL,
    estimated_kg DOUBLE PRECISION NOT NULL,
    estimated_workers INTEGER NOT NULL,
    estimated_days INTEGER NOT NULL,
    logistics_notes TEXT
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    user_id UUID,
    parcel_id UUID NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    title VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    idempotency_key VARCHAR(120) UNIQUE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_forecasts_parcel_year ON yield_forecasts(parcel_id, campaign_year);
CREATE INDEX idx_plans_campaign ON harvest_plans(campaign_year);
CREATE INDEX idx_notifications_parcel ON notifications(parcel_id);
