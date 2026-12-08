-- =============================================================================
-- Meca-PRO MES V2 — Migration V4: Programación Operacional (Planning / OperationSchedule)
-- =============================================================================

CREATE TABLE app.operation_schedules (
    id UUID PRIMARY KEY,
    operation_id UUID NOT NULL REFERENCES app.operations(id) ON DELETE RESTRICT,
    workstation_id UUID NOT NULL REFERENCES app.workstations(id) ON DELETE RESTRICT,
    shift_id UUID NOT NULL REFERENCES app.shifts(id) ON DELETE RESTRICT,
    previous_schedule_id UUID REFERENCES app.operation_schedules(id) ON DELETE RESTRICT,

    scheduled_date DATE NOT NULL,
    queue_position INTEGER NOT NULL,

    status VARCHAR(32) NOT NULL,

    scheduled_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    scheduled_at TIMESTAMPTZ NOT NULL,

    rescheduled_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    rescheduled_at TIMESTAMPTZ,
    reschedule_reason VARCHAR(255),

    cancelled_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    cancelled_at TIMESTAMPTZ,
    cancellation_reason VARCHAR(255),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_operation_schedules_previous_schedule UNIQUE (previous_schedule_id),
    CONSTRAINT chk_operation_schedules_no_self_ref CHECK (previous_schedule_id IS NULL OR previous_schedule_id <> id),
    CONSTRAINT chk_operation_schedules_status CHECK (status IN ('SCHEDULED', 'RESCHEDULED', 'CANCELLED')),
    CONSTRAINT chk_operation_schedules_queue_position CHECK (queue_position > 0),
    CONSTRAINT chk_operation_schedules_audit_consistency CHECK (
        status NOT IN ('SCHEDULED', 'RESCHEDULED', 'CANCELLED')
        OR
        (
            status = 'SCHEDULED'
            AND scheduled_by_user_id IS NOT NULL
            AND scheduled_at IS NOT NULL
            AND rescheduled_by_user_id IS NULL
            AND rescheduled_at IS NULL
            AND reschedule_reason IS NULL
            AND cancelled_by_user_id IS NULL
            AND cancelled_at IS NULL
            AND cancellation_reason IS NULL
        )
        OR
        (
            status = 'RESCHEDULED'
            AND scheduled_by_user_id IS NOT NULL
            AND scheduled_at IS NOT NULL
            AND rescheduled_by_user_id IS NOT NULL
            AND rescheduled_at IS NOT NULL
            AND reschedule_reason IS NOT NULL
            AND trim(reschedule_reason) <> ''
            AND cancelled_by_user_id IS NULL
            AND cancelled_at IS NULL
            AND cancellation_reason IS NULL
        )
        OR
        (
            status = 'CANCELLED'
            AND scheduled_by_user_id IS NOT NULL
            AND scheduled_at IS NOT NULL
            AND cancelled_by_user_id IS NOT NULL
            AND cancelled_at IS NOT NULL
            AND cancellation_reason IS NOT NULL
            AND trim(cancellation_reason) <> ''
            AND rescheduled_by_user_id IS NULL
            AND rescheduled_at IS NULL
            AND reschedule_reason IS NULL
        )
    )
);

-- Índices únicos parciales (estado activo SCHEDULED)
CREATE UNIQUE INDEX uq_operation_schedules_active_queue_pos
    ON app.operation_schedules (workstation_id, scheduled_date, shift_id, queue_position)
    WHERE status = 'SCHEDULED';

CREATE UNIQUE INDEX uq_operation_schedules_active_op
    ON app.operation_schedules (operation_id)
    WHERE status = 'SCHEDULED';

-- Índices B-tree para consultas de negocio
CREATE INDEX idx_operation_schedules_operation
    ON app.operation_schedules (operation_id);

CREATE INDEX idx_operation_schedules_ws_date_shift_status
    ON app.operation_schedules (workstation_id, scheduled_date, shift_id, status);

CREATE INDEX idx_operation_schedules_date_status
    ON app.operation_schedules (scheduled_date, status);
