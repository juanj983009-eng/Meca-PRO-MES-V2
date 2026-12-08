import React from 'react';
import { CheckCircle2 } from 'lucide-react';
import { Modal } from '../../../components/common/Modal';
import type { InventoryMovement } from '../../../api/types';
import {
  MOVEMENT_STATUS_LABELS,
  MOVEMENT_TYPE_LABELS,
  getMovementTypeBadgeClass,
} from '../warehouse.types';

export interface MovementDetailModalProps {
  isOpen: boolean;
  onClose: () => void;
  movement: InventoryMovement | null;
}

export const MovementDetailModal: React.FC<MovementDetailModalProps> = ({
  isOpen,
  onClose,
  movement,
}) => {
  if (!movement) return null;

  const statusLabel =
    MOVEMENT_STATUS_LABELS[movement.status] || movement.status;

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Detalle de Movimiento ${movement.movementNumber}`}
      footer={
        <button
          type="button"
          className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
          onClick={onClose}
          data-testid="btn-close-movement-detail"
        >
          Cerrar
        </button>
      }
    >
      <div data-testid="movement-detail-modal" className="meca-wh-mov-detail">
        {/* Metadata Header */}
        <div className="meca-wh-detail-meta">
          <div className="meca-warehouse-meta-item">
            <span className="meca-warehouse-meta-label">N° de Movimiento</span>
            <span className="meca-warehouse-meta-val meca-wh-recent-code">
              {movement.movementNumber}
            </span>
          </div>

          <div className="meca-warehouse-meta-item">
            <span className="meca-warehouse-meta-label">Tipo</span>
            <span>
              <span
                className={`meca-badge meca-badge-movement ${getMovementTypeBadgeClass(movement.movementType)}`}
              >
                <span className="meca-wh-badge-dot" aria-hidden="true" />
                <span>
                  {MOVEMENT_TYPE_LABELS[movement.movementType] ||
                    movement.movementType}
                </span>
              </span>
            </span>
          </div>

          <div className="meca-warehouse-meta-item">
            <span className="meca-warehouse-meta-label">Estado</span>
            <span>
              <span className="meca-wh-status-pill meca-wh-status-pill--ok">
                <CheckCircle2 size={12} aria-hidden="true" />
                <span>{statusLabel}</span>
              </span>
            </span>
          </div>

          <div className="meca-warehouse-meta-item">
            <span className="meca-warehouse-meta-label">Fecha y Hora</span>
            <span className="meca-warehouse-meta-val meca-wh-recent-date">
              {new Date(
                movement.occurredAt || movement.createdAt,
              ).toLocaleString()}
            </span>
          </div>

          {movement.reason && (
            <div className="meca-warehouse-meta-item meca-wh-detail-span">
              <span className="meca-warehouse-meta-label">
                Motivo / Justificación
              </span>
              <span className="meca-wh-detail-text">{movement.reason}</span>
            </div>
          )}

          {movement.referenceType && (
            <div className="meca-warehouse-meta-item meca-wh-detail-span">
              <span className="meca-warehouse-meta-label">Referencia</span>
              <span className="meca-wh-mono meca-wh-detail-ref">
                {movement.referenceType}: {movement.referenceId || '—'}
              </span>
            </div>
          )}
        </div>

        {/* Movement Lines Table */}
        <h3 className="meca-wh-detail-section-title">
          Líneas de Movimiento ({movement.lines ? movement.lines.length : 0})
        </h3>

        {!movement.lines || movement.lines.length === 0 ? (
          <p className="meca-wh-detail-empty">
            No hay líneas registradas para este movimiento.
          </p>
        ) : (
          <div className="meca-wh-panel">
            <div className="meca-wh-table-wrap">
              <table className="meca-wh-table meca-wh-mov-lines-table">
                <thead>
                  <tr>
                    <th scope="col" style={{ width: '48px' }}>
                      #
                    </th>
                    <th scope="col">Artículo</th>
                    <th scope="col">Lote</th>
                    <th scope="col">Ubicación Origen</th>
                    <th scope="col">Ubicación Destino</th>
                    <th scope="col" className="is-right">
                      Cantidad
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {movement.lines.map((line) => (
                    <tr
                      key={line.id}
                      data-testid={`movement-line-${line.lineNumber}`}
                    >
                      <td className="meca-wh-mono">{line.lineNumber}</td>
                      <td>
                        <div className="meca-wh-stock-item-cell">
                          <span className="meca-wh-stock-item-code">
                            {line.itemCode}
                          </span>
                          <span className="meca-wh-stock-item-name">
                            {line.itemName}
                          </span>
                        </div>
                      </td>
                      <td className="meca-wh-mono">{line.lotNumber || '—'}</td>
                      <td className="meca-wh-mono">
                        {line.fromLocationCode || '—'}
                      </td>
                      <td className="meca-wh-mono">
                        {line.toLocationCode || '—'}
                      </td>
                      <td className="is-right meca-wh-stock-qty">
                        {line.quantity.toLocaleString()}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
};
