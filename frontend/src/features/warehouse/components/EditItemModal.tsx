import React, { useState } from 'react';
import { Modal } from '../../../components/common/Modal';
import { warehouseApi } from '../../../api/warehouseApi';
import type { Item, UpdateItemRequest } from '../../../api/types';
import { ITEM_TYPE_LABELS } from '../warehouse.types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface EditItemModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  item: Item | null;
}

interface EditItemFormProps {
  item: Item;
  onClose: () => void;
  onSuccess: () => void;
}

const EditItemForm: React.FC<EditItemFormProps> = ({
  item,
  onClose,
  onSuccess,
}) => {
  const [code, setCode] = useState<string>(item.code);
  const [name, setName] = useState<string>(item.name);
  const [description, setDescription] = useState<string>(
    item.description || '',
  );
  const [minStock, setMinStock] = useState<string>(String(item.minStock));
  const [active, setActive] = useState<boolean>(item.active);

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!code.trim() || !name.trim() || minStock === '') {
      setError('Complete todos los campos obligatorios.');
      return;
    }

    const minStockNum = Number(minStock);
    if (isNaN(minStockNum) || minStockNum < 0) {
      setError('El stock mínimo debe ser un número mayor o igual a 0.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: UpdateItemRequest = {
        code: code.trim().toUpperCase(),
        name: name.trim(),
        description: description.trim() || undefined,
        itemType: item.itemType,
        unitOfMeasure: item.unitOfMeasure,
        lotTracked: item.lotTracked,
        minStock: minStockNum,
        active,
      };

      await warehouseApi.updateItem(item.id, payload);
      onSuccess();
      onClose();
    } catch (err: unknown) {
      setError(formatApiErrorMessage(err, 'Error al actualizar artículo'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      {error && (
        <div
          className="meca-warehouse-error-banner"
          role="alert"
          data-testid="edit-item-error"
        >
          {error}
        </div>
      )}

      <form
        id="edit-item-form"
        onSubmit={handleSubmit}
        className="meca-warehouse-form meca-wh-modal-form"
      >
        <div className="meca-warehouse-form-grid">
          <div className="meca-warehouse-field">
            <label htmlFor="edit-item-code" className="meca-warehouse-label">
              Código *
            </label>
            <input
              id="edit-item-code"
              type="text"
              maxLength={32}
              value={code}
              onChange={(e) => setCode(e.target.value.toUpperCase())}
              required
              className="meca-warehouse-input"
              data-testid="input-edit-item-code"
            />
          </div>

          <div className="meca-warehouse-field">
            <label className="meca-warehouse-label">
              Tipo de Artículo (Bloqueado)
            </label>
            <input
              type="text"
              disabled
              value={ITEM_TYPE_LABELS[item.itemType] || item.itemType}
              className="meca-warehouse-input"
              title="La naturaleza estructural del artículo no puede cambiarse"
            />
          </div>
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="edit-item-name" className="meca-warehouse-label">
            Nombre / Denominación *
          </label>
          <input
            id="edit-item-name"
            type="text"
            maxLength={150}
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-edit-item-name"
          />
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="edit-item-desc" className="meca-warehouse-label">
            Descripción
          </label>
          <textarea
            id="edit-item-desc"
            rows={2}
            maxLength={255}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="meca-warehouse-textarea"
            data-testid="input-edit-item-description"
          />
        </div>

        <div className="meca-warehouse-form-grid">
          <div className="meca-warehouse-field">
            <label className="meca-warehouse-label">
              Unidad de Medida (Bloqueada)
            </label>
            <input
              type="text"
              disabled
              value={item.unitOfMeasure}
              className="meca-warehouse-input"
              data-testid="input-edit-item-uom-locked"
            />
          </div>

          <div className="meca-warehouse-field">
            <label className="meca-warehouse-label">
              Control por Lote (Bloqueado)
            </label>
            <input
              type="text"
              disabled
              value={
                item.lotTracked ? 'Sí (Trazable por lote)' : 'No (Sin lote)'
              }
              className="meca-warehouse-input"
              title="La trazabilidad por lote es estructural y no puede modificarse"
              data-testid="input-edit-item-lot-tracked-locked"
            />
          </div>
        </div>

        <div className="meca-warehouse-field">
          <label htmlFor="edit-item-min-stock" className="meca-warehouse-label">
            Stock Mínimo *
          </label>
          <input
            id="edit-item-min-stock"
            type="number"
            step="any"
            min="0"
            value={minStock}
            onChange={(e) => setMinStock(e.target.value)}
            required
            className="meca-warehouse-input"
            data-testid="input-edit-item-min-stock"
          />
        </div>

        <div className="meca-warehouse-field">
          <label className="meca-warehouse-label">Estado del Artículo</label>
          <div
            style={{
              display: 'flex',
              gap: 'var(--space-4)',
              marginTop: 'var(--space-1)',
            }}
          >
            <label className="meca-warehouse-checkbox-label">
              <input
                type="radio"
                name="edit-item-active"
                checked={active === true}
                onChange={() => setActive(true)}
                data-testid="radio-edit-item-active-true"
              />
              <span>Activo</span>
            </label>
            <label className="meca-warehouse-checkbox-label">
              <input
                type="radio"
                name="edit-item-active"
                checked={active === false}
                onChange={() => setActive(false)}
                data-testid="radio-edit-item-active-false"
              />
              <span>Inactivo</span>
            </label>
          </div>
        </div>

        <div className="meca-wh-modal-actions">
          <button
            type="button"
            className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-md"
            onClick={onClose}
            disabled={submitting}
            data-testid="cancel-edit-item"
          >
            Cancelar
          </button>
          <button
            type="submit"
            className="meca-wh-btn meca-wh-btn-primary meca-wh-btn-md"
            disabled={submitting || !code.trim() || !name.trim()}
            data-testid="submit-edit-item"
          >
            {submitting ? 'Guardando...' : 'Guardar Cambios'}
          </button>
        </div>
      </form>
    </>
  );
};

export const EditItemModal: React.FC<EditItemModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  item,
}) => {
  if (!isOpen || !item) return null;

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Editar Artículo: ${item.code}`}
    >
      <EditItemForm
        key={item.id}
        item={item}
        onClose={onClose}
        onSuccess={onSuccess}
      />
    </Modal>
  );
};
