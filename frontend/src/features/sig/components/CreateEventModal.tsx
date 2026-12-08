import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { AlertTriangle, X } from 'lucide-react';
import { sigApi } from '../../../api/sigApi';
import type {
  Area,
  CreateSigEventRequest,
  Plant,
  SigEventType,
  SigSeverity,
} from '../../../api/types';
import { EVENT_SEVERITY_LABELS, EVENT_TYPE_LABELS } from '../sig.types';
import { MecaDateTimePicker } from '../../../components/common/MecaDateTimePicker';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

export interface CreateEventModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess: () => void;
  plants: Plant[];
  areas: Area[];
  companyId?: string;
  onPlantChange?: (plantId: string) => void;
}

export const CreateEventModal: React.FC<CreateEventModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
  plants,
  areas,
  companyId,
  onPlantChange,
}) => {
  const titleId = useId();
  const titleInputRef = useRef<HTMLInputElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const [plantId, setPlantId] = useState<string>(
    plants.length > 0 ? plants[0].id : '',
  );
  const [areaId, setAreaId] = useState<string>(
    areas.length > 0 ? areas[0].id : '',
  );
  const [eventType, setEventType] = useState<SigEventType>('INCIDENT');
  const [severity, setSeverity] = useState<SigSeverity>('LOW');
  const [title, setTitle] = useState<string>('');
  const [description, setDescription] = useState<string>('');
  const [occurredAt, setOccurredAt] = useState<string>(
    new Date().toISOString().slice(0, 16),
  );
  const [immediateActionsTaken, setImmediateActionsTaken] =
    useState<string>('');
  const [witnesses, setWitnesses] = useState<string>('');
  const [injuriesReported, setInjuriesReported] = useState<string>('');
  const [reporterWorkerId, setReporterWorkerId] = useState<string>('');

  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const effectivePlantId = plantId || (plants.length > 0 ? plants[0].id : '');
  const effectiveAreaId =
    areaId && areas.some((a) => a.id === areaId)
      ? areaId
      : areas.length > 0
        ? areas[0].id
        : '';

  const handleClose = useCallback(() => {
    if (submitting) return;
    setError(null);
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose, submitting]);

  useEffect(() => {
    if (!isOpen) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    titleInputRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape' && !submitting) {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, submitting, handleClose]);

  const handlePlantSelect = (e: React.ChangeEvent<HTMLSelectElement>) => {
    const pId = e.target.value;
    setPlantId(pId);
    setAreaId('');
    if (onPlantChange) {
      onPlantChange(pId);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (
      !effectivePlantId ||
      !effectiveAreaId ||
      !title.trim() ||
      !description.trim() ||
      !occurredAt
    ) {
      setError('Complete todos los campos obligatorios (*).');
      return;
    }

    setSubmitting(true);
    setError(null);

    try {
      const selectedPlant = plants.find((p) => p.id === effectivePlantId);
      const effectiveCompanyId =
        companyId ||
        selectedPlant?.companyId ||
        '00000000-0000-0000-0000-000000000001';

      const payload: CreateSigEventRequest = {
        companyId: effectiveCompanyId,
        plantId: effectivePlantId,
        areaId: effectiveAreaId || undefined,
        type: eventType,
        severity,
        title: title.trim(),
        description: description.trim(),
        occurredAt: new Date(occurredAt).toISOString(),
        immediateAction: immediateActionsTaken.trim() || undefined,
        affectedWorkerId: reporterWorkerId.trim() || undefined,
      };

      await sigApi.createEvent(payload);
      const opener = previousFocusRef.current;
      previousFocusRef.current = null;
      onSuccess();
      onClose();
      if (opener && typeof opener.focus === 'function') {
        window.setTimeout(() => {
          opener.focus();
        }, 0);
      }
    } catch (err: unknown) {
      setError(
        formatApiErrorMessage(err, 'Error al registrar el evento de seguridad'),
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (!isOpen) return null;

  return (
    <div
      className="meca-sem-backdrop"
      data-testid="modal-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-sem-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <form
          id="create-sig-event-form"
          onSubmit={handleSubmit}
          className="meca-sem-form-shell"
          noValidate
        >
          <header className="meca-sem-header">
            <div className="meca-sem-header-main">
              <div className="meca-sem-title-row">
                <span className="meca-sem-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-sem-title">
                  Registrar evento de seguridad
                </h2>
              </div>
              <p className="meca-sem-subtitle">
                Documenta incidentes, condiciones inseguras o hallazgos
                operativos.
              </p>
            </div>

            <button
              type="button"
              className="meca-sem-close-icon"
              onClick={handleClose}
              disabled={submitting}
              aria-label="Cerrar registro de evento"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-sem-body">
            {error && (
              <div
                className="meca-sem-error-banner"
                role="alert"
                data-testid="create-event-error"
              >
                <AlertTriangle
                  size={18}
                  className="meca-sem-error-icon"
                  aria-hidden="true"
                />
                <div className="meca-sem-error-text">
                  <p className="meca-sem-error-title">
                    No se pudo registrar el evento
                  </p>
                  <p className="meca-sem-error-msg">{error}</p>
                </div>
              </div>
            )}

            <section
              className="meca-sem-section"
              aria-label="Ubicación y clasificación"
            >
              <div className="meca-sem-section-head">
                <h3 className="meca-sem-section-title">
                  Ubicación y clasificación
                </h3>
                <span className="meca-sem-badge meca-sem-badge--required">
                  Campos obligatorios *
                </span>
              </div>

              <div className="meca-sem-grid meca-sem-grid--2">
                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-plant">
                    Planta<span className="meca-sem-required">*</span>
                  </label>
                  <MecaSelect
                    id="event-plant"
                    value={effectivePlantId}
                    onChange={(val) =>
                      handlePlantSelect({
                        target: { value: val },
                      } as React.ChangeEvent<HTMLSelectElement>)
                    }
                    disabled={submitting}
                    required
                    testId="select-event-plant"
                    options={[
                      { value: '', label: '-- Seleccione Planta --' },
                      ...plants.map((p) => ({
                        value: p.id,
                        label: `${p.name} (${p.code})`,
                      })),
                    ]}
                  />
                </div>

                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-area">
                    Área<span className="meca-sem-required">*</span>
                  </label>
                  <MecaSelect
                    id="event-area"
                    value={effectiveAreaId}
                    onChange={setAreaId}
                    disabled={submitting}
                    required
                    testId="select-event-area"
                    options={[
                      { value: '', label: '-- Seleccione Área --' },
                      ...areas.map((a) => ({
                        value: a.id,
                        label: `${a.name} (${a.code})`,
                      })),
                    ]}
                  />
                </div>

                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-type">
                    Tipo de evento<span className="meca-sem-required">*</span>
                  </label>
                  <MecaSelect
                    id="event-type"
                    value={eventType}
                    onChange={(val) => setEventType(val as SigEventType)}
                    disabled={submitting}
                    required
                    testId="select-event-type"
                    options={Object.entries(EVENT_TYPE_LABELS).map(
                      ([key, label]) => ({
                        value: key,
                        label,
                      }),
                    )}
                  />
                </div>

                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-severity">
                    Severidad inicial
                    <span className="meca-sem-required">*</span>
                  </label>
                  <MecaSelect
                    id="event-severity"
                    value={severity}
                    onChange={(val) => setSeverity(val as SigSeverity)}
                    disabled={submitting}
                    required
                    testId="select-event-severity"
                    options={Object.entries(EVENT_SEVERITY_LABELS).map(
                      ([key, label]) => ({
                        value: key,
                        label,
                      }),
                    )}
                  />
                </div>
              </div>
            </section>

            <section
              className="meca-sem-section"
              aria-label="Detalle del evento"
            >
              <div className="meca-sem-section-head">
                <h3 className="meca-sem-section-title">Detalle del evento</h3>
              </div>

              <div className="meca-sem-grid meca-sem-grid--title-date">
                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-title">
                    Título del evento
                    <span className="meca-sem-required">*</span>
                  </label>
                  <input
                    ref={titleInputRef}
                    id="event-title"
                    type="text"
                    className="meca-sem-input"
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                    placeholder="Ej: Derrame de lubricante en zona de prensas"
                    disabled={submitting}
                    required
                    data-testid="input-event-title"
                  />
                </div>

                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-occurred-at">
                    Fecha y hora<span className="meca-sem-required">*</span>
                  </label>
                  <MecaDateTimePicker
                    id="event-occurred-at"
                    value={occurredAt}
                    onChange={setOccurredAt}
                    disabled={submitting}
                    required
                    ariaLabel="Fecha y hora del evento"
                    testId="input-event-occurred-at"
                  />
                </div>
              </div>

              <div className="meca-sem-field">
                <label className="meca-sem-label" htmlFor="event-description">
                  Descripción detallada
                  <span className="meca-sem-required">*</span>
                </label>
                <textarea
                  id="event-description"
                  className="meca-sem-textarea"
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Detalle las circunstancias, factores observados y estado de la zona..."
                  disabled={submitting}
                  required
                  data-testid="input-event-description"
                />
              </div>
            </section>

            <section
              className="meca-sem-section"
              aria-label="Seguimiento y personas"
            >
              <div className="meca-sem-section-head">
                <h3 className="meca-sem-section-title">
                  Seguimiento y personas
                </h3>
                <span className="meca-sem-badge meca-sem-badge--optional">
                  Opcional
                </span>
              </div>

              <div className="meca-sem-field">
                <label className="meca-sem-label" htmlFor="event-actions">
                  Acciones inmediatas tomadas
                </label>
                <textarea
                  id="event-actions"
                  className="meca-sem-textarea"
                  rows={2}
                  value={immediateActionsTaken}
                  onChange={(e) => setImmediateActionsTaken(e.target.value)}
                  placeholder="Ej: Se colocó cinta de señalización y material absorbente."
                  disabled={submitting}
                  data-testid="input-event-immediate-actions"
                />
              </div>

              <div className="meca-sem-grid meca-sem-grid--3">
                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-witnesses">
                    Testigos
                  </label>
                  <input
                    id="event-witnesses"
                    type="text"
                    className="meca-sem-input"
                    value={witnesses}
                    onChange={(e) => setWitnesses(e.target.value)}
                    placeholder="Nombres o cargos"
                    disabled={submitting}
                    data-testid="input-event-witnesses"
                  />
                </div>

                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-injuries">
                    Lesiones / daños reportados
                  </label>
                  <input
                    id="event-injuries"
                    type="text"
                    className="meca-sem-input"
                    value={injuriesReported}
                    onChange={(e) => setInjuriesReported(e.target.value)}
                    placeholder="Ej: Contusión leve"
                    disabled={submitting}
                    data-testid="input-event-injuries"
                  />
                </div>

                <div className="meca-sem-field">
                  <label className="meca-sem-label" htmlFor="event-reporter">
                    Trabajador que reporta (ID o UUID)
                  </label>
                  <input
                    id="event-reporter"
                    type="text"
                    className="meca-sem-input"
                    value={reporterWorkerId}
                    onChange={(e) => setReporterWorkerId(e.target.value)}
                    placeholder="Opcional"
                    disabled={submitting}
                    data-testid="input-event-reporter"
                  />
                </div>
              </div>
            </section>
          </div>

          <footer className="meca-sem-footer">
            <span className="meca-sem-footer-hint">
              Los campos marcados con * son obligatorios.
            </span>
            <div className="meca-sem-footer-actions">
              <button
                type="button"
                className="meca-sem-btn-cancel"
                onClick={handleClose}
                disabled={submitting}
                data-testid="cancel-create-event"
              >
                Cancelar
              </button>
              <button
                type="submit"
                form="create-sig-event-form"
                className="meca-sem-btn-confirm"
                disabled={submitting}
                data-testid="submit-create-event"
              >
                {submitting ? 'Registrando...' : 'Registrar evento'}
              </button>
            </div>
          </footer>
        </form>
      </div>
    </div>
  );
};
