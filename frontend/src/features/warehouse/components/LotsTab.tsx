import React, { useMemo, useState } from 'react';
import { AlertTriangle, Layers, Search } from 'lucide-react';
import type { Lot } from '../../../api/types';
import { MecaSelect } from '../../../components/common/MecaSelect';

export interface LotsTabProps {
  lots: Lot[];
  loading: boolean;
  error?: string | null;
  onRetry?: () => void;
}

const ORIGIN_LABELS: Record<string, string> = {
  PROD: 'Origen: Producción',
  EXT: 'Origen: Externo (Proveedor)',
};

export const LotsTab: React.FC<LotsTabProps> = ({
  lots,
  loading,
  error = null,
  onRetry,
}) => {
  const [search, setSearch] = useState<string>('');
  const [selectedOrigin, setSelectedOrigin] = useState<string>('');

  const filteredLots = useMemo(() => {
    const term = search.trim().toLowerCase();
    return lots.filter((lot) => {
      const isProd = lot.hpId != null;
      if (selectedOrigin === 'PROD' && !isProd) {
        return false;
      }
      if (selectedOrigin === 'EXT' && isProd) {
        return false;
      }
      if (!term) return true;
      const matchesLot = lot.lotNumber.toLowerCase().includes(term);
      const matchesItem = lot.itemCode
        ? lot.itemCode.toLowerCase().includes(term)
        : false;
      const matchesSupp = lot.supplierLot
        ? lot.supplierLot.toLowerCase().includes(term)
        : false;
      return matchesLot || matchesItem || matchesSupp;
    });
  }, [lots, selectedOrigin, search]);

  const hasActiveFilters = Boolean(search.trim() || selectedOrigin);

  const clearFilters = () => {
    setSearch('');
    setSelectedOrigin('');
  };

  const emptyMessage = useMemo(() => {
    if (!hasActiveFilters) {
      return 'No hay lotes registrados.';
    }
    if (selectedOrigin && !search.trim()) {
      const label = ORIGIN_LABELS[selectedOrigin] || selectedOrigin;
      return `No se encontraron lotes para ${label}.`;
    }
    return 'No se encontraron lotes para los filtros aplicados.';
  }, [hasActiveFilters, selectedOrigin, search]);

  return (
    <div
      className="meca-wh-section meca-warehouse-lots-tab"
      data-testid="tab-content-lots"
    >
      {/* Toolbar / Filters */}
      <div
        className="meca-wh-stock-toolbar"
        role="region"
        aria-label="Filtros de lotes"
      >
        <div className="meca-wh-stock-controls">
          <div className="meca-wh-stock-search-wrap">
            <Search
              size={15}
              className="meca-wh-stock-search-icon"
              aria-hidden="true"
            />
            <input
              type="search"
              placeholder="Buscar por lote, artículo o lote de proveedor..."
              aria-label="Buscar por lote, artículo o lote de proveedor"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="meca-wh-input meca-wh-stock-search"
              data-testid="input-lots-search"
            />
          </div>

          <div className="meca-wh-stock-select">
            <MecaSelect
              size="sm"
              value={selectedOrigin}
              onChange={setSelectedOrigin}
              ariaLabel="Filtrar por origen del lote"
              testId="select-lots-origin"
              options={[
                { value: '', label: '— Todos los orígenes —' },
                { value: 'PROD', label: 'Origen: Producción' },
                { value: 'EXT', label: 'Origen: Externo (Proveedor)' },
              ]}
            />
          </div>

          {hasActiveFilters && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-ghost meca-wh-btn-sm"
              onClick={clearFilters}
              data-testid="btn-clear-lots-filters"
            >
              Limpiar
            </button>
          )}
        </div>

        <div
          className="meca-wh-stock-summary"
          data-testid="lots-summary"
          aria-live="polite"
        >
          Mostrando <strong>{filteredLots.length}</strong> de{' '}
          <strong>{lots.length}</strong> lotes
        </div>
      </div>

      {/* Lots Table */}
      {loading ? (
        <div
          className="meca-wh-panel meca-wh-empty-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-wh-empty-title">Cargando lotes...</p>
        </div>
      ) : error ? (
        <div className="meca-wh-panel meca-wh-empty-state" role="alert">
          <AlertTriangle
            size={24}
            className="meca-wh-empty-icon"
            aria-hidden="true"
          />
          <p className="meca-wh-empty-title">{error}</p>
          {onRetry && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
              onClick={onRetry}
            >
              Reintentar
            </button>
          )}
        </div>
      ) : filteredLots.length === 0 ? (
        <div
          className="meca-wh-panel meca-wh-empty-state"
          data-testid="lots-empty-state"
        >
          <Layers size={24} className="meca-wh-empty-icon" aria-hidden="true" />
          <p className="meca-wh-empty-title">{emptyMessage}</p>
          {hasActiveFilters && (
            <button
              type="button"
              className="meca-wh-btn meca-wh-btn-secondary meca-wh-btn-sm"
              onClick={clearFilters}
              data-testid="btn-reset-lots-filters"
            >
              Restablecer filtros
            </button>
          )}
        </div>
      ) : (
        <div className="meca-wh-panel">
          <div className="meca-wh-table-wrap">
            <table
              className="meca-wh-table meca-wh-stock-table"
              aria-label="Lotes de inventario"
            >
              <thead>
                <tr>
                  <th scope="col">Número de Lote</th>
                  <th scope="col">Artículo</th>
                  <th scope="col">Origen</th>
                  <th scope="col">Lote Proveedor</th>
                  <th scope="col">Hoja de Proceso (HP)</th>
                  <th scope="col">Fecha de Creación</th>
                </tr>
              </thead>
              <tbody>
                {filteredLots.map((lot) => {
                  const isProd = lot.hpId != null;
                  return (
                    <tr key={lot.id} data-testid={`lot-row-${lot.lotNumber}`}>
                      <td className="meca-wh-recent-code">{lot.lotNumber}</td>
                      <td className="meca-wh-mono">{lot.itemCode || '—'}</td>
                      <td>
                        {isProd ? (
                          <span className="meca-badge meca-badge-movement-production">
                            Producción
                          </span>
                        ) : (
                          <span className="meca-badge meca-badge-movement-receipt">
                            Externo
                          </span>
                        )}
                      </td>
                      <td className="meca-wh-mono">{lot.supplierLot || '—'}</td>
                      <td className="meca-wh-mono">
                        {lot.hpId ? lot.hpId.slice(0, 8) + '...' : '—'}
                      </td>
                      <td className="meca-wh-recent-date">
                        {new Date(lot.createdAt).toLocaleDateString()}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};
