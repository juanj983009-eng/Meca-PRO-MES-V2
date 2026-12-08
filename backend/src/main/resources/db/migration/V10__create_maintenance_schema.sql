-- =============================================================================
-- Meca-PRO MES V2 — Migration V10: Mantenimiento Industrial (Maintenance)
-- =============================================================================
-- Autoridad: ADR-013, 2026-09-23-phase-10-maintenance.md
-- Tablas creadas:
--   1. app.maintenance_failure_reports
--   2. app.maintenance_interventions
--   3. app.maintenance_machine_releases
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Reportes de Falla Correctiva (app.maintenance_failure_reports)
-- -----------------------------------------------------------------------------
CREATE TABLE app.maintenance_failure_reports (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    area_id UUID REFERENCES app.areas(id) ON DELETE RESTRICT,
    workstation_id UUID REFERENCES app.workstations(id) ON DELETE RESTRICT,
    machine_id UUID NOT NULL REFERENCES app.machines(id) ON DELETE RESTRICT,
    operation_execution_id UUID REFERENCES app.operation_executions(id) ON DELETE RESTRICT,
    downtime_event_id UUID REFERENCES app.downtime_events(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL UNIQUE,
    symptom_description VARCHAR(500) NOT NULL,
    category VARCHAR(32) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    requires_machine_blocking BOOLEAN NOT NULL DEFAULT TRUE,
    reported_at TIMESTAMPTZ NOT NULL,
    reported_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    reported_by_worker_id UUID REFERENCES app.workers(id) ON DELETE RESTRICT,
    acknowledged_at TIMESTAMPTZ,
    acknowledged_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    assigned_to_worker_id UUID REFERENCES app.workers(id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ,
    assigned_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    resolved_at TIMESTAMPTZ,
    resolved_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    closed_at TIMESTAMPTZ,
    closed_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    cancellation_reason VARCHAR(500),
    cancelled_at TIMESTAMPTZ,
    cancelled_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_mfr_category CHECK (category IN (
        'MECANICA', 'ELECTRICA', 'HIDRAULICA', 'NEUMATICA', 'CONTROL',
        'LUBRICACION', 'REFRIGERACION', 'SEGURIDAD', 'DESCONOCIDA', 'OTRA'
    )),
    CONSTRAINT chk_mfr_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_mfr_status CHECK (status IN (
        'REPORTED', 'ACKNOWLEDGED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED', 'CANCELLED'
    )),
    CONSTRAINT chk_mfr_cancellation CHECK (
        status != 'CANCELLED' OR (
            cancellation_reason IS NOT NULL
            AND length(trim(cancellation_reason)) >= 5
            AND cancelled_at IS NOT NULL
            AND cancelled_by_user_id IS NOT NULL
        )
    )
);

CREATE UNIQUE INDEX uq_maintenance_active_blocking_machine
ON app.maintenance_failure_reports (machine_id)
WHERE status NOT IN ('RESOLVED', 'CLOSED', 'CANCELLED') AND requires_machine_blocking = TRUE;

CREATE INDEX idx_mfr_company_plant_status ON app.maintenance_failure_reports (company_id, plant_id, status);
CREATE INDEX idx_mfr_machine_id ON app.maintenance_failure_reports (machine_id);
CREATE INDEX idx_mfr_execution_id ON app.maintenance_failure_reports (operation_execution_id);

-- -----------------------------------------------------------------------------
-- 2. Intervenciones Técnicas (app.maintenance_interventions)
-- -----------------------------------------------------------------------------
CREATE TABLE app.maintenance_interventions (
    id UUID PRIMARY KEY,
    failure_report_id UUID NOT NULL REFERENCES app.maintenance_failure_reports(id) ON DELETE RESTRICT,
    machine_id UUID NOT NULL REFERENCES app.machines(id) ON DELETE RESTRICT,
    technician_worker_id UUID NOT NULL REFERENCES app.workers(id) ON DELETE RESTRICT,
    technician_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ,
    diagnosis VARCHAR(1000),
    actions_performed VARCHAR(1000),
    observations VARCHAR(500),
    result VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_mi_result CHECK (result IN ('IN_PROGRESS', 'SUCCESSFUL', 'INCOMPLETE', 'UNRESOLVED')),
    CONSTRAINT chk_mi_completion CHECK (
        result = 'IN_PROGRESS' OR ended_at IS NOT NULL
    ),
    CONSTRAINT chk_mi_successful CHECK (
        result != 'SUCCESSFUL' OR (diagnosis IS NOT NULL AND actions_performed IS NOT NULL)
    )
);

CREATE UNIQUE INDEX uq_maintenance_active_intervention
ON app.maintenance_interventions (failure_report_id)
WHERE result = 'IN_PROGRESS';

CREATE INDEX idx_mi_failure_report_id ON app.maintenance_interventions (failure_report_id);
CREATE INDEX idx_mi_technician ON app.maintenance_interventions (technician_worker_id);

-- -----------------------------------------------------------------------------
-- 3. Liberación Formal de Máquinas (app.maintenance_machine_releases)
-- -----------------------------------------------------------------------------
CREATE TABLE app.maintenance_machine_releases (
    id UUID PRIMARY KEY,
    failure_report_id UUID NOT NULL REFERENCES app.maintenance_failure_reports(id) ON DELETE RESTRICT UNIQUE,
    machine_id UUID NOT NULL REFERENCES app.machines(id) ON DELETE RESTRICT,
    released_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    released_at TIMESTAMPTZ NOT NULL,
    verification_notes VARCHAR(1000) NOT NULL,
    observations VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_mmr_notes CHECK (length(trim(verification_notes)) >= 10)
);

CREATE INDEX idx_mmr_machine_id ON app.maintenance_machine_releases (machine_id);

-- -----------------------------------------------------------------------------
-- 4. Disparadores de actualización de timestamp (updated_at)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION app.set_maintenance_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_mfr_updated_at
BEFORE UPDATE ON app.maintenance_failure_reports
FOR EACH ROW EXECUTE FUNCTION app.set_maintenance_updated_at();

CREATE TRIGGER trg_mi_updated_at
BEFORE UPDATE ON app.maintenance_interventions
FOR EACH ROW EXECUTE FUNCTION app.set_maintenance_updated_at();

CREATE TRIGGER trg_mmr_updated_at
BEFORE UPDATE ON app.maintenance_machine_releases
FOR EACH ROW EXECUTE FUNCTION app.set_maintenance_updated_at();
