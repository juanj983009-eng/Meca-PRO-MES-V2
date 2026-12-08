-- =============================================================================
-- Meca-PRO MES V2 — Migration V9: Sistemas Integrados de Gestión (SIG)
-- =============================================================================
-- Autoridad: ADR-012, 2026-09-22-phase-9-sig.md
-- Tablas creadas (exactamente 8):
--   1. app.sig_events
--   2. app.sig_corrective_actions
--   3. app.sig_risk_assessments
--   4. app.sig_risk_assessment_items
--   5. app.sig_ppe_definitions
--   6. app.sig_ppe_assignments
--   7. app.sig_waste_types
--   8. app.sig_waste_records
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Seguridad Industrial: Eventos (app.sig_events)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_events (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    area_id UUID REFERENCES app.areas(id) ON DELETE RESTRICT,
    workstation_id UUID REFERENCES app.workstations(id) ON DELETE RESTRICT,
    machine_id UUID REFERENCES app.machines(id) ON DELETE RESTRICT,
    affected_worker_id UUID REFERENCES app.workers(id) ON DELETE RESTRICT,
    reported_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    investigated_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    type VARCHAR(32) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    reported_at TIMESTAMPTZ NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    immediate_action TEXT,
    investigation_notes TEXT,
    closed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sig_events_type CHECK (type IN (
        'INCIDENT', 'ACCIDENT', 'UNSAFE_ACT', 'UNSAFE_CONDITION', 'SAFETY_OBSERVATION'
    )),
    CONSTRAINT chk_sig_events_severity CHECK (severity IN (
        'LOW', 'MEDIUM', 'HIGH', 'CRITICAL'
    )),
    CONSTRAINT chk_sig_events_status CHECK (status IN (
        'REPORTED', 'UNDER_INVESTIGATION', 'ACTIONS_PENDING', 'CLOSED', 'DISMISSED'
    ))
);

CREATE INDEX idx_sig_events_company_status ON app.sig_events (company_id, status);
CREATE INDEX idx_sig_events_plant_status ON app.sig_events (plant_id, status);
CREATE INDEX idx_sig_events_area_status ON app.sig_events (area_id, status);
CREATE INDEX idx_sig_events_occurred_at ON app.sig_events (occurred_at DESC);
CREATE INDEX idx_sig_events_type ON app.sig_events (type);

-- -----------------------------------------------------------------------------
-- 2. Seguridad Industrial: Acciones Correctivas (app.sig_corrective_actions)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_corrective_actions (
    id UUID PRIMARY KEY,
    event_id UUID NOT NULL REFERENCES app.sig_events(id) ON DELETE RESTRICT,
    description TEXT NOT NULL,
    responsible_worker_id UUID REFERENCES app.workers(id) ON DELETE RESTRICT,
    assigned_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    due_date DATE,
    status VARCHAR(20) NOT NULL,
    completed_at TIMESTAMPTZ,
    verified_at TIMESTAMPTZ,
    verified_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    verification_notes TEXT,
    cancellation_reason TEXT,
    cancelled_at TIMESTAMPTZ,
    cancelled_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sig_actions_status CHECK (status IN (
        'PENDING', 'IN_PROGRESS', 'COMPLETED', 'VERIFIED', 'CANCELLED'
    )),
    CONSTRAINT chk_sig_actions_verified CHECK (
        status != 'VERIFIED' OR (verified_at IS NOT NULL AND verified_by_user_id IS NOT NULL)
    ),
    CONSTRAINT chk_sig_actions_cancelled CHECK (
        status != 'CANCELLED' OR (cancellation_reason IS NOT NULL AND cancelled_at IS NOT NULL AND cancelled_by_user_id IS NOT NULL)
    )
);

CREATE INDEX idx_sig_actions_event ON app.sig_corrective_actions (event_id);
CREATE INDEX idx_sig_actions_status ON app.sig_corrective_actions (status);

-- -----------------------------------------------------------------------------
-- 3. Matriz IPERC: Encabezado de Evaluación (app.sig_risk_assessments)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_risk_assessments (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    area_id UUID REFERENCES app.areas(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    revision_number INT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL,
    effective_from DATE,
    approved_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    activated_at TIMESTAMPTZ,
    created_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sig_assessments_status CHECK (status IN (
        'DRAFT', 'ACTIVE', 'SUPERSEDED', 'ARCHIVED'
    )),
    CONSTRAINT chk_sig_assessments_revision CHECK (revision_number >= 1),
    CONSTRAINT uq_sig_assessments_identity UNIQUE NULLS NOT DISTINCT (
        company_id, plant_id, area_id, code, revision_number
    )
);

CREATE INDEX idx_sig_assessments_company_plant ON app.sig_risk_assessments (company_id, plant_id);
CREATE INDEX idx_sig_assessments_status ON app.sig_risk_assessments (status);

-- Unicidad parcial: Máximo UNA versión ACTIVE por identidad lógica (company, plant, area, code)
CREATE UNIQUE INDEX idx_sig_assessments_one_active ON app.sig_risk_assessments (
    company_id, plant_id, COALESCE(area_id, '00000000-0000-0000-0000-000000000000'::uuid), code
) WHERE status = 'ACTIVE';

-- -----------------------------------------------------------------------------
-- 4. Matriz IPERC: Detalle de Ítems (app.sig_risk_assessment_items)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_risk_assessment_items (
    id UUID PRIMARY KEY,
    assessment_id UUID NOT NULL REFERENCES app.sig_risk_assessments(id) ON DELETE RESTRICT,
    sequence_no INT NOT NULL,
    process_name VARCHAR(150) NOT NULL,
    activity VARCHAR(150) NOT NULL,
    routine BOOLEAN NOT NULL DEFAULT TRUE,
    hazard VARCHAR(255) NOT NULL,
    risk VARCHAR(255) NOT NULL,
    existing_controls TEXT NOT NULL,
    proposed_controls TEXT,
    probability INT NOT NULL,
    severity INT NOT NULL,
    risk_score INT NOT NULL,
    risk_level VARCHAR(20) NOT NULL,
    responsible_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_sig_risk_items_sequence UNIQUE (assessment_id, sequence_no),
    CONSTRAINT chk_sig_risk_items_sequence CHECK (sequence_no > 0),
    CONSTRAINT chk_sig_risk_items_probability CHECK (probability BETWEEN 1 AND 5),
    CONSTRAINT chk_sig_risk_items_severity CHECK (severity BETWEEN 1 AND 5),
    CONSTRAINT chk_sig_risk_items_score_calc CHECK (risk_score = probability * severity),
    CONSTRAINT chk_sig_risk_items_level CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_sig_risk_items_bands CHECK (
        (risk_score BETWEEN 1 AND 4 AND risk_level = 'LOW') OR
        (risk_score BETWEEN 5 AND 9 AND risk_level = 'MEDIUM') OR
        (risk_score BETWEEN 10 AND 16 AND risk_level = 'HIGH') OR
        (risk_score BETWEEN 17 AND 25 AND risk_level = 'CRITICAL')
    )
);

CREATE INDEX idx_sig_risk_items_assessment ON app.sig_risk_assessment_items (assessment_id);

-- -----------------------------------------------------------------------------
-- 5. Gestión de EPP: Definiciones (app.sig_ppe_definitions)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_ppe_definitions (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    item_id UUID NOT NULL REFERENCES app.items(id) ON DELETE RESTRICT,
    replacement_days INT,
    requires_return BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_sig_ppe_definitions_company_item UNIQUE (company_id, item_id),
    CONSTRAINT chk_sig_ppe_definitions_replacement_days CHECK (replacement_days IS NULL OR replacement_days > 0)
);

CREATE INDEX idx_sig_ppe_definitions_company ON app.sig_ppe_definitions (company_id);
CREATE INDEX idx_sig_ppe_definitions_item ON app.sig_ppe_definitions (item_id);

-- -----------------------------------------------------------------------------
-- 6. Gestión de EPP: Asignaciones y Custodia (app.sig_ppe_assignments)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_ppe_assignments (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    worker_id UUID NOT NULL REFERENCES app.workers(id) ON DELETE RESTRICT,
    ppe_definition_id UUID NOT NULL REFERENCES app.sig_ppe_definitions(id) ON DELETE RESTRICT,
    item_id UUID NOT NULL REFERENCES app.items(id) ON DELETE RESTRICT,
    warehouse_movement_id UUID NOT NULL REFERENCES app.inventory_movements(id) ON DELETE RESTRICT,
    quantity NUMERIC(14,3) NOT NULL,
    delivered_at TIMESTAMPTZ NOT NULL,
    expires_at DATE,
    delivered_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sig_ppe_assignments_status CHECK (status IN ('ACTIVE', 'RETURNED', 'REPLACED')),
    CONSTRAINT chk_sig_ppe_assignments_quantity CHECK (quantity > 0),
    CONSTRAINT uq_sig_ppe_assignments_movement UNIQUE (warehouse_movement_id)
);

CREATE INDEX idx_sig_ppe_assignments_worker ON app.sig_ppe_assignments (worker_id, status);
CREATE INDEX idx_sig_ppe_assignments_expires_at ON app.sig_ppe_assignments (expires_at);
CREATE INDEX idx_sig_ppe_assignments_company ON app.sig_ppe_assignments (company_id);

-- -----------------------------------------------------------------------------
-- 7. Gestión de Residuos: Catálogo de Tipos (app.sig_waste_types)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_waste_types (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    hazardous BOOLEAN NOT NULL,
    unit_of_measure VARCHAR(16) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_sig_waste_types_company_code UNIQUE (company_id, code)
);

CREATE INDEX idx_sig_waste_types_company ON app.sig_waste_types (company_id);

-- -----------------------------------------------------------------------------
-- 8. Gestión de Residuos: Bitácora de Registros (app.sig_waste_records)
-- -----------------------------------------------------------------------------
CREATE TABLE app.sig_waste_records (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    area_id UUID REFERENCES app.areas(id) ON DELETE RESTRICT,
    waste_type_id UUID NOT NULL REFERENCES app.sig_waste_types(id) ON DELETE RESTRICT,
    quantity NUMERIC(14,3) NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    recorded_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    disposed_at TIMESTAMPTZ,
    disposed_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    cancellation_reason VARCHAR(500),
    cancelled_at TIMESTAMPTZ,
    cancelled_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    notes TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'GENERATED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sig_waste_records_status CHECK (status IN ('GENERATED', 'DISPOSED', 'CANCELLED')),
    CONSTRAINT chk_sig_waste_records_quantity CHECK (quantity > 0),
    CONSTRAINT chk_sig_waste_records_disposed CHECK (
        status != 'DISPOSED' OR (disposed_at IS NOT NULL AND disposed_by_user_id IS NOT NULL)
    ),
    CONSTRAINT chk_sig_waste_records_cancelled CHECK (
        status != 'CANCELLED' OR (cancellation_reason IS NOT NULL AND cancelled_at IS NOT NULL AND cancelled_by_user_id IS NOT NULL)
    )
);

CREATE INDEX idx_sig_waste_records_plant_status ON app.sig_waste_records (plant_id, status);
CREATE INDEX idx_sig_waste_records_recorded_at ON app.sig_waste_records (recorded_at DESC);
CREATE INDEX idx_sig_waste_records_type ON app.sig_waste_records (waste_type_id);
