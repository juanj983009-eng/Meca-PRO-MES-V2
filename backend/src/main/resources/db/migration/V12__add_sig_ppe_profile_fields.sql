ALTER TABLE app.sig_ppe_definitions
    ADD COLUMN IF NOT EXISTS purpose TEXT,
    ADD COLUMN IF NOT EXISTS characteristics TEXT,
    ADD COLUMN IF NOT EXISTS usage_recommendations TEXT,
    ADD COLUMN IF NOT EXISTS image_data BYTEA,
    ADD COLUMN IF NOT EXISTS image_content_type VARCHAR(64),
    ADD COLUMN IF NOT EXISTS image_filename VARCHAR(255),
    ADD COLUMN IF NOT EXISTS image_updated_at TIMESTAMPTZ;
