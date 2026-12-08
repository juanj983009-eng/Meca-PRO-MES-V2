-- =============================================================================
-- Meca-PRO MES V2 — Migration V11: Auditoría de Acciones Sensibles
-- =============================================================================
-- Autoridad: Spec Fase 11 (2026-12-02-phase-11-machine-transfer-admin-design.md)
-- Nota de límites reales:
--   El trigger BEFORE UPDATE OR DELETE actúa como defensa en profundidad contra
--   mutaciones accidentales desde la aplicación; no protege frente al propietario
--   de la tabla (DB_USER / mecapro), superusuarios o migraciones privilegiadas.
-- =============================================================================

CREATE TABLE app.audit_logs (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID REFERENCES app.plants(id) ON DELETE RESTRICT,
    actor_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    actor_username VARCHAR(100) NOT NULL,
    action VARCHAR(64) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id UUID NOT NULL,
    summary VARCHAR(300) NOT NULL,
    metadata_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_audit_logs_company_occurred
    ON app.audit_logs (company_id, occurred_at DESC);

CREATE INDEX idx_audit_logs_company_plant_occurred
    ON app.audit_logs (company_id, plant_id, occurred_at DESC);

CREATE INDEX idx_audit_logs_entity
    ON app.audit_logs (entity_type, entity_id);

CREATE OR REPLACE FUNCTION app.prevent_audit_log_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is append-only; % is not permitted', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_logs_append_only
BEFORE UPDATE OR DELETE ON app.audit_logs
FOR EACH ROW
EXECUTE FUNCTION app.prevent_audit_log_mutation();
