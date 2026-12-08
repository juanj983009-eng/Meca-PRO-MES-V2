import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { Button } from '../../../components/common/Button';
import { sigApi } from '../../../api/sigApi';
import type { CreatePpeDefinitionRequest, Item } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CreatePpeDefinitionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  warehouseItems: Item[];
  companyId?: string;
}

export const CreatePpeDefinitionModal: React.FC<
  CreatePpeDefinitionModalProps
> = ({ isOpen, onClose, onSuccess, warehouseItems, companyId = '' }) => {
  const [itemId, setItemId] = useState<string>(
    warehouseItems.length > 0 ? warehouseItems[0].id : '',
  );
  const [replacementDays, setReplacementDays] = useState<string>('180');
  const [requiresReturn, setRequiresReturn] = useState<boolean>(false);
  const [active, setActive] = useState<boolean>(true);
  const [purpose, setPurpose] = useState<string>('');
  const [characteristics, setCharacteristics] = useState<string>('');
  const [usageRecommendations, setUsageRecommendations] = useState<string>('');
  const [imageFile, setImageFile] = useState<File | null>(null);

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!itemId.trim()) {
      setError('Seleccione un artículo de almacén válido.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: CreatePpeDefinitionRequest = {
        companyId,
        itemId: itemId.trim(),
        replacementDays: replacementDays ? Number(replacementDays) : undefined,
        requiresReturn,
        active,
        purpose: purpose.trim() || undefined,
        characteristics: characteristics.trim() || undefined,
        usageRecommendations: usageRecommendations.trim() || undefined,
      };

      const created = await sigApi.createPpeDefinition(payload);
      if (imageFile) {
        await sigApi.uploadPpeDefinitionImage(created.id, imageFile);
      }
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al registrar la definición de EPP'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="Nuevo Tipo de EPP (Catálogo)"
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
            form="create-sig-ppe-def-form"
            variant="primary"
            disabled={submitting}
            data-testid="submit-create-ppe-def"
          >
            {submitting ? 'Guardando...' : 'Crear Tipo de EPP'}
          </Button>
        </div>
      }
    >
      <form
        id="create-sig-ppe-def-form"
        onSubmit={handleSubmit}
        className="meca-sig-form"
      >
        {error && (
          <div
            className="meca-sig-error-banner"
            data-testid="create-ppe-def-error"
          >
            {error}
          </div>
        )}

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="ppe-item">
            Artículo de Almacén Vinculado *
          </label>
          {warehouseItems.length > 0 ? (
            <MecaSelect
              id="ppe-item"
              value={itemId}
              onChange={setItemId}
              required
              testId="select-ppe-item"
              options={[
                { value: '', label: '-- Seleccione Artículo del Almacén --' },
                ...warehouseItems.map((it) => ({
                  value: it.id,
                  label: `${it.code} — ${it.name} (${it.unitOfMeasure})`,
                })),
              ]}
            />
          ) : (
            <input
              id="ppe-item"
              type="text"
              className="meca-sig-input"
              value={itemId}
              onChange={(e) => setItemId(e.target.value)}
              placeholder="UUID o Código del artículo en almacén"
              required
              data-testid="input-ppe-item"
            />
          )}
          <span className="meca-sig-helper-text">
            Este artículo de almacén será despachado al trabajador durante las
            entregas.
          </span>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="ppe-lifespan">
            Frecuencia de Reemplazo / Vida Útil (días)
          </label>
          <input
            id="ppe-lifespan"
            type="number"
            min="1"
            className="meca-sig-input"
            value={replacementDays}
            onChange={(e) => setReplacementDays(e.target.value)}
            placeholder="Ej: 180"
            data-testid="input-ppe-lifespan"
          />
        </div>

        <div
          style={{
            display: 'flex',
            flexDirection: 'column',
            gap: '0.75rem',
            marginTop: '0.5rem',
          }}
        >
          <label
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '0.5rem',
              cursor: 'pointer',
              fontSize: '0.875rem',
            }}
          >
            <input
              type="checkbox"
              checked={requiresReturn}
              onChange={(e) => setRequiresReturn(e.target.checked)}
              data-testid="checkbox-ppe-return"
            />
            <span>
              Requiere devolución obligatoria del EPP usado al entregar uno
              nuevo
            </span>
          </label>

          <label
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '0.5rem',
              cursor: 'pointer',
              fontSize: '0.875rem',
            }}
          >
            <input
              type="checkbox"
              checked={active}
              onChange={(e) => setActive(e.target.checked)}
              data-testid="checkbox-ppe-active"
            />
            <span>Definición Activa en catálogo</span>
          </label>
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="ppe-purpose">
            Finalidad
          </label>
          <textarea
            id="ppe-purpose"
            className="meca-sig-textarea"
            rows={2}
            maxLength={2000}
            value={purpose}
            onChange={(e) => setPurpose(e.target.value)}
            placeholder="Propósito operativo o riesgo que cubre según ficha técnica..."
            data-testid="input-ppe-purpose"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="ppe-characteristics">
            Características
          </label>
          <textarea
            id="ppe-characteristics"
            className="meca-sig-textarea"
            rows={2}
            maxLength={2000}
            value={characteristics}
            onChange={(e) => setCharacteristics(e.target.value)}
            placeholder="Material, talla, certificación o especificaciones verificadas..."
            data-testid="input-ppe-characteristics"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="ppe-recommendations">
            Recomendaciones de uso
          </label>
          <textarea
            id="ppe-recommendations"
            className="meca-sig-textarea"
            rows={2}
            maxLength={2000}
            value={usageRecommendations}
            onChange={(e) => setUsageRecommendations(e.target.value)}
            placeholder="Cuidados, inspección previa o almacenamiento..."
            data-testid="input-ppe-recommendations"
          />
        </div>

        <div className="meca-sig-field">
          <label className="meca-sig-label" htmlFor="ppe-image">
            Imagen del equipo (PNG, JPEG o WebP, máx. 2 MB)
          </label>
          <input
            id="ppe-image"
            type="file"
            accept="image/png,image/jpeg,image/webp"
            className="meca-sig-input"
            onChange={(e) => setImageFile(e.target.files?.[0] ?? null)}
            data-testid="input-ppe-image"
          />
        </div>
      </form>
    </Modal>
  );
};
