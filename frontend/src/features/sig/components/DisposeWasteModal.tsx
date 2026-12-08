import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { SigWasteRecord, SigWasteType } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface DisposeWasteModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  record: SigWasteRecord | null;
  wasteTypes?: SigWasteType[];
}

export const DisposeWasteModal: React.FC<DisposeWasteModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  record,
  wasteTypes = [],
}) => {
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  if (!record) return null;

  const wasteType = wasteTypes.find((w) => w.id === record.wasteTypeId);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);

    try {
      await sigApi.disposeWaste(record.id);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'Error al registrar la disposición del residuo',
        ),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Disposición Final de Residuo (${record.id.slice(0, 8)}…)`}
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
            form="dispose-sig-waste-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-dispose-waste"
          >
            {submitting ? 'Guardando...' : 'Confirmar Disposición'}
          </Button>
        </div>
      }
    >
      <form
        id="dispose-sig-waste-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="dispose-waste-error"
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
          Confirmar retiro, tratamiento o disposición final para:{' '}
          <strong>
            {record.quantity} {wasteType?.unitOfMeasure || 'unidades'} de{' '}
            {wasteType?.name || 'Residuo'}
          </strong>
          .
        </p>

        <p
          style={{
            fontSize: '0.8125rem',
            color: 'var(--color-text-secondary)',
            marginTop: '0.5rem',
          }}
        >
          Al confirmar, el registro pasará al estado <strong>DISPUESTO</strong>{' '}
          y quedará registrado con el usuario y fecha actual del sistema.
        </p>
      </form>
    </Modal>
  );
};
