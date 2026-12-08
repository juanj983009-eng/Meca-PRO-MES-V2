export type WarehouseTab =
  'overview' | 'stock' | 'movements' | 'items' | 'warehouses' | 'lots';

export const ITEM_TYPE_LABELS: Record<string, string> = {
  RAW_MATERIAL: 'Materia Prima',
  COMPONENT: 'Componente',
  WIP: 'Semielaborado (WIP)',
  FINISHED_GOOD: 'Producto Terminado',
  TOOLING: 'Herramental',
  CONSUMABLE: 'Consumible',
};

export const WAREHOUSE_TYPE_LABELS: Record<string, string> = {
  GENERAL: 'General',
  RAW_MATERIALS: 'Materias Primas',
  WIP: 'Semielaborados (WIP)',
  FINISHED_GOODS: 'Productos Terminados',
  TOOLS: 'Herramientas',
};

export const MOVEMENT_TYPE_LABELS: Record<string, string> = {
  RECEIPT: 'Recepción Externa',
  ISSUE: 'Despacho',
  TRANSFER: 'Transferencia',
  PRODUCTION_RECEIPT: 'Recepción Producción',
  PRODUCTION_CONSUMPTION: 'Consumo Producción',
  ADJUSTMENT_IN: 'Ajuste (+) Entrada',
  ADJUSTMENT_OUT: 'Ajuste (-) Salida',
};

export const MOVEMENT_STATUS_LABELS: Record<string, string> = {
  POSTED: 'Registrado',
};

export function getMovementTypeBadgeClass(type: string): string {
  switch (type) {
    case 'RECEIPT':
      return 'meca-badge-movement-receipt';
    case 'ISSUE':
      return 'meca-badge-movement-issue';
    case 'TRANSFER':
      return 'meca-badge-movement-transfer';
    case 'ADJUSTMENT_IN':
    case 'ADJUSTMENT_OUT':
      return 'meca-badge-movement-adjustment';
    case 'PRODUCTION_RECEIPT':
    case 'PRODUCTION_CONSUMPTION':
      return 'meca-badge-movement-production';
    default:
      return 'meca-badge-primary';
  }
}
