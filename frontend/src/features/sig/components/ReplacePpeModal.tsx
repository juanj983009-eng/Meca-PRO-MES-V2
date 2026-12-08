import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaDatePicker } from '../../../components/common/MecaDatePicker';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type {
  ReplacePpeRequest,
  SigPpeAssignment,
  StorageLocation,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface ReplacePpeModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  assignment: SigPpeAssignment | null;
  locations: StorageLocation[];
}

export const ReplacePpeModal: React.FC<ReplacePpeModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  assignment,
  locations,
}) => {
  const [reason, setReason] = useState<string>('');
  const [sourceLocationId, setSourceLocationId] = useState<string>(
    locations.length > 0 ? locations[0].id : '',
  );
  const [quantity, setQuantity] = useState<number>(assignment?.quantity || 1);
  const [lotId, setLotId] = useState<string>('');
  const [expiresAt, setExpiresAt] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!assignment) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reason.trim() || !sourceLocationId || quantity < 1) {
      setError(
        'Complete los campos obligatorios: Motivo de Reemplazo, Cantidad y Ubicación de Salida.',
      );
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const combinedNotes = notes.trim()
        ? `Motivo: ${reason.trim()} | ${notes.trim()}`
        : `Motivo: ${reason.trim()}`;

      const payload: ReplacePpeRequest = {
        sourceLocationId,
        lotId: lotId.trim() || undefined,
        quantity,
        expiresAt: expiresAt || undefined,
        notes: combinedNotes,
      };

      await sigApi.replacePpe(assignment.id, payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al procesar el reemplazo de EPP'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Reemplazo de Custodia EPP (${assignment.id.slice(0, 8)}…)`}
      footer={
        <div
          style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}
        >
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={submitting}
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            form="replace-sig-ppe-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-replace-ppe"
          >
            {submitting ? 'Procesando...' : 'Confirmar Reemplazo'}
          </Button>
        </div>
      }
    >
      <form
        id="replace-sig-ppe-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="replace-ppe-error"
          >
            {error}
          </div>
        )}

        <p
          style={{
            margin: 0,
            fontSize: 'var(--font-size-body)',
            color: 'var(--color-text-primary)',
          }}
        >
          Se dará de baja la custodia actual (marcada como <em>REEMPLAZADA</em>)
          y se generará una nueva entrega con despacho de almacén para el
          trabajador <strong>{assignment.workerId}</strong>.
        </p>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="replace-reason">
            Motivo del Reemplazo *
          </label>
          <input
            id="replace-reason"
            type="text"
            className="meca-sig-input"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Ej: Desgaste operativo, rotura, vencimiento de vida útil..."
            required
            data-testid="input-replace-reason"
          />
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="replace-qty">
              Cantidad a Entregar *
            </label>
            <input
              id="replace-qty"
              type="number"
              min="1"
              className="meca-sig-input"
              value={quantity}
              onChange={(e) =>
                setQuantity(Math.max(1, parseInt(e.target.value, 10) || 1))
              }
              required
              data-testid="input-replace-qty"
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="replace-loc">
              Ubicación de Salida del Nuevo EPP *
            </label>
            <MecaSelect
              id="replace-loc"
              value={sourceLocationId}
              onChange={setSourceLocationId}
              required
              testId="select-replace-location"
              options={[
                { value: '', label: '-- Seleccione Ubicación --' },
                ...locations.map((loc) => ({
                  value: loc.id,
                  label: `${loc.code} (${loc.name})`,
                })),
              ]}
            />
          </div>
        </div>

        <div className="meca-sig-form-grid">
          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="replace-lot">
              Nuevo Lote (Opcional)
            </label>
            <input
              id="replace-lot"
              type="text"
              className="meca-sig-input"
              value={lotId}
              onChange={(e) => setLotId(e.target.value)}
              placeholder="Lote nuevo"
              data-testid="input-replace-lot"
            />
          </div>

          <div className="meca-sig-field">
            <label className="meca-sig-label" htmlFor="replace-expires">
              Nueva Fecha de Vencimiento
            </label>
            <MecaDatePicker
              id="replace-expires"
              value={expiresAt}
              onChange={setExpiresAt}
              testId="input-replace-expires"
            />
          </div>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="replace-notes">
            Observaciones Adicionales
          </label>
          <textarea
            id="replace-notes"
            className="meca-sig-textarea"
            rows={2}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Condiciones del EPP retirado, causa del deterioro..."
            data-testid="input-replace-notes"
          />
        </div>
      </form>
    </Modal>
  );
};
