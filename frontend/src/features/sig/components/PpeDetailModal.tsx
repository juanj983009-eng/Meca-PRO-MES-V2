import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Edit3,
  HardHat,
  ImageOff,
  MinusCircle,
  RefreshCw,
  RotateCcw,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { sigApi } from '../../../api/sigApi';
import type {
  Item,
  SigPpeAssignment,
  SigPpeDefinition,
} from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface PpeDetailModalProps {
  isOpen: boolean;
  onClose: () => void;
  definition: SigPpeDefinition | null;
  item?: Item | null;
  assignment?: SigPpeAssignment | null;
  canManagePpe: boolean;
  onUpdated: (updated: SigPpeDefinition) => void;
}

const ASSIGNMENT_STATUS_META: Record<
  string,
  { label: string; toneClass: string }
> = {
  ACTIVE: { label: 'En custodia', toneClass: 'meca-sig-pill--ok' },
  DELIVERED: { label: 'En custodia', toneClass: 'meca-sig-pill--ok' },
  EXPIRED: { label: 'Vencido', toneClass: 'meca-sig-pill--danger' },
  RETURNED: { label: 'Devuelto', toneClass: 'meca-sig-pill--muted' },
  REPLACED: { label: 'Reemplazado', toneClass: 'meca-sig-pill--info' },
};

export const PpeDetailModal: React.FC<PpeDetailModalProps> = ({
  isOpen,
  onClose,
  definition,
  item = null,
  assignment = null,
  canManagePpe,
  onUpdated,
}) => {
  const titleId = useId();
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [editing, setEditing] = useState(false);
  const [replacementDays, setReplacementDays] = useState(() =>
    definition?.replacementDays != null
      ? String(definition.replacementDays)
      : '',
  );
  const [requiresReturn, setRequiresReturn] = useState(() =>
    Boolean(definition?.requiresReturn),
  );
  const [active, setActive] = useState(() => definition?.active ?? true);
  const [purpose, setPurpose] = useState(() => definition?.purpose ?? '');
  const [characteristics, setCharacteristics] = useState(
    () => definition?.characteristics ?? '',
  );
  const [usageRecommendations, setUsageRecommendations] = useState(
    () => definition?.usageRecommendations ?? '',
  );
  const [imageLoadFailed, setImageLoadFailed] = useState(false);

  const [saving, setSaving] = useState(false);
  const [uploadingImage, setUploadingImage] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const syncFormFromDefinition = useCallback((def: SigPpeDefinition | null) => {
    setReplacementDays(
      def?.replacementDays != null ? String(def.replacementDays) : '',
    );
    setRequiresReturn(Boolean(def?.requiresReturn));
    setActive(def?.active ?? true);
    setPurpose(def?.purpose ?? '');
    setCharacteristics(def?.characteristics ?? '');
    setUsageRecommendations(def?.usageRecommendations ?? '');
  }, []);

  const handleClose = useCallback(() => {
    if (saving || uploadingImage) return;
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    setEditing(false);
    setError(null);
    setSuccessMsg(null);
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose, saving, uploadingImage]);

  useEffect(() => {
    if (!isOpen) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;

    const focusTimer = window.setTimeout(() => {
      closeIconRef.current?.focus();
    }, 0);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !saving && !uploadingImage) {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, saving, uploadingImage, handleClose]);

  if (!isOpen || (!definition && !assignment)) return null;

  const displayName =
    definition?.itemName ||
    item?.name ||
    `Artículo (${(definition?.itemId || assignment?.itemId || '').slice(0, 8)})`;
  const displayCode =
    definition?.itemCode ||
    item?.code ||
    (definition?.id || assignment?.itemId || '').slice(0, 8).toUpperCase();
  const displayUom = definition?.unitOfMeasure || item?.unitOfMeasure || '—';
  const displayDescription =
    definition?.itemDescription || item?.description || null;
  const imageSrc =
    !imageLoadFailed && definition?.imageUrl ? definition.imageUrl : null;

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!definition || !canManagePpe || saving) return;

    const trimmedDays = replacementDays.trim();
    const parsedDays = trimmedDays ? Number(trimmedDays) : undefined;
    if (
      trimmedDays &&
      (!Number.isInteger(parsedDays) || (parsedDays ?? 0) <= 0)
    ) {
      setError('La vida útil debe ser un número entero mayor a 0 días.');
      return;
    }

    setSaving(true);
    setError(null);
    setSuccessMsg(null);

    try {
      const updated = await sigApi.updatePpeDefinition(definition.id, {
        replacementDays: parsedDays ?? null,
        requiresReturn,
        active,
        purpose: purpose.trim() || null,
        characteristics: characteristics.trim() || null,
        usageRecommendations: usageRecommendations.trim() || null,
      });
      onUpdated(updated);
      syncFormFromDefinition(updated);
      setEditing(false);
      setSuccessMsg('Ficha del equipo actualizada correctamente.');
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(
          err,
          'No se pudo actualizar la ficha del equipo.',
        ),
      );
    } finally {
      setSaving(false);
    }
  };

  const handleImageChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !definition || !canManagePpe) return;

    setUploadingImage(true);
    setError(null);
    setSuccessMsg(null);
    setImageLoadFailed(false);

    try {
      const updated = await sigApi.uploadPpeDefinitionImage(
        definition.id,
        file,
      );
      onUpdated(updated);
      setSuccessMsg('Imagen del equipo actualizada.');
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo cargar la imagen del equipo.'),
      );
    } finally {
      setUploadingImage(false);
    }
  };

  const handleDeleteImage = async () => {
    if (!definition || !canManagePpe || uploadingImage) return;

    setUploadingImage(true);
    setError(null);
    setSuccessMsg(null);

    try {
      const updated = await sigApi.deletePpeDefinitionImage(definition.id);
      onUpdated(updated);
      setImageLoadFailed(false);
      setSuccessMsg('Imagen eliminada.');
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'No se pudo eliminar la imagen del equipo.'),
      );
    } finally {
      setUploadingImage(false);
    }
  };

  const effectiveStatus =
    assignment?.effectiveStatus || assignment?.persistedStatus || '';
  const statusMeta = ASSIGNMENT_STATUS_META[effectiveStatus] || {
    label: effectiveStatus,
    toneClass: 'meca-sig-pill--neutral',
  };

  return (
    <div
      className="meca-pdm-backdrop"
      data-testid="modal-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-pdm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="ppe-detail-modal"
      >
        <header className="meca-pdm-header">
          <div className="meca-pdm-header-main">
            <span className="meca-pdm-eyebrow">
              <span className="meca-pdm-eyebrow-dot" aria-hidden="true" />
              <HardHat size={13} aria-hidden="true" />
              <span>Ficha de equipo de protección (EPP)</span>
            </span>
            <h2 id={titleId} className="meca-pdm-title">
              {displayName}
            </h2>
            <div className="meca-pdm-code-row">
              <span className="meca-sig-id-chip">{displayCode}</span>
              {definition && (
                <span
                  className={`meca-sig-pill ${
                    definition.active
                      ? 'meca-sig-pill--ok'
                      : 'meca-sig-pill--muted'
                  }`}
                >
                  {definition.active ? (
                    <CheckCircle2 size={12} aria-hidden="true" />
                  ) : (
                    <MinusCircle size={12} aria-hidden="true" />
                  )}
                  <span>
                    {definition.active ? 'Activo en catálogo' : 'Inactivo'}
                  </span>
                </span>
              )}
              {assignment && (
                <span className="meca-pdm-context-badge">
                  Abierta desde custodia
                </span>
              )}
            </div>
          </div>

          <div className="meca-pdm-header-actions">
            {canManagePpe && definition && !editing && (
              <button
                type="button"
                className="meca-pdm-edit-btn"
                disabled={uploadingImage}
                onClick={() => {
                  syncFormFromDefinition(definition);
                  setError(null);
                  setSuccessMsg(null);
                  setEditing(true);
                }}
                data-testid="ppe-detail-edit-btn"
              >
                <Edit3 size={14} aria-hidden="true" />
                <span>Editar ficha</span>
              </button>
            )}
            <button
              ref={closeIconRef}
              type="button"
              className="meca-pdm-close-btn"
              onClick={handleClose}
              disabled={saving || uploadingImage}
              aria-label="Cerrar ficha de EPP"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </div>
        </header>

        <div
          className="meca-pdm-body"
          tabIndex={0}
          aria-label="Contenido de la ficha de EPP"
        >
          {error && (
            <div
              className="meca-sig-error-banner"
              role="alert"
              data-testid="ppe-detail-error"
            >
              {error}
            </div>
          )}

          {successMsg && (
            <div
              className="meca-pdm-success-banner"
              role="status"
              data-testid="ppe-detail-success"
            >
              ✓ {successMsg}
            </div>
          )}

          {/* 1. Información del equipo */}
          <section
            className="meca-pdm-section"
            aria-label="Información del equipo"
            data-testid="ppe-detail-equipment-section"
          >
            <div className="meca-pdm-hero">
              <div className="meca-pdm-image-box">
                <div className="meca-pdm-image-stage">
                  {imageSrc ? (
                    <img
                      src={imageSrc}
                      alt={displayName}
                      className="meca-pdm-image"
                      data-testid="ppe-detail-image"
                      onError={() => setImageLoadFailed(true)}
                    />
                  ) : (
                    <div
                      className="meca-pdm-image-empty"
                      data-testid="ppe-detail-no-image"
                    >
                      <span
                        className="meca-pdm-image-empty-icon"
                        aria-hidden="true"
                      >
                        <ImageOff size={22} />
                      </span>
                      <span className="meca-pdm-image-empty-title">
                        Sin imagen registrada
                      </span>
                      <span className="meca-pdm-image-empty-sub">
                        {canManagePpe && definition
                          ? 'Agrega una fotografía del equipo.'
                          : 'Este equipo aún no tiene imagen.'}
                      </span>
                    </div>
                  )}
                </div>

                {canManagePpe && definition && (
                  <div className="meca-pdm-image-controls">
                    <label
                      className={`meca-pdm-img-btn ${
                        !imageSrc ? 'meca-pdm-img-btn--accent' : ''
                      }`}
                      data-testid="ppe-detail-upload-label"
                    >
                      <Upload size={13} aria-hidden="true" />
                      <span>
                        {uploadingImage
                          ? 'Subiendo...'
                          : imageSrc
                            ? 'Cambiar imagen'
                            : 'Agregar imagen'}
                      </span>
                      <input
                        type="file"
                        accept="image/png,image/jpeg,image/webp"
                        disabled={uploadingImage || saving}
                        onChange={(e) => void handleImageChange(e)}
                        className="meca-sr-only"
                        data-testid="ppe-detail-image-input"
                      />
                    </label>
                    {definition.hasImage && (
                      <button
                        type="button"
                        className="meca-pdm-img-btn meca-pdm-img-btn--danger"
                        disabled={uploadingImage || saving}
                        onClick={() => void handleDeleteImage()}
                        data-testid="ppe-detail-delete-image-btn"
                      >
                        <Trash2 size={13} aria-hidden="true" />
                        <span>Quitar</span>
                      </button>
                    )}
                  </div>
                )}
              </div>

              <div className="meca-pdm-specs-col">
                <div className="meca-pdm-specs-grid">
                  <div className="meca-pdm-spec-tile">
                    <span className="meca-pdm-spec-label">Código</span>
                    <span className="meca-pdm-spec-value meca-pdm-spec-value--mono">
                      {displayCode}
                    </span>
                  </div>
                  <div className="meca-pdm-spec-tile">
                    <span className="meca-pdm-spec-label">Unidad</span>
                    <span className="meca-pdm-spec-value">{displayUom}</span>
                  </div>
                  <div className="meca-pdm-spec-tile">
                    <span className="meca-pdm-spec-label">Vida útil</span>
                    <span className="meca-pdm-spec-value">
                      {definition?.replacementDays
                        ? `${definition.replacementDays} días`
                        : 'Sin definir'}
                    </span>
                  </div>
                  <div className="meca-pdm-spec-tile">
                    <span className="meca-pdm-spec-label">Devolución</span>
                    <span className="meca-pdm-spec-value">
                      {definition
                        ? definition.requiresReturn
                          ? 'Obligatoria'
                          : 'No requerida'
                        : 'Sin catálogo'}
                    </span>
                  </div>
                </div>

                <div className="meca-pdm-desc-box">
                  <span className="meca-pdm-spec-label">
                    Descripción del artículo
                  </span>
                  <p className="meca-pdm-desc-text">
                    {displayDescription || (
                      <span className="meca-pdm-empty-text">
                        Sin descripción registrada en almacén.
                      </span>
                    )}
                  </p>
                </div>
              </div>
            </div>
          </section>

          {/* 2. Características, finalidad y recomendaciones (edición o lectura compacta) */}
          {editing && definition ? (
            <form
              id="ppe-detail-edit-form"
              className="meca-pdm-section meca-pdm-edit-form"
              onSubmit={(e) => void handleSaveProfile(e)}
              data-testid="ppe-detail-edit-form"
            >
              <h3 className="meca-pdm-block-title">Editar perfil del equipo</h3>

              <div className="meca-pdm-form-row">
                <div className="meca-sig-field">
                  <label className="meca-sig-label" htmlFor="ppe-edit-days">
                    Vida útil / Reposición (días)
                  </label>
                  <input
                    id="ppe-edit-days"
                    type="number"
                    min={1}
                    className="meca-sig-input"
                    value={replacementDays}
                    onChange={(e) => setReplacementDays(e.target.value)}
                    disabled={saving}
                    placeholder="Opcional"
                    data-testid="ppe-edit-days-input"
                  />
                </div>
                <div className="meca-pdm-checks">
                  <label className="meca-pdm-check-label">
                    <input
                      type="checkbox"
                      checked={requiresReturn}
                      onChange={(e) => setRequiresReturn(e.target.checked)}
                      disabled={saving}
                      data-testid="ppe-edit-requires-return"
                    />
                    <span>Requiere devolución</span>
                  </label>
                  <label className="meca-pdm-check-label">
                    <input
                      type="checkbox"
                      checked={active}
                      onChange={(e) => setActive(e.target.checked)}
                      disabled={saving}
                      data-testid="ppe-edit-active"
                    />
                    <span>Activo en catálogo</span>
                  </label>
                </div>
              </div>

              <div className="meca-sig-field">
                <label
                  className="meca-sig-label"
                  htmlFor="ppe-edit-characteristics"
                >
                  Características
                </label>
                <textarea
                  id="ppe-edit-characteristics"
                  className="meca-sig-textarea"
                  rows={2}
                  maxLength={2000}
                  value={characteristics}
                  onChange={(e) => setCharacteristics(e.target.value)}
                  disabled={saving}
                  placeholder="Material, talla, certificación o especificaciones verificadas..."
                  data-testid="ppe-edit-characteristics-input"
                />
              </div>

              <div className="meca-sig-field">
                <label className="meca-sig-label" htmlFor="ppe-edit-purpose">
                  Finalidad
                </label>
                <textarea
                  id="ppe-edit-purpose"
                  className="meca-sig-textarea"
                  rows={2}
                  maxLength={2000}
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value)}
                  disabled={saving}
                  placeholder="Propósito operativo o riesgo que cubre según ficha técnica..."
                  data-testid="ppe-edit-purpose-input"
                />
              </div>

              <div className="meca-sig-field">
                <label
                  className="meca-sig-label"
                  htmlFor="ppe-edit-recommendations"
                >
                  Recomendaciones de uso
                </label>
                <textarea
                  id="ppe-edit-recommendations"
                  className="meca-sig-textarea"
                  rows={2}
                  maxLength={2000}
                  value={usageRecommendations}
                  onChange={(e) => setUsageRecommendations(e.target.value)}
                  disabled={saving}
                  placeholder="Cuidados, inspección previa o almacenamiento..."
                  data-testid="ppe-edit-recommendations-input"
                />
              </div>
            </form>
          ) : (
            <section
              className="meca-pdm-guidance-grid"
              aria-label="Características, finalidad y recomendaciones"
              data-testid="ppe-detail-guidance-section"
            >
              <div
                className={`meca-pdm-compact-card ${
                  !definition?.characteristics ? 'is-empty' : ''
                }`}
              >
                <h3 className="meca-pdm-block-title">Características</h3>
                <p className="meca-pdm-block-text">
                  {definition?.characteristics || (
                    <span className="meca-pdm-empty-text">
                      Sin características registradas.
                    </span>
                  )}
                </p>
              </div>

              <div
                className={`meca-pdm-compact-card ${
                  !definition?.purpose ? 'is-empty' : ''
                }`}
              >
                <h3 className="meca-pdm-block-title">Finalidad</h3>
                <p className="meca-pdm-block-text">
                  {definition?.purpose || (
                    <span className="meca-pdm-empty-text">
                      No hay finalidad registrada para este equipo.
                    </span>
                  )}
                </p>
              </div>

              <div
                className={`meca-pdm-compact-card meca-pdm-compact-card--full ${
                  !definition?.usageRecommendations ? 'is-empty' : ''
                }`}
              >
                <h3 className="meca-pdm-block-title">Recomendaciones de uso</h3>
                <p className="meca-pdm-block-text">
                  {definition?.usageRecommendations || (
                    <span className="meca-pdm-empty-text">
                      No hay recomendaciones de uso registradas para este
                      equipo.
                    </span>
                  )}
                </p>
              </div>
            </section>
          )}

          {/* 3. Contexto de la entrega (solo si se abre desde Entregas y custodia) */}
          {assignment && (
            <section
              className="meca-pdm-section meca-pdm-section--delivery"
              aria-label="Contexto de la entrega"
              data-testid="ppe-detail-delivery-section"
            >
              <div className="meca-pdm-delivery-head">
                <h3 className="meca-pdm-block-title">Contexto de la entrega</h3>
                <span className={`meca-sig-pill ${statusMeta.toneClass}`}>
                  {effectiveStatus === 'EXPIRED' ? (
                    <AlertTriangle size={12} aria-hidden="true" />
                  ) : effectiveStatus === 'RETURNED' ? (
                    <RotateCcw size={12} aria-hidden="true" />
                  ) : effectiveStatus === 'REPLACED' ? (
                    <RefreshCw size={12} aria-hidden="true" />
                  ) : (
                    <CheckCircle2 size={12} aria-hidden="true" />
                  )}
                  <span>{statusMeta.label}</span>
                </span>
              </div>

              <div className="meca-pdm-specs-grid">
                <div className="meca-pdm-spec-item">
                  <span className="meca-pdm-spec-label">
                    Trabajador receptor
                  </span>
                  <span className="meca-pdm-spec-value">
                    {assignment.workerId}
                  </span>
                </div>
                <div className="meca-pdm-spec-item">
                  <span className="meca-pdm-spec-label">Cantidad</span>
                  <span className="meca-pdm-spec-value">
                    {assignment.quantity} {displayUom !== '—' ? displayUom : ''}
                  </span>
                </div>
                <div className="meca-pdm-spec-item">
                  <span className="meca-pdm-spec-label">Fecha de entrega</span>
                  <span className="meca-pdm-spec-value">
                    {new Date(assignment.deliveredAt).toLocaleDateString()}
                  </span>
                </div>
                <div className="meca-pdm-spec-item">
                  <span className="meca-pdm-spec-label">Vencimiento</span>
                  <span className="meca-pdm-spec-value">
                    {assignment.expiresAt
                      ? new Date(assignment.expiresAt).toLocaleDateString()
                      : 'Sin vencimiento'}
                  </span>
                </div>
                {assignment.notes && (
                  <div className="meca-pdm-spec-item meca-pdm-spec-item--full">
                    <span className="meca-pdm-spec-label">Observaciones</span>
                    <span className="meca-pdm-spec-value">
                      {assignment.notes}
                    </span>
                  </div>
                )}
              </div>
            </section>
          )}
        </div>

        <footer className="meca-pdm-footer">
          {editing && definition ? (
            <div className="meca-pdm-footer-actions">
              <button
                type="button"
                className="meca-pdm-cancel-btn"
                disabled={saving}
                onClick={() => {
                  syncFormFromDefinition(definition);
                  setEditing(false);
                  setError(null);
                }}
                data-testid="ppe-detail-cancel-edit-btn"
              >
                Cancelar edición
              </button>
              <button
                type="submit"
                form="ppe-detail-edit-form"
                className="meca-pdm-save-btn"
                disabled={saving}
                data-testid="ppe-detail-save-btn"
              >
                {saving ? 'Guardando...' : 'Guardar ficha'}
              </button>
            </div>
          ) : (
            <button
              type="button"
              className="meca-pdm-cancel-btn"
              onClick={handleClose}
              disabled={saving || uploadingImage}
              data-testid="ppe-detail-close-footer-btn"
            >
              Cerrar
            </button>
          )}
        </footer>
      </div>
    </div>
  );
};
