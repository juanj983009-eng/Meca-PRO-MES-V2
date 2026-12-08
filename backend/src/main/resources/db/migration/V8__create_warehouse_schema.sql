-- =============================================================================
-- Meca-PRO MES V2 — Migration V8: Warehouse & Inventory Core
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Artículos / Catálogo de Ítems (app.items)
-- -----------------------------------------------------------------------------

CREATE TABLE app.items (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(255),
    item_type VARCHAR(32) NOT NULL,
    unit_of_measure VARCHAR(16) NOT NULL,
    lot_tracked BOOLEAN NOT NULL DEFAULT FALSE,
    min_stock NUMERIC(14,3),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_items_company_code UNIQUE (company_id, code),
    CONSTRAINT chk_items_type CHECK (item_type IN ('RAW_MATERIAL', 'COMPONENT', 'WIP', 'FINISHED_GOOD', 'TOOLING', 'CONSUMABLE')),
    CONSTRAINT chk_items_min_stock CHECK (min_stock IS NULL OR min_stock >= 0)
);

CREATE INDEX idx_items_company ON app.items (company_id);
CREATE INDEX idx_items_type ON app.items (item_type);

-- -----------------------------------------------------------------------------
-- 2. Seed de Ítem Demo y Evolución de Esquema de app.work_orders
-- -----------------------------------------------------------------------------

-- Si existe la compañía demo de migraciones previas o tests, sembramos el ítem demo canónico
INSERT INTO app.items (
    id,
    company_id,
    code,
    name,
    description,
    item_type,
    unit_of_measure,
    lot_tracked,
    min_stock,
    active,
    created_at,
    updated_at,
    version
)
SELECT
    '00000000-0000-0000-0000-000000000001'::uuid,
    c.id,
    'ITEM-DEMO-001',
    'Eje de Transmisión Principal Demo',
    'Ítem demo inicial para órdenes de trabajo existentes',
    'FINISHED_GOOD',
    'UND',
    TRUE,
    0,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
FROM app.companies c
WHERE c.code = 'CMP-MECA-01'
ON CONFLICT (id) DO NOTHING;

-- Agregar columna item_id en app.work_orders
ALTER TABLE app.work_orders
    ADD COLUMN item_id UUID;

-- Backfill determinista para órdenes de trabajo preexistentes agrupadas por compañía
DO $$
DECLARE
    r RECORD;
    v_item_id UUID;
    v_code VARCHAR(32);
    v_company_code VARCHAR(32);
BEGIN
    FOR r IN SELECT DISTINCT company_id FROM app.work_orders WHERE item_id IS NULL LOOP
        -- 1. Intentar obtener un ítem FINISHED_GOOD o WIP activo de esa misma compañía
        SELECT id INTO v_item_id
        FROM app.items
        WHERE company_id = r.company_id
          AND item_type IN ('FINISHED_GOOD', 'WIP')
          AND active = TRUE
        ORDER BY created_at ASC
        LIMIT 1;

        -- 2. Si no existe, crear un ítem determinista exclusivo para esa compañía
        IF v_item_id IS NULL THEN
            SELECT code INTO v_company_code FROM app.companies WHERE id = r.company_id;

            IF v_company_code = 'CMP-MECA-01' OR r.company_id = '00000000-0000-0000-0000-000000000001'::uuid THEN
                v_item_id := '00000000-0000-0000-0000-000000000001'::uuid;
                v_code := 'ITEM-DEMO-001';
            ELSE
                -- UUID determinista basado en namespace + company_id
                v_item_id := md5('mecapro:warehouse:seed-item:' || r.company_id::text)::uuid;
                v_code := 'ITEM-BF-' || substring(replace(r.company_id::text, '-', ''), 1, 8);
            END IF;

            INSERT INTO app.items (
                id, company_id, code, name, description,
                item_type, unit_of_measure, lot_tracked, min_stock,
                active, created_at, updated_at, version
            )
            VALUES (
                v_item_id,
                r.company_id,
                v_code,
                'Ítem Backfill ' || COALESCE(v_company_code, 'Empresa'),
                'Ítem determinista generado por migración V8 para backfill de WorkOrders históricas',
                'FINISHED_GOOD',
                'UND',
                FALSE,
                0,
                TRUE,
                CURRENT_TIMESTAMP,
                CURRENT_TIMESTAMP,
                0
            )
            ON CONFLICT (id) DO NOTHING;

            SELECT id INTO v_item_id
            FROM app.items
            WHERE company_id = r.company_id AND (id = v_item_id OR code = v_code)
            LIMIT 1;
        END IF;

        -- 3. Asignar el ítem de su misma compañía a las órdenes de trabajo correspondientes
        UPDATE app.work_orders
        SET item_id = v_item_id
        WHERE company_id = r.company_id
          AND item_id IS NULL;
    END LOOP;
END $$;

ALTER TABLE app.work_orders
    ALTER COLUMN item_id SET NOT NULL;

ALTER TABLE app.work_orders
    ADD CONSTRAINT fk_work_orders_item
    FOREIGN KEY (item_id) REFERENCES app.items(id) ON DELETE RESTRICT;

CREATE INDEX idx_work_orders_item ON app.work_orders (item_id);

-- -----------------------------------------------------------------------------
-- 3. Almacenes (app.warehouses)
-- -----------------------------------------------------------------------------

CREATE TABLE app.warehouses (
    id UUID PRIMARY KEY,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    warehouse_type VARCHAR(32) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_warehouses_plant_code UNIQUE (plant_id, code),
    CONSTRAINT chk_warehouses_type CHECK (warehouse_type IN (
        'GENERAL', 'RAW_MATERIALS', 'WIP', 'FINISHED_GOODS', 'TOOLS'
    ))
);

CREATE INDEX idx_warehouses_plant ON app.warehouses (plant_id);
CREATE INDEX idx_warehouses_type ON app.warehouses (warehouse_type);

-- -----------------------------------------------------------------------------
-- 4. Ubicaciones de Almacenamiento (app.storage_locations)
-- -----------------------------------------------------------------------------

CREATE TABLE app.storage_locations (
    id UUID PRIMARY KEY,
    warehouse_id UUID NOT NULL REFERENCES app.warehouses(id) ON DELETE RESTRICT,
    code VARCHAR(32) NOT NULL,
    name VARCHAR(150) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_storage_locations_warehouse_code UNIQUE (warehouse_id, code)
);

CREATE INDEX idx_storage_locations_warehouse ON app.storage_locations (warehouse_id);

-- -----------------------------------------------------------------------------
-- 5. Lotes de Inventario (app.inventory_lots)
-- -----------------------------------------------------------------------------

CREATE TABLE app.inventory_lots (
    id UUID PRIMARY KEY,
    item_id UUID NOT NULL REFERENCES app.items(id) ON DELETE RESTRICT,
    lot_number VARCHAR(64) NOT NULL,
    supplier_lot VARCHAR(64),
    hp_id UUID REFERENCES app.hps(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_inventory_lots_item_lot UNIQUE (item_id, lot_number),
    CONSTRAINT uq_inventory_lots_id_item UNIQUE (id, item_id)
);

CREATE INDEX idx_inventory_lots_item ON app.inventory_lots (item_id);
CREATE INDEX idx_inventory_lots_hp ON app.inventory_lots (hp_id);

-- -----------------------------------------------------------------------------
-- 6. Balances de Stock (app.stock_balances)
-- -----------------------------------------------------------------------------

CREATE TABLE app.stock_balances (
    id UUID PRIMARY KEY,
    item_id UUID NOT NULL REFERENCES app.items(id) ON DELETE RESTRICT,
    storage_location_id UUID NOT NULL REFERENCES app.storage_locations(id) ON DELETE RESTRICT,
    lot_id UUID REFERENCES app.inventory_lots(id) ON DELETE RESTRICT,
    quantity NUMERIC(14,3) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_stock_balances_lot_item FOREIGN KEY (lot_id, item_id) REFERENCES app.inventory_lots(id, item_id) ON DELETE RESTRICT,
    CONSTRAINT uq_stock_balances_item_loc_lot UNIQUE NULLS NOT DISTINCT (item_id, storage_location_id, lot_id),
    CONSTRAINT chk_stock_balances_quantity_non_negative CHECK (quantity >= 0)
);

CREATE INDEX idx_stock_balances_item ON app.stock_balances (item_id);
CREATE INDEX idx_stock_balances_location ON app.stock_balances (storage_location_id);
CREATE INDEX idx_stock_balances_lot ON app.stock_balances (lot_id);

-- -----------------------------------------------------------------------------
-- 7. Movimientos de Inventario (app.inventory_movements)
-- -----------------------------------------------------------------------------

CREATE TABLE app.inventory_movements (
    id UUID PRIMARY KEY,
    company_id UUID NOT NULL REFERENCES app.companies(id) ON DELETE RESTRICT,
    plant_id UUID NOT NULL REFERENCES app.plants(id) ON DELETE RESTRICT,
    movement_number VARCHAR(32) NOT NULL,
    movement_type VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'POSTED',
    reference_type VARCHAR(32),
    reference_id UUID,
    reason VARCHAR(255),
    performed_by_user_id UUID NOT NULL REFERENCES app.users(id) ON DELETE RESTRICT,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_inventory_movements_company_number UNIQUE (company_id, movement_number),
    CONSTRAINT chk_inventory_movements_type CHECK (movement_type IN (
        'RECEIPT', 'ISSUE', 'TRANSFER', 'PRODUCTION_RECEIPT', 'PRODUCTION_CONSUMPTION',
        'ADJUSTMENT_IN', 'ADJUSTMENT_OUT'
    )),
    CONSTRAINT chk_inventory_movements_status CHECK (status IN ('POSTED', 'CANCELLED')),
    CONSTRAINT chk_inventory_movements_adj_reason CHECK (
        (movement_type NOT IN ('ADJUSTMENT_IN', 'ADJUSTMENT_OUT'))
        OR (reason IS NOT NULL AND length(trim(reason)) >= 10)
    )
);

-- Invariante relacional / idempotencia: 1 QualityRelease produce como máximo 1 movimiento de ingreso a almacén
CREATE UNIQUE INDEX uq_movements_quality_release
    ON app.inventory_movements (reference_id)
    WHERE reference_type = 'QUALITY_RELEASE' AND movement_type = 'PRODUCTION_RECEIPT';

CREATE INDEX idx_inventory_movements_company ON app.inventory_movements (company_id);
CREATE INDEX idx_inventory_movements_plant ON app.inventory_movements (plant_id);
CREATE INDEX idx_inventory_movements_reference ON app.inventory_movements (reference_type, reference_id);
CREATE INDEX idx_inventory_movements_user ON app.inventory_movements (performed_by_user_id);
CREATE INDEX idx_inventory_movements_occurred_at ON app.inventory_movements (occurred_at);

-- -----------------------------------------------------------------------------
-- 8. Líneas de Movimiento (app.inventory_movement_lines)
-- -----------------------------------------------------------------------------

CREATE TABLE app.inventory_movement_lines (
    id UUID PRIMARY KEY,
    movement_id UUID NOT NULL REFERENCES app.inventory_movements(id) ON DELETE RESTRICT,
    line_number INTEGER NOT NULL,
    item_id UUID NOT NULL REFERENCES app.items(id) ON DELETE RESTRICT,
    lot_id UUID REFERENCES app.inventory_lots(id) ON DELETE RESTRICT,
    from_location_id UUID REFERENCES app.storage_locations(id) ON DELETE RESTRICT,
    to_location_id UUID REFERENCES app.storage_locations(id) ON DELETE RESTRICT,
    quantity NUMERIC(14,3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_movement_lines_movement_line UNIQUE (movement_id, line_number),
    CONSTRAINT fk_movement_lines_lot_item FOREIGN KEY (lot_id, item_id) REFERENCES app.inventory_lots(id, item_id) ON DELETE RESTRICT,
    CONSTRAINT chk_movement_lines_line_number_positive CHECK (line_number > 0),
    CONSTRAINT chk_movement_lines_quantity_positive CHECK (quantity > 0),
    CONSTRAINT chk_movement_lines_has_location CHECK (from_location_id IS NOT NULL OR to_location_id IS NOT NULL),
    CONSTRAINT chk_movement_lines_different_locations CHECK (
        from_location_id IS NULL OR to_location_id IS NULL OR from_location_id <> to_location_id
    )
);

CREATE INDEX idx_movement_lines_movement ON app.inventory_movement_lines (movement_id);
CREATE INDEX idx_movement_lines_item ON app.inventory_movement_lines (item_id);
CREATE INDEX idx_movement_lines_lot ON app.inventory_movement_lines (lot_id);
CREATE INDEX idx_movement_lines_from_loc ON app.inventory_movement_lines (from_location_id);
CREATE INDEX idx_movement_lines_to_loc ON app.inventory_movement_lines (to_location_id);
