-- =============================================================================
-- Meca-PRO MES V2 — Migration V3: Órdenes de Trabajo, HPs y Operaciones
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Clientes
-- -----------------------------------------------------------------------------

CREATE TABLE app.customers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(255) NOT NULL,
    tax_id VARCHAR(32),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_customers_company_code UNIQUE (company_id, code),
    CONSTRAINT chk_customers_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- -----------------------------------------------------------------------------
-- 2. Órdenes de Trabajo (Work Orders / OT)
-- -----------------------------------------------------------------------------

CREATE TABLE app.work_orders (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    customer_id UUID REFERENCES app.customers(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    origin VARCHAR(32) NOT NULL,
    customer_reference VARCHAR(64),
    description TEXT NOT NULL,
    requested_qty NUMERIC(14,3) NOT NULL,
    unit_of_measure VARCHAR(16) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    required_date DATE,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    cancellation_reason VARCHAR(255),
    cancelled_at TIMESTAMPTZ,
    created_by UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_work_orders_company_code UNIQUE (company_id, code),
    CONSTRAINT chk_work_orders_origin CHECK (origin IN ('EXTERNAL', 'INTERNAL', 'REWORK', 'WARRANTY')),
    CONSTRAINT chk_work_orders_status CHECK (status IN ('DRAFT', 'CONFIRMED', 'IN_PRODUCTION', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_work_orders_requested_qty_positive CHECK (requested_qty > 0)
);

CREATE INDEX idx_work_orders_plant_status ON app.work_orders (plant_id, status);
CREATE INDEX idx_work_orders_customer ON app.work_orders (customer_id);

-- -----------------------------------------------------------------------------
-- 3. HPs — unidades trazables dentro de WorkOrder
-- -----------------------------------------------------------------------------

CREATE TABLE app.hps (
    id UUID PRIMARY KEY,
    work_order_id UUID NOT NULL REFERENCES app.work_orders(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    sequence_in_order INTEGER NOT NULL,
    planned_qty NUMERIC(14,3) NOT NULL,
    unit_of_measure VARCHAR(16) NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    priority_reason VARCHAR(255),
    priority_changed_at TIMESTAMPTZ,
    priority_changed_by UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    status VARCHAR(32) NOT NULL DEFAULT 'PLANNED',
    description VARCHAR(255),
    cancellation_reason VARCHAR(255),
    cancelled_at TIMESTAMPTZ,
    created_by UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_hps_work_order_code UNIQUE (work_order_id, code),
    CONSTRAINT uq_hps_work_order_sequence UNIQUE (work_order_id, sequence_in_order),
    CONSTRAINT chk_hps_priority CHECK (priority IN ('CRITICAL', 'HIGH', 'NORMAL', 'LOW')),
    CONSTRAINT chk_hps_status CHECK (status IN ('PLANNED', 'IN_PRODUCTION', 'PRODUCTION_COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_hps_sequence_positive CHECK (sequence_in_order > 0),
    CONSTRAINT chk_hps_planned_qty_positive CHECK (planned_qty > 0)
);

CREATE INDEX idx_hps_work_order_status ON app.hps (work_order_id, status);
CREATE INDEX idx_hps_priority ON app.hps (priority);

-- -----------------------------------------------------------------------------
-- 4. Operaciones
-- -----------------------------------------------------------------------------

CREATE TABLE app.operations (
    id UUID PRIMARY KEY,
    hp_id UUID NOT NULL REFERENCES app.hps(id) ON DELETE RESTRICT,
    sequence_no INTEGER NOT NULL,
    code VARCHAR(32) NOT NULL,
    operation_type VARCHAR(32) NOT NULL,
    description VARCHAR(255) NOT NULL,
    estimated_duration_minutes INTEGER,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    cancellation_reason VARCHAR(255),
    cancelled_at TIMESTAMPTZ,
    created_by UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_operations_hp_sequence UNIQUE (hp_id, sequence_no),
    CONSTRAINT uq_operations_hp_code UNIQUE (hp_id, code),
    CONSTRAINT chk_operations_status CHECK (status IN ('PENDING', 'READY', 'SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'BLOCKED', 'CANCELLED')),
    CONSTRAINT chk_operations_sequence_positive CHECK (sequence_no > 0),
    CONSTRAINT chk_operations_duration_positive CHECK (estimated_duration_minutes IS NULL OR estimated_duration_minutes > 0)
);

CREATE INDEX idx_operations_status ON app.operations (status);

-- -----------------------------------------------------------------------------
-- 5. Requerimientos de Capacidades por Operación (M:N)
-- -----------------------------------------------------------------------------

CREATE TABLE app.operation_required_capabilities (
    operation_id UUID NOT NULL REFERENCES app.operations(id) ON DELETE CASCADE,
    capability_id UUID NOT NULL REFERENCES app.capabilities(id) ON DELETE RESTRICT,
    PRIMARY KEY (operation_id, capability_id)
);

CREATE INDEX idx_op_req_cap_cap_id ON app.operation_required_capabilities (capability_id);
