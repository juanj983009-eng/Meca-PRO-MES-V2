import React, { useEffect, useState } from 'react';
import { AlertTriangle, ClipboardList, X } from 'lucide-react';
import { productionApi } from '../../api/productionApi';
import { warehouseApi } from '../../api/warehouseApi';
import type {
  CustomerDto,
  Item,
  Plant,
  WorkOrderOrigin,
  WorkOrderResponse,
  CreateWorkOrderRequest,
} from '../../api/types';
import { organizationApi } from '../../api/organization';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { MecaDatePicker } from '../common/MecaDatePicker';
import { MecaSelect } from '../common/MecaSelect';

export interface CreateWorkOrderModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: (newOrder: WorkOrderResponse) => void;
  defaultPlantId?: string | null;
}

export const CreateWorkOrderModal: React.FC<CreateWorkOrderModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  defaultPlantId,
}) => {
  const [plants, setPlants] = useState<Plant[]>([]);
  const [customers, setCustomers] = useState<CustomerDto[]>([]);
  const [items, setItems] = useState<Item[]>([]);
  const [loadingPlants, setLoadingPlants] = useState<boolean>(false);
  const [loadingCustomers, setLoadingCustomers] = useState<boolean>(false);
  const [loadingItems, setLoadingItems] = useState<boolean>(false);

  const [plantId, setPlantId] = useState<string>('');
  const [itemId, setItemId] = useState<string>('');
  const [origin, setOrigin] = useState<WorkOrderOrigin>('CUSTOMER');
  const [customerId, setCustomerId] = useState<string>('');
  const [code, setCode] = useState<string>('');
  const [customerReference, setCustomerReference] = useState<string>('');
  const [description, setDescription] = useState<string>('');
  const [requestedQty, setRequestedQty] = useState<string>('');
  const [unitOfMeasure, setUnitOfMeasure] = useState<string>('UND');
  const [receivedAt, setReceivedAt] = useState<string>('');
  const [requiredDate, setRequiredDate] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  // Load plants when modal opens
  useEffect(() => {
    if (!isOpen) return;
    let isMounted = true;
    const loadPlants = async () => {
      setLoadingPlants(true);
      setError(null);
      try {
        const pList = await organizationApi.getPlants();
        if (isMounted) {
          setPlants(pList);
          if (defaultPlantId && pList.some((p) => p.id === defaultPlantId)) {
            setPlantId(defaultPlantId);
          } else if (pList.length > 0) {
            setPlantId(pList[0].id);
          }
        }
      } catch (err: unknown) {
        if (isMounted) {
          setError(formatApiErrorMessage(err, 'Error al cargar plantas'));
        }
      } finally {
        if (isMounted) setLoadingPlants(false);
      }
    };
    void loadPlants();
    return () => {
      isMounted = false;
    };
  }, [isOpen, defaultPlantId]);

  // Load active FINISHED_GOOD and WIP items from Warehouse Catalog
  useEffect(() => {
    if (!isOpen) return;
    let isMounted = true;
    const loadItems = async () => {
      setLoadingItems(true);
      try {
        const rawItems = await warehouseApi.getItems({ active: true });
        if (isMounted) {
          const manufacturable = rawItems.filter(
            (it) => it.itemType === 'FINISHED_GOOD' || it.itemType === 'WIP',
          );
          setItems(manufacturable);
          if (manufacturable.length > 0) {
            setItemId((current) => current || manufacturable[0].id);
            setUnitOfMeasure(
              (current) => current || manufacturable[0].unitOfMeasure || 'UND',
            );
          }
        }
      } catch (err: unknown) {
        if (isMounted) {
          setError(
            formatApiErrorMessage(err, 'Error al cargar catálogo de artículos'),
          );
        }
      } finally {
        if (isMounted) setLoadingItems(false);
      }
    };
    void loadItems();
    return () => {
      isMounted = false;
    };
  }, [isOpen]);

  // Load customers for selected plant's company
  useEffect(() => {
    let isMounted = true;
    const loadCustomers = async () => {
      if (!plantId) {
        if (isMounted) setCustomers([]);
        return;
      }
      const selectedPlant = plants.find((p) => p.id === plantId);
      if (!selectedPlant) {
        if (isMounted) setCustomers([]);
        return;
      }

      setLoadingCustomers(true);
      try {
        const cList = await productionApi.getCustomersByCompany(
          selectedPlant.companyId,
        );
        if (isMounted) {
          setCustomers(cList.filter((c) => c.status === 'ACTIVO'));
        }
      } catch {
        if (isMounted) {
          setCustomers([]);
        }
      } finally {
        if (isMounted) setLoadingCustomers(false);
      }
    };
    void loadCustomers();
    return () => {
      isMounted = false;
    };
  }, [plantId, plants]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen && !submitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, submitting, onClose]);

  if (!isOpen) return null;

  const handleItemChange = (selectedId: string) => {
    setItemId(selectedId);
    const selected = items.find((i) => i.id === selectedId);
    if (selected && selected.unitOfMeasure) {
      setUnitOfMeasure(selected.unitOfMeasure);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;

    if (!plantId || !itemId || !code.trim() || !requestedQty) {
      setError('Por favor complete todos los campos obligatorios.');
      return;
    }

    if (origin === 'CUSTOMER' && !customerId) {
      setError('Para órdenes de cliente, debe seleccionar un cliente.');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const payload: CreateWorkOrderRequest = {
        plantId,
        itemId,
        customerId: origin === 'CUSTOMER' && customerId ? customerId : null,
        code: code.trim(),
        origin,
        customerReference: customerReference.trim() || undefined,
        description: description.trim(),
        requestedQty: Number(requestedQty),
        unitOfMeasure: unitOfMeasure.trim().toUpperCase(),
        receivedAt: receivedAt ? new Date(receivedAt).toISOString() : undefined,
        requiredDate: requiredDate || undefined,
      };

      const created = await productionApi.createWorkOrder(payload);
      onSuccess(created);
      onClose();
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al crear la orden de trabajo'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      data-testid="modal-backdrop"
      className="meca-cwo-backdrop"
      onClick={(e) => {
        if (e.target === e.currentTarget && !submitting) {
          onClose();
        }
      }}
    >
      <div
        data-testid="modal-content"
        className="meca-cwo-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="create-wo-modal-title"
      >
        <div className="meca-cwo-header">
          <div className="meca-cwo-title-wrap">
            <span className="meca-cwo-title-icon" aria-hidden="true">
              <ClipboardList size={18} />
            </span>
            <div>
              <span className="meca-cwo-eyebrow">Producción</span>
              <h3 id="create-wo-modal-title" className="meca-cwo-title">
                Nueva orden de trabajo (OT)
              </h3>
            </div>
          </div>

          <button
            type="button"
            className="meca-cwo-close"
            onClick={onClose}
            disabled={submitting}
            data-testid="modal-close-button"
            aria-label="Cerrar modal"
          >
            <X size={18} aria-hidden="true" />
          </button>
        </div>

        <div className="meca-cwo-body">
          {error && (
            <div
              role="alert"
              data-testid="create-wo-error"
              className="meca-cwo-error"
            >
              <AlertTriangle size={16} aria-hidden="true" />
              <span>{error}</span>
            </div>
          )}

          <form
            id="create-work-order-form"
            onSubmit={handleSubmit}
            className="meca-cwo-form"
          >
            <section className="meca-cwo-group">
              <h4 className="meca-cwo-group-title">
                1. Planta, origen y artículo
              </h4>
              <div className="meca-cwo-grid meca-cwo-grid--3">
                <div className="meca-cwo-field">
                  <label htmlFor="wo-plant" className="meca-cwo-label">
                    Planta fabril *
                  </label>
                  <MecaSelect
                    id="wo-plant"
                    value={plantId}
                    onChange={setPlantId}
                    required
                    testId="select-plant"
                    disabled={loadingPlants || submitting}
                    options={plants.map((p) => ({
                      value: p.id,
                      label: `${p.code} — ${p.name}`,
                    }))}
                  />
                </div>

                <div className="meca-cwo-field">
                  <label htmlFor="wo-origin" className="meca-cwo-label">
                    Origen *
                  </label>
                  <MecaSelect
                    id="wo-origin"
                    value={origin}
                    onChange={(val) => {
                      const nextOrigin = val as WorkOrderOrigin;
                      setOrigin(nextOrigin);
                      if (nextOrigin === 'INTERNAL') setCustomerId('');
                    }}
                    disabled={submitting}
                    testId="select-origin"
                    options={[
                      { value: 'CUSTOMER', label: 'Pedido de cliente' },
                      { value: 'INTERNAL', label: 'Interna / Stock' },
                    ]}
                  />
                </div>

                <div className="meca-cwo-field">
                  <label htmlFor="wo-item" className="meca-cwo-label">
                    Artículo a fabricar *
                  </label>
                  <MecaSelect
                    id="wo-item"
                    value={itemId}
                    onChange={handleItemChange}
                    required
                    testId="select-item"
                    disabled={loadingItems || submitting}
                    options={[
                      {
                        value: '',
                        label: loadingItems
                          ? 'Cargando artículos...'
                          : items.length === 0
                            ? '— Sin artículos PT/WIP disponibles —'
                            : '— Seleccione un artículo —',
                      },
                      ...items.map((it) => ({
                        value: it.id,
                        label: `${it.code} — ${it.name} (${it.itemType === 'FINISHED_GOOD' ? 'Producto Terminado' : 'WIP'})`,
                      })),
                    ]}
                  />
                </div>
              </div>
              {items.length === 0 && !loadingItems && (
                <span className="meca-cwo-hint meca-cwo-hint--warn">
                  Debe existir al menos un artículo activo tipo Producto
                  Terminado (FINISHED_GOOD) o WIP en el catálogo.
                </span>
              )}
            </section>

            <section className="meca-cwo-group">
              <h4 className="meca-cwo-group-title">2. Cliente y referencia</h4>
              <div className="meca-cwo-grid meca-cwo-grid--2">
                <div className="meca-cwo-field">
                  <div className="meca-cwo-label-row">
                    <label htmlFor="wo-customer" className="meca-cwo-label">
                      Cliente {origin === 'CUSTOMER' ? '*' : ''}
                    </label>
                    {origin === 'INTERNAL' && (
                      <span className="meca-cwo-opt">Opcional</span>
                    )}
                  </div>
                  <MecaSelect
                    id="wo-customer"
                    value={customerId}
                    onChange={setCustomerId}
                    disabled={
                      submitting ||
                      (origin === 'INTERNAL' && customers.length === 0)
                    }
                    testId="select-customer"
                    options={[
                      {
                        value: '',
                        label:
                          origin === 'INTERNAL'
                            ? '— Sin cliente (Orden interna) —'
                            : '— Seleccione un cliente —',
                      },
                      ...customers.map((c) => ({
                        value: c.id,
                        label: `${c.code} — ${c.name}`,
                      })),
                    ]}
                  />
                  {loadingCustomers && (
                    <span className="meca-cwo-hint">
                      Cargando catálogo de clientes...
                    </span>
                  )}
                </div>

                <div className="meca-cwo-field">
                  <div className="meca-cwo-label-row">
                    <label htmlFor="wo-customer-ref" className="meca-cwo-label">
                      Referencia cliente (OC / Pedido)
                    </label>
                    <span className="meca-cwo-opt">Opcional</span>
                  </div>
                  <input
                    id="wo-customer-ref"
                    type="text"
                    className="meca-cwo-input"
                    value={customerReference}
                    onChange={(e) => setCustomerReference(e.target.value)}
                    placeholder="ej. OC-98214"
                    maxLength={64}
                    disabled={submitting}
                    data-testid="input-wo-customer-ref"
                  />
                </div>
              </div>
            </section>

            <section className="meca-cwo-group">
              <h4 className="meca-cwo-group-title">
                3. Código y descripción del trabajo
              </h4>
              <div className="meca-cwo-grid meca-cwo-grid--code-desc">
                <div className="meca-cwo-field">
                  <label htmlFor="wo-code" className="meca-cwo-label">
                    Código de OT *
                  </label>
                  <input
                    id="wo-code"
                    type="text"
                    className="meca-cwo-input"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    placeholder="ej. OT-2026-001"
                    required
                    maxLength={32}
                    disabled={submitting}
                    data-testid="input-wo-code"
                  />
                </div>

                <div className="meca-cwo-field">
                  <label htmlFor="wo-description" className="meca-cwo-label">
                    Descripción del producto / trabajo *
                  </label>
                  <textarea
                    id="wo-description"
                    className="meca-cwo-textarea"
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="Descripción detallada de la pieza o trabajo a fabricar..."
                    required
                    rows={2}
                    disabled={submitting}
                    data-testid="input-wo-description"
                  />
                </div>
              </div>
            </section>

            <section className="meca-cwo-group">
              <h4 className="meca-cwo-group-title">
                4. Cantidad, unidad y fechas
              </h4>
              <div className="meca-cwo-grid meca-cwo-grid--4">
                <div className="meca-cwo-field">
                  <label htmlFor="wo-requested-qty" className="meca-cwo-label">
                    Cantidad solicitada *
                  </label>
                  <input
                    id="wo-requested-qty"
                    type="number"
                    className="meca-cwo-input"
                    step="any"
                    min="0.01"
                    value={requestedQty}
                    onChange={(e) => setRequestedQty(e.target.value)}
                    placeholder="ej. 40"
                    required
                    disabled={submitting}
                    data-testid="input-wo-requested-qty"
                  />
                </div>

                <div className="meca-cwo-field">
                  <label htmlFor="wo-uom" className="meca-cwo-label">
                    Unidad (UoM) *
                  </label>
                  <input
                    id="wo-uom"
                    type="text"
                    className="meca-cwo-input"
                    value={unitOfMeasure}
                    onChange={(e) =>
                      setUnitOfMeasure(e.target.value.toUpperCase())
                    }
                    placeholder="ej. UND, PZA, KG"
                    required
                    maxLength={16}
                    disabled={submitting}
                    data-testid="input-wo-uom"
                  />
                </div>

                <div className="meca-cwo-field">
                  <div className="meca-cwo-label-row">
                    <label htmlFor="wo-received-at" className="meca-cwo-label">
                      Recepción
                    </label>
                    <span className="meca-cwo-opt">Opcional</span>
                  </div>
                  <input
                    id="wo-received-at"
                    type="datetime-local"
                    className="meca-cwo-input"
                    value={receivedAt}
                    onChange={(e) => setReceivedAt(e.target.value)}
                    disabled={submitting}
                    data-testid="input-wo-received-at"
                  />
                </div>

                <div className="meca-cwo-field">
                  <div className="meca-cwo-label-row">
                    <label
                      htmlFor="wo-required-date"
                      className="meca-cwo-label"
                    >
                      Entrega req.
                    </label>
                    <span className="meca-cwo-opt">Opcional</span>
                  </div>
                  <MecaDatePicker
                    id="wo-required-date"
                    value={requiredDate}
                    onChange={setRequiredDate}
                    disabled={submitting}
                    testId="input-wo-required-date"
                  />
                </div>
              </div>
            </section>
          </form>
        </div>

        <div className="meca-cwo-footer">
          <span className="meca-cwo-hint">* Campos obligatorios</span>
          <div className="meca-cwo-footer-actions">
            <button
              type="button"
              className="meca-cwo-btn meca-cwo-btn--secondary"
              onClick={onClose}
              disabled={submitting}
              data-testid="cancel-create-wo"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="meca-cwo-btn meca-cwo-btn--primary"
              form="create-work-order-form"
              disabled={submitting || loadingPlants || loadingItems || !itemId}
              data-testid="submit-create-wo"
            >
              {submitting ? 'Creando...' : 'Crear orden de trabajo'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
