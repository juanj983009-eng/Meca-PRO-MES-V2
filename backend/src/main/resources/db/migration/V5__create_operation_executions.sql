-- =============================================================================
-- Meca-PRO MES V2 — Migration V5: Ejecución Operacional (Execution / OperationExecution)
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Ampliación de Ciclo de Vida de Programación (OperationSchedule -> STARTED)
-- -----------------------------------------------------------------------------

ALTER TABLE app.operation_schedules
    DROP CONSTRAINT chk_operation_schedules_status;

ALTER TABLE app.operation_schedules
    ADD CONSTRAINT chk_operation_schedules_status
    CHECK (status IN ('SCHEDULED', 'RESCHEDULED', 'CANCELLED', 'STARTED'));

-- -----------------------------------------------------------------------------
-- 2. Tabla de Ejecuciones de Operación (OperationExecution)
-- -----------------------------------------------------------------------------

CREATE TABLE app.operation_executions (
    id UUID PRIMARY KEY,
    operation_id UUID NOT NULL REFERENCES app.operations(id) ON DELETE RESTRICT,
    operation_schedule_id UUID NOT NULL REFERENCES app.operation_schedules(id) ON DELETE RESTRICT,
    workstation_id UUID NOT NULL REFERENCES app.workstations(id) ON DELETE RESTRICT,
    machine_id UUID REFERENCES app.machines(id) ON DELETE RESTRICT,
    device_id UUID NOT NULL REFERENCES app.devices(id) ON DELETE RESTRICT,
    worker_id UUID NOT NULL REFERENCES app.workers(id) ON DELETE RESTRICT,
    user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    shift_id UUID NOT NULL REFERENCES app.shifts(id) ON DELETE RESTRICT,

    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    processed_qty NUMERIC(14,3),

    status VARCHAR(32) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    -- Unicidad total: una programación sólo puede generar una ejecución en toda su historia
    CONSTRAINT uq_op_exec_schedule_id UNIQUE (operation_schedule_id),

    -- Estados válidos en Fase 5: ejecución lineal continua
    CONSTRAINT chk_op_exec_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),

    -- Coherencia de completitud:
    -- IN_PROGRESS exige completed_at y processed_qty nulos.
    -- COMPLETED exige completed_at no nulo y processed_qty estrictamente positivo.
    CONSTRAINT chk_op_exec_completion_consistency CHECK (
        (status <> 'IN_PROGRESS' OR (completed_at IS NULL AND processed_qty IS NULL))
        AND
        (status <> 'COMPLETED' OR (completed_at IS NOT NULL AND processed_qty IS NOT NULL AND processed_qty > 0))
    ),

    -- Consistencia temporal de fin respecto a inicio
    CONSTRAINT chk_op_exec_completed_at_valid CHECK (
        completed_at IS NULL OR completed_at >= started_at
    ),

    -- Cantidad procesada estrictamente positiva si está presente
    CONSTRAINT chk_op_exec_processed_qty_positive CHECK (
        processed_qty IS NULL OR processed_qty > 0
    )
);

-- -----------------------------------------------------------------------------
-- 3. Índices Únicos Parciales de Exclusión Mutua Activa (WHERE status = 'IN_PROGRESS')
-- -----------------------------------------------------------------------------

CREATE UNIQUE INDEX uq_op_exec_active_op
    ON app.operation_executions (operation_id)
    WHERE status = 'IN_PROGRESS';

CREATE UNIQUE INDEX uq_op_exec_active_workstation
    ON app.operation_executions (workstation_id)
    WHERE status = 'IN_PROGRESS';

CREATE UNIQUE INDEX uq_op_exec_active_device
    ON app.operation_executions (device_id)
    WHERE status = 'IN_PROGRESS';

CREATE UNIQUE INDEX uq_op_exec_active_worker
    ON app.operation_executions (worker_id)
    WHERE status = 'IN_PROGRESS';

CREATE UNIQUE INDEX uq_op_exec_active_machine
    ON app.operation_executions (machine_id)
    WHERE status = 'IN_PROGRESS' AND machine_id IS NOT NULL;

-- -----------------------------------------------------------------------------
-- 4. Índices B-tree para Consultas Operativas y de Historial
-- -----------------------------------------------------------------------------

CREATE INDEX idx_op_exec_operation_status
    ON app.operation_executions (operation_id, status);

CREATE INDEX idx_op_exec_workstation_status
    ON app.operation_executions (workstation_id, status);

CREATE INDEX idx_op_exec_device_status
    ON app.operation_executions (device_id, status);

CREATE INDEX idx_op_exec_worker_status
    ON app.operation_executions (worker_id, status);

CREATE INDEX idx_op_exec_machine_status
    ON app.operation_executions (machine_id, status)
    WHERE machine_id IS NOT NULL;
