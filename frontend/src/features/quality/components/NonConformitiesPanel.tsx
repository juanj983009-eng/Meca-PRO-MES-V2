import React, { useState } from 'react';
import { Plus } from 'lucide-react';
import type {
  NonConformityDetail,
  QualityInspectionDetail,
} from '../quality.types';
import { formatDefectCode, formatDisposition } from '../utils/qualityLabels';
import { Button } from '../../../components/common/Button';
import { CreateNonConformityModal } from './CreateNonConformityModal';
import { DispositionModal } from './DispositionModal';
import { ReleaseModal } from './ReleaseModal';

export interface NonConformitiesPanelProps {
  inspection: QualityInspectionDetail | null;
  hpCode: string;
  canCreateNc: boolean;
  canDisposeNc: boolean;
  canRelease: boolean;
  onRefresh: () => void;
}

export const NonConformitiesPanel: React.FC<NonConformitiesPanelProps> = ({
  inspection,
  hpCode,
  canCreateNc,
  canDisposeNc,
  canRelease,
  onRefresh,
}) => {
  const [createNcModalOpen, setCreateNcModalOpen] = useState<boolean>(false);
  const [releaseModalOpen, setReleaseModalOpen] = useState<boolean>(false);
  const [selectedNcForDisposition, setSelectedNcForDisposition] =
    useState<NonConformityDetail | null>(null);

  if (!inspection || inspection.status !== 'COMPLETED') {
    return null;
  }

  const nonConformities = inspection.nonConformities || [];
  const totalNonConforming = inspection.nonconformingQty ?? 0;
  const registeredNcQty = nonConformities.reduce(
    (acc, nc) => acc + (nc.affectedQty || 0),
    0,
  );
  const availableQty = Math.max(0, totalNonConforming - registeredNcQty);

  const canShowCreateNc =
    canCreateNc && totalNonConforming > 0 && availableQty > 0;
  const canShowRelease =
    canRelease && (inspection.conformingQty ?? 0) > 0 && !inspection.release;

  return (
    <section
      className="meca-quality-card"
      data-testid="non-conformities-panel"
      aria-labelledby="nc-panel-title"
    >
      <div className="meca-quality-card-header">
        <h3 id="nc-panel-title" className="meca-quality-card-title">
          No Conformidades y Liberación
        </h3>
        <div className="meca-quality-header-actions">
          {canShowRelease && (
            <Button
              variant="primary"
              size="sm"
              dominant
              data-testid="btn-open-release-modal"
              onClick={() => setReleaseModalOpen(true)}
            >
              Liberar conformes ({inspection.conformingQty})
            </Button>
          )}

          {canShowCreateNc && (
            <Button
              variant="danger"
              size="sm"
              icon={<Plus size={16} aria-hidden="true" />}
              data-testid="btn-open-create-nc-modal"
              onClick={() => setCreateNcModalOpen(true)}
            >
              Registrar No Conformidad ({availableQty} pend.)
            </Button>
          )}
        </div>
      </div>

      {nonConformities.length === 0 ? (
        <p className="meca-quality-empty-text" data-testid="nc-empty-message">
          No se registraron no conformidades.
        </p>
      ) : (
        <div className="meca-quality-table-wrap">
          <table className="meca-quality-table" data-testid="nc-table">
            <thead>
              <tr>
                <th scope="col">Cant. Afectada</th>
                <th scope="col">Defecto</th>
                <th scope="col">Descripción</th>
                <th scope="col">Disposición</th>
                <th scope="col">Detalle Disposición</th>
                {canDisposeNc && (
                  <th scope="col" className="meca-quality-table-th-actions">
                    Acciones
                  </th>
                )}
              </tr>
            </thead>
            <tbody>
              {nonConformities.map((nc) => (
                <tr key={nc.id} data-testid={`nc-row-${nc.id}`}>
                  <td className="meca-quality-nc-qty">{nc.affectedQty}</td>
                  <td className="meca-quality-nc-defect">
                    {formatDefectCode(nc.defectCode)}
                  </td>
                  <td className="meca-quality-nc-desc">{nc.description}</td>
                  <td className="meca-quality-nc-disp">
                    <span
                      className={`meca-quality-disposition-pill ${
                        nc.disposition === 'REWORK'
                          ? 'meca-quality-disposition-pill--rework'
                          : nc.disposition === 'SCRAP'
                            ? 'meca-quality-disposition-pill--scrap'
                            : 'meca-quality-disposition-pill--pending'
                      }`}
                    >
                      <span
                        className="meca-quality-disposition-dot"
                        aria-hidden="true"
                      />
                      {formatDisposition(nc.disposition)}
                    </span>
                  </td>
                  <td className="meca-quality-nc-detail">
                    {nc.disposition === 'REWORK' && nc.reworkCycle && (
                      <div>
                        <strong>Ciclo #{nc.reworkCycle.cycleNumber}:</strong>{' '}
                        {nc.reworkCycle.reworkQty} unds a reproceso
                      </div>
                    )}
                    {nc.disposition === 'SCRAP' && nc.scrapRecord && (
                      <div>
                        <strong>Motivo:</strong> {nc.scrapRecord.reasonCode}
                        {nc.scrapRecord.notes && ` (${nc.scrapRecord.notes})`}
                      </div>
                    )}
                    {nc.disposition === 'PENDING' && (
                      <span className="meca-quality-nc-detail-muted">
                        Pendiente de decisión
                      </span>
                    )}
                  </td>
                  {canDisposeNc && (
                    <td className="meca-quality-table-td-actions">
                      {nc.disposition === 'PENDING' && (
                        <Button
                          variant="secondary"
                          size="sm"
                          className="meca-quality-dispose-btn"
                          data-testid={`btn-dispose-nc-${nc.id}`}
                          onClick={() => setSelectedNcForDisposition(nc)}
                        >
                          Disponer
                        </Button>
                      )}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* Modals */}
      {createNcModalOpen && (
        <CreateNonConformityModal
          isOpen={createNcModalOpen}
          onClose={() => setCreateNcModalOpen(false)}
          inspection={inspection}
          onCreated={onRefresh}
        />
      )}

      {releaseModalOpen && (
        <ReleaseModal
          isOpen={releaseModalOpen}
          onClose={() => setReleaseModalOpen(false)}
          inspection={inspection}
          onReleased={onRefresh}
        />
      )}

      {selectedNcForDisposition && (
        <DispositionModal
          isOpen={Boolean(selectedNcForDisposition)}
          onClose={() => setSelectedNcForDisposition(null)}
          nonConformity={selectedNcForDisposition}
          hpCode={hpCode}
          onDisposed={onRefresh}
        />
      )}
    </section>
  );
};
