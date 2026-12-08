import React, { useState, useEffect } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { warehouseApi } from '../../../api/warehouseApi';
import {
  ApiError,
  type PendingProductionRelease,
  type ProductionReceiptRequest,
  type StorageLocation,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface ProductionReceiptModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  locations: StorageLocation[];
  defaultQualityReleaseId?: string;
}

export const ProductionReceiptModal: React.FC<ProductionReceiptModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  locations,
  defaultQualityReleaseId = '',
}) => {
  const [pendingReleases, setPendingReleases] = useState<
    PendingProductionRelease[]
  >([]);
  const [loadingReleases, setLoadingReleases] = useState<boolean>(false);
  const [releasesError, setReleasesError] = useState<string | null>(null);

  const [qualityReleaseId, setQualityReleaseId] = useState<string>(
    defaultQualityReleaseId,
  );
  const [destinationLocationId, setDestinationLocationId] =
    useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const resetForm = () => {
    setQualityReleaseId(defaultQualityReleaseId);
    setDestinationLocationId('');
    setNotes('');
    setError(null);
    setReleasesError(null);
  };

  const handleClose = () => {
    resetForm();
    onClose();
  };

  const refreshPending = async () => {
    setLoadingReleases(true);
    try {
      const data = await warehouseApi.getPendingProductionReleases();
      setPendingReleases(data);
    } catch {
      // Keep existing releases list if refresh fails
    } finally {
      setLoadingReleases(false);
    }
  };

  useEffect(() => {
    if (!isOpen) {
      return;
    }

    let mounted = true;

    void Promise.resolve().then(async () => {
      if (!mounted) return;
      setLoadingReleases(true);
      setReleasesError(null);
      try {
        const data = await warehouseApi.getPendingProductionReleases();
        if (mounted) {
          setPendingReleases(data);
          if (
            defaultQualityReleaseId &&
            data.some((r) => r.qualityReleaseId === defaultQualityReleaseId)
          ) {
            setQualityReleaseId(defaultQualityReleaseId);
          }
        }
      } catch (err: unknown) {
        if (mounted) {
          setReleasesError(
            formatApiErrorMessage(
              err,
              'Error al cargar liberaciones pendientes',
            ),
          );
        }
      } finally {
        if (mounted) {
          setLoadingReleases(false);
        }
      }
    });

    return () => {
      mounted = false;
    };
  }, [isOpen, defaultQualityReleaseId]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!qualityReleaseId || !destinationLocationId) {
      setError('Complete todos los campos obligatorios.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: ProductionReceiptRequest = {
        qualityReleaseId,
        destinationLocationId,
        notes: notes.trim() || undefined,
      };

      await warehouseApi.receiveProduction(payload);
      resetForm();
      onSuccess();
      onClose();
    } catch (err: unknown) {
      const isConflict =
        (err instanceof ApiError && err.status === 409) ||
        (err as { status?: number })?.status === 409 ||
        (err as { response?: { status?: number } })?.response?.status === 409;

      if (isConflict) {
        setError('Esta liberación ya fue recepcionada.');
        await refreshPending();
      } else {
        setError(
          formatApiErrorMessage(
            err,
            'Error al registrar entrada de producción',
          ),
        );
      }
    } finally {
      setSubmitting(false);
    }
  };

  const isSubmitDisabled =
    submitting ||
    loadingReleases ||
    pendingReleases.length === 0 ||
    !qualityReleaseId ||
    !destinationLocationId;

  return (
    <Modal
      isOpen={isOpen}
      onClose={handleClose}
      title="Recepción de Producción (Entrada por Liberación de Calidad)"
      footer={
        <>
          <Button
            type="button"
            variant="secondary"
            onClick={handleClose}
            disabled={submitting}
            data-testid="cancel-prod-receipt"
          >
            Cancelar
          </Button>
          <Button
            type="submit"
            variant="primary"
            form="prod-receipt-form"
            disabled={isSubmitDisabled}
            data-testid="submit-prod-receipt"
          >
            {submitting ? 'Ingresando...' : 'Registrar Ingreso'}
          </Button>
        </>
      }
    >
      {(error || releasesError) && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="prod-receipt-error"
        >
          {error || releasesError}
        </div>
      )}

      <form
        id="prod-receipt-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form"
      >
        <div className="meca-warehouse-field">
          <label htmlFor="prod-rec-release-id" className="meca-warehouse-label">
            Liberación de Calidad *
          </label>
          {loadingReleases ? (
            <div
              data-testid="prod-receipt-loading"
              className="meca-warehouse-helper-text"
            >
              Cargando liberaciones pendientes...
            </div>
          ) : (
            <>
              <MecaSelect
                id="prod-rec-release-id"
                value={qualityReleaseId}
                onChange={setQualityReleaseId}
                required
                disabled={pendingReleases.length === 0}
                testId="select-prod-receipt-release-id"
                options={[
                  {
                    value: '',
                    label:
                      pendingReleases.length === 0
                        ? '— Sin liberaciones pendientes —'
                        : '— Seleccione una liberación pendiente —',
                  },
                  ...pendingReleases.map((r) => ({
                    value: r.qualityReleaseId,
                    label: `${r.workOrderCode} / ${r.hpCode} — ${r.itemName} (${r.releasedQty} ${r.unitOfMeasure}) — Liberado ${new Date(r.releasedAt).toLocaleString()}`,
                  })),
                ]}
              />
              {pendingReleases.length === 0 && (
                <p
                  data-testid="prod-receipt-empty"
                  className="meca-warehouse-helper-text"
                  style={{
                    color: 'var(--color-warning, #d78b21)',
                    marginTop: '4px',
                  }}
                >
                  No hay liberaciones de calidad pendientes de recepción.
                </p>
              )}
            </>
          )}
          <span className="meca-warehouse-helper-text">
            Seleccione la liberación aprobada en Calidad que ingresará a este
            almacén.
          </span>
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="prod-rec-dest-loc" className="meca-warehouse-label">
            Ubicación Destino *
          </label>
          <MecaSelect
            id="prod-rec-dest-loc"
            value={destinationLocationId}
            onChange={setDestinationLocationId}
            required
            testId="select-prod-receipt-dest"
            options={[
              { value: '', label: '— Seleccione ubicación destino —' },
              ...locations
                .filter((l) => l.active)
                .map((loc) => ({
                  value: loc.id,
                  label: `${loc.code} — ${loc.name}`,
                })),
            ]}
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="prod-rec-notes" className="meca-warehouse-label">
            Notas
          </label>
          <textarea
            id="prod-rec-notes"
            rows={2}
            maxLength={500}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-prod-receipt-notes"
            placeholder="Observaciones adicionales sobre el ingreso de producto..."
          />
        </div>
      </form>
    </Modal>
  );
};
