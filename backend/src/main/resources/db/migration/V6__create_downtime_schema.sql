-- =============================================================================
-- Meca-PRO MES V2 — Migration V6: Paradas de Producción (Downtime / Paradas)
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Catálogo de Motivos de Parada (DowntimeReason)
-- -----------------------------------------------------------------------------

CREATE TABLE app.downtime_reasons (
    id UUID PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    category VARCHAR(32) NOT NULL,
    planned BOOLEAN NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- -----------------------------------------------------------------------------
-- 2. Eventos de Parada Operacional (DowntimeEvent)
-- -----------------------------------------------------------------------------

CREATE TABLE app.downtime_events (
    id UUID PRIMARY KEY,
    operation_execution_id UUID NOT NULL REFERENCES app.operation_executions(id) ON DELETE RESTRICT,
    reason_id UUID NOT NULL REFERENCES app.downtime_reasons(id) ON DELETE RESTRICT,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ,
    duration_seconds BIGINT,
    note VARCHAR(500),
    started_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    ended_by_user_id UUID REFERENCES app.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    -- Consistencia de ciclo de vida:
    -- Si ended_at es nulo, duration_seconds y ended_by_user_id deben ser nulos.
    -- Si ended_at no es nulo, duration_seconds y ended_by_user_id deben ser no nulos,
    -- con ended_at >= started_at y duration_seconds >= 0.
    CONSTRAINT chk_downtime_event_lifecycle CHECK (
        (ended_at IS NULL AND duration_seconds IS NULL AND ended_by_user_id IS NULL)
        OR
        (ended_at IS NOT NULL AND duration_seconds IS NOT NULL AND ended_by_user_id IS NOT NULL AND ended_at >= started_at AND duration_seconds >= 0)
    )
);

-- -----------------------------------------------------------------------------
-- 3. Índices de Exclusión Activa y Consulta Operacional
-- -----------------------------------------------------------------------------

-- Invariante relacional: sólo puede existir una parada activa (ended_at IS NULL) por ejecución
CREATE UNIQUE INDEX uq_downtime_active_execution
    ON app.downtime_events (operation_execution_id)
    WHERE ended_at IS NULL;

-- Índices B-tree para consultas de historial y ordenamiento
CREATE INDEX idx_downtime_events_execution
    ON app.downtime_events (operation_execution_id);

CREATE INDEX idx_downtime_events_reason
    ON app.downtime_events (reason_id);

CREATE INDEX idx_downtime_events_started_at
    ON app.downtime_events (started_at);

-- -----------------------------------------------------------------------------
-- 4. Catálogo Canónico Inicial de 10 Motivos de Parada
-- -----------------------------------------------------------------------------

INSERT INTO app.downtime_reasons (id, code, name, category, planned, active, created_at)
VALUES
    ('181f2f41-e6c7-353a-85e4-89130171786a', 'CAMBIO_HERRAMIENTA_PROGRAMADO', 'Cambio de Herramienta Programado', 'OPERACIONAL', TRUE, TRUE, CURRENT_TIMESTAMP),
    ('f9658d8e-0e45-38b9-b141-8024a836588c', 'DESCANSO_REFRIGERIO', 'Descanso / Refrigerio Programado', 'OPERACIONAL', TRUE, TRUE, CURRENT_TIMESTAMP),
    ('8f04812f-4c73-3078-a9be-5737f0fc8a9b', 'SETUP_CAMBIO_MODELO', 'Setup / Cambio de Referencia Programado', 'OPERACIONAL', TRUE, TRUE, CURRENT_TIMESTAMP),
    ('e565e211-6f7d-3248-8e75-a58be4fddeb1', 'DESGASTE_ROTURA_HERRAMIENTA', 'Desgaste o Rotura Imprevista de Herramienta', 'TECNICA', FALSE, TRUE, CURRENT_TIMESTAMP),
    ('b2c5e931-ab6f-3ee2-96a6-a4688d693633', 'FALLA_MAQUINA', 'Falla Mecánica / Eléctrica de Máquina', 'TECNICA', FALSE, TRUE, CURRENT_TIMESTAMP),
    ('64ecbcc2-01ee-339c-b9d0-3d1c3ecf897b', 'FALTA_MATERIAL', 'Falta de Materia Prima o Insumos', 'LOGISTICA', FALSE, TRUE, CURRENT_TIMESTAMP),
    ('c90d7bc4-c868-357e-9044-9e620fcd2527', 'ESPERA_CALIDAD', 'Espera de Aprobación o Liberación de Calidad', 'CALIDAD', FALSE, TRUE, CURRENT_TIMESTAMP),
    ('e5557a34-8cc7-3b61-9423-b87700927b68', 'ESPERA_MANTENIMIENTO', 'Espera de Personal de Mantenimiento', 'TECNICA', FALSE, TRUE, CURRENT_TIMESTAMP),
    ('81888282-1daf-36ca-8092-4de8cf67fdbe', 'AJUSTE_PROCESO_NO_PROGRAMADO', 'Ajuste de Proceso No Programado', 'OPERACIONAL', FALSE, TRUE, CURRENT_TIMESTAMP),
    ('4155cc90-24a4-35b9-8c80-e9870ba63b70', 'OTRO_NO_PROGRAMADO', 'Otra Causa No Programada', 'OPERACIONAL', FALSE, TRUE, CURRENT_TIMESTAMP);

-- -----------------------------------------------------------------------------
-- 5. Permisos Canónicos de Fase 6 en app.permissions
-- -----------------------------------------------------------------------------

INSERT INTO app.permissions (id, code, name, description, module, created_at)
VALUES
    ('609c3e71-530f-35ff-9123-58eaf289351f', 'PARADA_VER', 'Ver paradas de operaciones', 'Permite consultar paradas de producción e interrupciones operacionales', 'DOWNTIME', CURRENT_TIMESTAMP),
    ('72a38e36-86c4-348d-824a-184c6c70f5a5', 'PARADA_INICIAR', 'Iniciar parada de operación', 'Permite registrar el inicio de una parada en una ejecución activa desde el puesto', 'DOWNTIME', CURRENT_TIMESTAMP),
    ('fe70a877-1543-3a84-8d5a-2ea25e61582e', 'PARADA_FINALIZAR', 'Finalizar parada de operación', 'Permite reanudar la producción finalizando una parada activa desde el puesto', 'DOWNTIME', CURRENT_TIMESTAMP);
