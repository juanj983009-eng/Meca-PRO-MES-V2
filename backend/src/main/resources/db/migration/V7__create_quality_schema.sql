-- =============================================================================
-- Meca-PRO MES V2 — Migration V7: Calidad y Ensayos (Quality / Inspections / Rework / Scrap)
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Inspecciones de Calidad (QualityInspection)
-- -----------------------------------------------------------------------------

CREATE TABLE app.quality_inspections (
    id UUID PRIMARY KEY,
    hp_id UUID NOT NULL REFERENCES app.hps(id) ON DELETE RESTRICT,
    last_execution_id UUID NOT NULL REFERENCES app.operation_executions(id) ON DELETE RESTRICT,
    rework_cycle_id UUID, -- FK agregada tras crear app.rework_cycles
    inspection_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    result VARCHAR(32),
    inspected_qty NUMERIC(14,3),
    conforming_qty NUMERIC(14,3),
    nonconforming_qty NUMERIC(14,3),
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    inspector_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    observations VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_quality_inspections_type CHECK (inspection_type IN ('FINAL', 'REWORK_REINSPECTION')),
    CONSTRAINT chk_quality_inspections_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT chk_quality_inspections_result CHECK (result IS NULL OR result IN ('CONFORMING', 'PARTIALLY_CONFORMING', 'NON_CONFORMING')),

    -- Consistencia de completitud:
    -- IN_PROGRESS: result, cantidades y completed_at deben ser nulos.
    -- COMPLETED: result, cantidades y completed_at deben ser no nulos,
    -- con inspected_qty > 0, conforming_qty >= 0, nonconforming_qty >= 0,
    -- inspected_qty = conforming_qty + nonconforming_qty y completed_at >= started_at.
    CONSTRAINT chk_quality_inspections_completion_consistency CHECK (
        (status = 'IN_PROGRESS' AND result IS NULL AND inspected_qty IS NULL AND conforming_qty IS NULL AND nonconforming_qty IS NULL AND completed_at IS NULL)
        OR
        (status = 'COMPLETED' AND result IS NOT NULL AND inspected_qty IS NOT NULL AND conforming_qty IS NOT NULL AND nonconforming_qty IS NOT NULL AND completed_at IS NOT NULL
         AND inspected_qty > 0 AND conforming_qty >= 0 AND nonconforming_qty >= 0
         AND inspected_qty = conforming_qty + nonconforming_qty
         AND completed_at >= started_at)
    )
);

-- Índice único parcial: como máximo una inspección en curso (IN_PROGRESS) por HP
CREATE UNIQUE INDEX uq_quality_inspections_active_hp
    ON app.quality_inspections (hp_id)
    WHERE status = 'IN_PROGRESS';

CREATE INDEX idx_quality_inspections_hp_status
    ON app.quality_inspections (hp_id, status);

CREATE INDEX idx_quality_inspections_last_execution
    ON app.quality_inspections (last_execution_id);

-- -----------------------------------------------------------------------------
-- 2. Mediciones y Ensayos de Calidad (QualityMeasurement)
-- -----------------------------------------------------------------------------

CREATE TABLE app.quality_measurements (
    id UUID PRIMARY KEY,
    inspection_id UUID NOT NULL REFERENCES app.quality_inspections(id) ON DELETE RESTRICT,
    measurement_type VARCHAR(32) NOT NULL,
    characteristic VARCHAR(100) NOT NULL,
    nominal_value NUMERIC(14,4),
    tolerance_min NUMERIC(14,4),
    tolerance_max NUMERIC(14,4),
    measured_value NUMERIC(14,4),
    observed_value VARCHAR(200),
    conforming BOOLEAN NOT NULL,
    notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_quality_measurements_type CHECK (measurement_type IN ('NUMERIC', 'ATTRIBUTE')),
    CONSTRAINT chk_quality_measurements_characteristic_non_empty CHECK (length(trim(characteristic)) > 0),
    CONSTRAINT chk_quality_measurements_values CHECK (
        (measurement_type = 'NUMERIC' AND measured_value IS NOT NULL AND observed_value IS NULL)
        OR
        (measurement_type = 'ATTRIBUTE' AND measured_value IS NULL AND nominal_value IS NULL AND tolerance_min IS NULL AND tolerance_max IS NULL)
    )
);

CREATE INDEX idx_quality_measurements_inspection
    ON app.quality_measurements (inspection_id);

-- -----------------------------------------------------------------------------
-- 3. Liberaciones de Calidad (QualityRelease)
-- -----------------------------------------------------------------------------

CREATE TABLE app.quality_releases (
    id UUID PRIMARY KEY,
    inspection_id UUID NOT NULL REFERENCES app.quality_inspections(id) ON DELETE RESTRICT,
    hp_id UUID NOT NULL REFERENCES app.hps(id) ON DELETE RESTRICT,
    released_qty NUMERIC(14,3) NOT NULL,
    released_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    released_at TIMESTAMPTZ NOT NULL,
    notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_quality_releases_inspection UNIQUE (inspection_id),
    CONSTRAINT chk_quality_releases_qty_positive CHECK (released_qty > 0)
);

CREATE INDEX idx_quality_releases_hp
    ON app.quality_releases (hp_id);

-- -----------------------------------------------------------------------------
-- 4. No Conformidades (NonConformity)
-- -----------------------------------------------------------------------------

CREATE TABLE app.non_conformities (
    id UUID PRIMARY KEY,
    inspection_id UUID NOT NULL REFERENCES app.quality_inspections(id) ON DELETE RESTRICT,
    hp_id UUID NOT NULL REFERENCES app.hps(id) ON DELETE RESTRICT,
    affected_qty NUMERIC(14,3) NOT NULL,
    defect_code VARCHAR(32) NOT NULL,
    description VARCHAR(500) NOT NULL,
    disposition VARCHAR(32) NOT NULL,
    disposed_at TIMESTAMPTZ,
    disposed_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    created_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_non_conformities_qty_positive CHECK (affected_qty > 0),
    CONSTRAINT chk_non_conformities_defect_code CHECK (defect_code IN (
        'DIMENSION_FUERA_TOLERANCIA',
        'RUGOSIDAD_INSUFICIENTE',
        'DEFORMACION_GEOMETRICA',
        'DANO_SUPERFICIAL_GOLPE',
        'ROSCA_DEFECTUOSA',
        'REBABAS_CONTAMINACION',
        'POROSIDAD_MATERIAL',
        'OTRO'
    )),
    CONSTRAINT chk_non_conformities_disposition CHECK (disposition IN ('PENDING', 'REWORK', 'SCRAP')),
    CONSTRAINT chk_non_conformities_description_non_empty CHECK (length(trim(description)) > 0),
    CONSTRAINT chk_non_conformities_disposition_consistency CHECK (
        (disposition = 'PENDING' AND disposed_at IS NULL AND disposed_by_user_id IS NULL)
        OR
        (disposition IN ('REWORK', 'SCRAP') AND disposed_at IS NOT NULL AND disposed_by_user_id IS NOT NULL AND disposed_at >= created_at)
    )
);

CREATE INDEX idx_non_conformities_inspection
    ON app.non_conformities (inspection_id);

CREATE INDEX idx_non_conformities_hp
    ON app.non_conformities (hp_id);

-- -----------------------------------------------------------------------------
-- 5. Ciclos de Reproceso (ReworkCycle)
-- -----------------------------------------------------------------------------

CREATE TABLE app.rework_cycles (
    id UUID PRIMARY KEY,
    non_conformity_id UUID NOT NULL REFERENCES app.non_conformities(id) ON DELETE RESTRICT,
    hp_id UUID NOT NULL REFERENCES app.hps(id) ON DELETE RESTRICT,
    rework_qty NUMERIC(14,3) NOT NULL,
    cycle_number INTEGER NOT NULL,
    created_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_rework_cycles_nc UNIQUE (non_conformity_id),
    CONSTRAINT chk_rework_cycles_qty_positive CHECK (rework_qty > 0),
    CONSTRAINT chk_rework_cycles_cycle_positive CHECK (cycle_number > 0)
);

CREATE INDEX idx_rework_cycles_hp
    ON app.rework_cycles (hp_id);

-- -----------------------------------------------------------------------------
-- 6. Registros de Desecho (ScrapRecord)
-- -----------------------------------------------------------------------------

CREATE TABLE app.scrap_records (
    id UUID PRIMARY KEY,
    non_conformity_id UUID NOT NULL REFERENCES app.non_conformities(id) ON DELETE RESTRICT,
    hp_id UUID NOT NULL REFERENCES app.hps(id) ON DELETE RESTRICT,
    scrap_qty NUMERIC(14,3) NOT NULL,
    reason_code VARCHAR(50) NOT NULL,
    notes VARCHAR(500),
    scrapped_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_scrap_records_nc UNIQUE (non_conformity_id),
    CONSTRAINT chk_scrap_records_qty_positive CHECK (scrap_qty > 0),
    CONSTRAINT chk_scrap_records_reason_non_empty CHECK (length(trim(reason_code)) > 0)
);

CREATE INDEX idx_scrap_records_hp
    ON app.scrap_records (hp_id);

-- -----------------------------------------------------------------------------
-- 7. Extensión de app.operations con rework_cycle_id
-- -----------------------------------------------------------------------------

ALTER TABLE app.operations
    ADD COLUMN rework_cycle_id UUID REFERENCES app.rework_cycles(id) ON DELETE RESTRICT;

-- Invariante relacional: 1 ReworkCycle genera como máximo 1 Operación de reproceso
CREATE UNIQUE INDEX uq_operations_rework_cycle
    ON app.operations (rework_cycle_id)
    WHERE rework_cycle_id IS NOT NULL;

-- -----------------------------------------------------------------------------
-- 8. Clave Foránea de Reinspección en app.quality_inspections
-- -----------------------------------------------------------------------------

ALTER TABLE app.quality_inspections
    ADD CONSTRAINT fk_quality_inspections_rework_cycle
    FOREIGN KEY (rework_cycle_id) REFERENCES app.rework_cycles(id) ON DELETE RESTRICT;

CREATE INDEX idx_quality_inspections_rework_cycle
    ON app.quality_inspections (rework_cycle_id)
    WHERE rework_cycle_id IS NOT NULL;
