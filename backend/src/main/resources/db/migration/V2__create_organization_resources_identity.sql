-- =============================================================================
-- Meca-PRO MES V2 — Migration V2: Organización, Recursos e Identidad
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Organización
-- -----------------------------------------------------------------------------

CREATE TABLE app.companies (
    id UUID PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    tax_id VARCHAR(50),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE app.plants (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id),
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    location VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVA',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_plants_company_code UNIQUE (company_id, code),
    CONSTRAINT chk_plants_status CHECK (status IN ('ACTIVA', 'INACTIVA'))
);

CREATE TABLE app.areas (
    id UUID PRIMARY KEY,
    plant_id UUID NOT NULL REFERENCES app.plants(id),
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    area_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVA',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_areas_plant_code UNIQUE (plant_id, code),
    CONSTRAINT chk_areas_status CHECK (status IN ('ACTIVA', 'INACTIVA'))
);

CREATE TABLE app.workstations (
    id UUID PRIMARY KEY,
    area_id UUID NOT NULL REFERENCES app.areas(id),
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    workstation_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVA',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_workstations_area_code UNIQUE (area_id, code),
    CONSTRAINT chk_workstations_status CHECK (status IN ('ACTIVA', 'INACTIVA', 'BLOQUEADA'))
);

CREATE TABLE app.shifts (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id),
    code VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_shifts_company_code UNIQUE (company_id, code)
);

-- -----------------------------------------------------------------------------
-- 2. Recursos (Máquinas, Capacidades, Dispositivos)
-- -----------------------------------------------------------------------------

CREATE TABLE app.capabilities (
    id UUID PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE app.machines (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id),
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    machine_type VARCHAR(50) NOT NULL,
    manufacturer VARCHAR(100),
    model VARCHAR(100),
    serial_number VARCHAR(100),
    operational_status VARCHAR(30) NOT NULL DEFAULT 'OPERATIVA',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_machines_company_code UNIQUE (company_id, code),
    CONSTRAINT chk_machines_operational_status CHECK (
        operational_status IN ('OPERATIVA', 'EN_PRODUCCION', 'DETENIDA', 'MANTENIMIENTO', 'FUERA_DE_SERVICIO')
    )
);

CREATE TABLE app.machine_capabilities (
    machine_id UUID NOT NULL REFERENCES app.machines(id) ON DELETE CASCADE,
    capability_id UUID NOT NULL REFERENCES app.capabilities(id) ON DELETE CASCADE,
    PRIMARY KEY (machine_id, capability_id)
);

CREATE TABLE app.workstation_capabilities (
    workstation_id UUID NOT NULL REFERENCES app.workstations(id) ON DELETE CASCADE,
    capability_id UUID NOT NULL REFERENCES app.capabilities(id) ON DELETE CASCADE,
    PRIMARY KEY (workstation_id, capability_id)
);

CREATE TABLE app.machine_assignments (
    id UUID PRIMARY KEY,
    machine_id UUID NOT NULL REFERENCES app.machines(id),
    workstation_id UUID NOT NULL REFERENCES app.workstations(id),
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to TIMESTAMPTZ,
    reason TEXT,
    assigned_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_machine_assignment_dates CHECK (valid_to IS NULL OR valid_to >= valid_from)
);

-- Invariantes de exclusividad activa para MachineAssignment (Opción A)
CREATE UNIQUE INDEX uq_machine_assignments_active_machine 
    ON app.machine_assignments (machine_id) 
    WHERE valid_to IS NULL;

CREATE UNIQUE INDEX uq_machine_assignments_active_workstation 
    ON app.machine_assignments (workstation_id) 
    WHERE valid_to IS NULL;

CREATE TABLE app.devices (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id),
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    device_type VARCHAR(30) NOT NULL DEFAULT 'TABLET',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    token_hash VARCHAR(64),
    last_seen_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_devices_company_code UNIQUE (company_id, code),
    CONSTRAINT chk_devices_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'REVOKED'))
);

CREATE UNIQUE INDEX uq_devices_token_hash 
    ON app.devices (token_hash) 
    WHERE token_hash IS NOT NULL;

CREATE TABLE app.device_assignments (
    id UUID PRIMARY KEY,
    device_id UUID NOT NULL REFERENCES app.devices(id),
    workstation_id UUID NOT NULL REFERENCES app.workstations(id),
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to TIMESTAMPTZ,
    reason TEXT,
    assigned_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_device_assignment_dates CHECK (valid_to IS NULL OR valid_to >= valid_from)
);

-- Invariantes de exclusividad activa para DeviceAssignment
CREATE UNIQUE INDEX uq_device_assignments_active_device 
    ON app.device_assignments (device_id) 
    WHERE valid_to IS NULL;

CREATE UNIQUE INDEX uq_device_assignments_active_workstation 
    ON app.device_assignments (workstation_id) 
    WHERE valid_to IS NULL;

-- -----------------------------------------------------------------------------
-- 3. Identidad, Roles, Permisos y Scopes
-- -----------------------------------------------------------------------------

CREATE TABLE app.workers (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id),
    employee_code VARCHAR(30) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    document_number VARCHAR(50),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_workers_company_code UNIQUE (company_id, employee_code)
);

CREATE TABLE app.users (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id),
    worker_id UUID REFERENCES app.workers(id),
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED'))
);

CREATE TABLE app.roles (
    id UUID PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE app.permissions (
    id UUID PRIMARY KEY,
    code VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    module VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE app.role_permissions (
    role_id UUID NOT NULL REFERENCES app.roles(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES app.permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE app.user_roles (
    user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES app.roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE app.user_scopes (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE CASCADE,
    scope_type VARCHAR(20) NOT NULL,
    company_id UUID REFERENCES app.companies(id) ON DELETE CASCADE,
    plant_id UUID REFERENCES app.plants(id) ON DELETE CASCADE,
    area_id UUID REFERENCES app.areas(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_user_scopes_type CHECK (scope_type IN ('COMPANY', 'PLANT', 'AREA')),
    CONSTRAINT chk_scope_reference CHECK (
        (scope_type = 'COMPANY' AND company_id IS NOT NULL AND plant_id IS NULL AND area_id IS NULL) OR
        (scope_type = 'PLANT'   AND company_id IS NULL AND plant_id IS NOT NULL AND area_id IS NULL) OR
        (scope_type = 'AREA'    AND company_id IS NULL AND plant_id IS NULL AND area_id IS NOT NULL)
    )
);

CREATE UNIQUE INDEX uq_user_scope_company 
    ON app.user_scopes (user_id, company_id) 
    WHERE scope_type = 'COMPANY';

CREATE UNIQUE INDEX uq_user_scope_plant 
    ON app.user_scopes (user_id, plant_id) 
    WHERE scope_type = 'PLANT';

CREATE UNIQUE INDEX uq_user_scope_area 
    ON app.user_scopes (user_id, area_id) 
    WHERE scope_type = 'AREA';
