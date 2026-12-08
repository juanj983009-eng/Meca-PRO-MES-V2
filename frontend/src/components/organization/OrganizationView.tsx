import React, { useEffect, useState, useCallback, useMemo } from 'react';
import {
  Building2,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Cpu,
  Layers,
  MinusCircle,
  Plus,
  Search,
  ShieldCheck,
  X,
} from 'lucide-react';
import { organizationApi } from '../../api/organization';
import {
  adminApi,
  type CapabilityCatalogItem,
  type ShiftCatalogItem,
} from '../../api/adminApi';
import type { Area, Plant, Workstation } from '../../api/types';
import { useAuth } from '../../context/useAuth';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { CreateAreaModal } from './CreateAreaModal';
import { CreatePlantModal } from './CreatePlantModal';
import { CreateShiftModal } from './CreateShiftModal';
import { CreateWorkstationModal } from './CreateWorkstationModal';
import { WorkstationCapabilitiesModal } from './WorkstationCapabilitiesModal';
import '../../styles/organization.css';

const isStatusActive = (status: string): boolean => {
  const s = status.toUpperCase();
  return s === 'ACTIVA' || s === 'ACTIVO' || s === 'ACTIVE';
};

const WORKSTATIONS_PAGE_SIZE = 5;

export const OrganizationView: React.FC = () => {
  const { user, hasPermission, hasAnyPermission } = useAuth();

  const companyIds = useMemo(() => {
    const ids = new Set<string>();
    for (const s of user?.scopes ?? []) {
      if (s.scopeType === 'COMPANY' && s.companyId) {
        ids.add(s.companyId);
      }
    }
    return Array.from(ids);
  }, [user]);

  const hasCompanyScope = companyIds.length > 0;
  const canManagePlant = hasPermission('PLANTA_GESTIONAR');
  const canCreatePlant = canManagePlant && hasCompanyScope;
  const canManageWorkstation = hasPermission('ESTACION_GESTIONAR');
  const canViewShifts = hasPermission('PLANTA_VER');
  const canManageShifts = canManagePlant && hasCompanyScope;
  const canViewCapabilities = hasAnyPermission([
    'MAQUINA_VER',
    'MAQUINA_GESTIONAR',
    'ESTACION_GESTIONAR',
  ]);

  const canCreateAreaForPlant = useCallback(
    (plant: Plant | null): boolean => {
      if (!canManagePlant || !plant) return false;
      return Boolean(
        user?.scopes.some(
          (s) =>
            (s.scopeType === 'COMPANY' && s.companyId === plant.companyId) ||
            (s.scopeType === 'PLANT' && s.plantId === plant.id),
        ),
      );
    },
    [canManagePlant, user],
  );

  // Plants
  const [plants, setPlants] = useState<Plant[]>([]);
  const [loadingPlants, setLoadingPlants] = useState<boolean>(true);
  const [plantsError, setPlantsError] = useState<string | null>(null);

  // Areas & Workstations
  const [selectedPlant, setSelectedPlant] = useState<Plant | null>(null);
  const [areas, setAreas] = useState<Area[]>([]);
  const [loadingAreas, setLoadingAreas] = useState<boolean>(false);
  const [areasError, setAreasError] = useState<string | null>(null);

  const [selectedArea, setSelectedArea] = useState<Area | null>(null);
  const [workstations, setWorkstations] = useState<Workstation[]>([]);
  const [loadingWorkstations, setLoadingWorkstations] =
    useState<boolean>(false);
  const [workstationsError, setWorkstationsError] = useState<string | null>(
    null,
  );

  // Shifts
  const [shifts, setShifts] = useState<ShiftCatalogItem[]>([]);
  const [loadingShifts, setLoadingShifts] = useState<boolean>(false);
  const [shiftsError, setShiftsError] = useState<string | null>(null);

  // Capabilities
  const [capabilities, setCapabilities] = useState<CapabilityCatalogItem[]>([]);
  const [loadingCapabilities, setLoadingCapabilities] =
    useState<boolean>(false);
  const [capabilitiesError, setCapabilitiesError] = useState<string | null>(
    null,
  );

  // Mutation error banner
  const [mutationError, setMutationError] = useState<string | null>(null);

  // Create Plant Modal
  const [showCreatePlant, setShowCreatePlant] = useState<boolean>(false);

  // Create Area Modal
  const [showCreateArea, setShowCreateArea] = useState<boolean>(false);

  // Create Workstation Modal
  const [showCreateWorkstation, setShowCreateWorkstation] =
    useState<boolean>(false);

  // Assign Workstation Capabilities Modal
  const [editingWsCaps, setEditingWsCaps] = useState<Workstation | null>(null);
  const [wsCapsSuccess, setWsCapsSuccess] = useState<string | null>(null);

  // Workstations local search & pagination
  const [wsSearch, setWsSearch] = useState<string>('');
  const [wsPageState, setWsPageState] = useState<{
    areaId: string;
    page: number;
  }>({ areaId: '', page: 0 });

  // Create Shift Modal
  const [showCreateShift, setShowCreateShift] = useState<boolean>(false);

  const filteredWorkstations = useMemo(() => {
    const q = wsSearch.trim().toLowerCase();
    if (!q) return workstations;
    return workstations.filter(
      (ws) =>
        ws.code.toLowerCase().includes(q) || ws.name.toLowerCase().includes(q),
    );
  }, [workstations, wsSearch]);

  const currentAreaId = selectedArea?.id ?? '';
  const wsPage = wsPageState.areaId === currentAreaId ? wsPageState.page : 0;

  const handleWsSearchChange = useCallback(
    (nextSearch: string) => {
      setWsSearch(nextSearch);
      setWsPageState({ areaId: currentAreaId, page: 0 });
    },
    [currentAreaId],
  );

  const wsPageCount = Math.max(
    1,
    Math.ceil(filteredWorkstations.length / WORKSTATIONS_PAGE_SIZE),
  );
  const safeWsPage = Math.min(wsPage, wsPageCount - 1);
  const visibleWorkstations = useMemo(() => {
    const start = safeWsPage * WORKSTATIONS_PAGE_SIZE;
    return filteredWorkstations.slice(start, start + WORKSTATIONS_PAGE_SIZE);
  }, [filteredWorkstations, safeWsPage]);
  const wsRangeStart =
    filteredWorkstations.length === 0
      ? 0
      : safeWsPage * WORKSTATIONS_PAGE_SIZE + 1;
  const wsRangeEnd = Math.min(
    (safeWsPage + 1) * WORKSTATIONS_PAGE_SIZE,
    filteredWorkstations.length,
  );

  const fetchPlants = useCallback(async () => {
    setLoadingPlants(true);
    setPlantsError(null);
    try {
      const data = await organizationApi.getPlants();
      setPlants(data);
      if (data.length > 0) {
        setSelectedPlant((prev) =>
          prev && data.some((p) => p.id === prev.id) ? prev : data[0],
        );
      } else {
        setSelectedPlant(null);
      }
    } catch (err: unknown) {
      setPlantsError(
        err instanceof Error ? err.message : 'Error al cargar plantas',
      );
    } finally {
      setLoadingPlants(false);
    }
  }, []);

  const fetchAreas = useCallback(async (plantId: string) => {
    setLoadingAreas(true);
    setAreasError(null);
    try {
      const data = await organizationApi.getPlantAreas(plantId);
      setAreas(data);
      if (data.length > 0) {
        setSelectedArea((prev) =>
          prev && data.some((a) => a.id === prev.id) ? prev : data[0],
        );
      } else {
        setSelectedArea(null);
      }
    } catch (err: unknown) {
      setAreasError(
        err instanceof Error ? err.message : 'Error al cargar áreas',
      );
    } finally {
      setLoadingAreas(false);
    }
  }, []);

  const fetchWorkstations = useCallback(async (areaId: string) => {
    setLoadingWorkstations(true);
    setWorkstationsError(null);
    try {
      const data = await organizationApi.getAreaWorkstations(areaId);
      setWorkstations(data);
    } catch (err: unknown) {
      setWorkstationsError(
        err instanceof Error
          ? err.message
          : 'Error al cargar estaciones de trabajo',
      );
    } finally {
      setLoadingWorkstations(false);
    }
  }, []);

  const fetchShifts = useCallback(async () => {
    if (!canViewShifts) return;
    setLoadingShifts(true);
    setShiftsError(null);
    try {
      const data = await adminApi.getShifts();
      setShifts(data);
    } catch (err: unknown) {
      setShiftsError(formatApiErrorMessage(err, 'Error al cargar turnos'));
    } finally {
      setLoadingShifts(false);
    }
  }, [canViewShifts]);

  useEffect(() => {
    let isMounted = true;
    const init = async () => {
      try {
        const data = await organizationApi.getPlants();
        if (isMounted) {
          setPlants(data);
          if (data.length > 0) {
            setSelectedPlant(data[0]);
          }
        }
      } catch (err: unknown) {
        if (isMounted) {
          setPlantsError(
            err instanceof Error ? err.message : 'Error al cargar plantas',
          );
        }
      } finally {
        if (isMounted) {
          setLoadingPlants(false);
        }
      }
    };
    void init();
    return () => {
      isMounted = false;
    };
  }, []);

  useEffect(() => {
    if (!selectedPlant) {
      return;
    }
    let isMounted = true;
    const loadAreas = async () => {
      try {
        const data = await organizationApi.getPlantAreas(selectedPlant.id);
        if (isMounted) {
          setAreas(data);
          if (data.length > 0) {
            setSelectedArea(data[0]);
          } else {
            setSelectedArea(null);
          }
        }
      } catch (err: unknown) {
        if (isMounted) {
          setAreasError(
            err instanceof Error ? err.message : 'Error al cargar áreas',
          );
        }
      } finally {
        if (isMounted) {
          setLoadingAreas(false);
        }
      }
    };
    void loadAreas();
    return () => {
      isMounted = false;
    };
  }, [selectedPlant]);

  useEffect(() => {
    if (!selectedArea) {
      return;
    }
    let isMounted = true;
    const loadWorkstations = async () => {
      try {
        const data = await organizationApi.getAreaWorkstations(selectedArea.id);
        if (isMounted) {
          setWorkstations(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setWorkstationsError(
            err instanceof Error
              ? err.message
              : 'Error al cargar estaciones de trabajo',
          );
        }
      } finally {
        if (isMounted) {
          setLoadingWorkstations(false);
        }
      }
    };
    void loadWorkstations();
    return () => {
      isMounted = false;
    };
  }, [selectedArea]);

  useEffect(() => {
    if (!canViewShifts) return;
    let isMounted = true;
    const loadShifts = async () => {
      try {
        const data = await adminApi.getShifts();
        if (isMounted) {
          setShifts(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setShiftsError(formatApiErrorMessage(err, 'Error al cargar turnos'));
        }
      } finally {
        if (isMounted) {
          setLoadingShifts(false);
        }
      }
    };
    void loadShifts();
    return () => {
      isMounted = false;
    };
  }, [canViewShifts]);

  useEffect(() => {
    if (!canViewCapabilities) return;
    let isMounted = true;
    const loadCapabilities = async () => {
      try {
        const data = await adminApi.getAdminCapabilities();
        if (isMounted) {
          setCapabilities(data);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setCapabilitiesError(
            formatApiErrorMessage(err, 'Error al cargar capacidades'),
          );
        }
      } finally {
        if (isMounted) {
          setLoadingCapabilities(false);
        }
      }
    };
    void loadCapabilities();
    return () => {
      isMounted = false;
    };
  }, [canViewCapabilities]);

  const handleToggleShiftStatus = async (shift: ShiftCatalogItem) => {
    setMutationError(null);
    try {
      await adminApi.updateShiftStatus(shift.id, !shift.active);
      await fetchShifts();
    } catch (err: unknown) {
      setMutationError(
        formatApiErrorMessage(err, 'Error al actualizar estado del turno'),
      );
    }
  };

  return (
    <div data-testid="organization-view" className="meca-org-page">
      <header className="meca-org-header">
        <div className="meca-org-title-group">
          <span className="meca-org-eyebrow">
            <span className="meca-org-eyebrow-dot" aria-hidden="true" />
            <span>Jerarquía Física y Catálogos</span>
          </span>
          <h1 className="meca-org-title">Estructura Organizacional</h1>
          <p className="meca-org-subtitle">
            Jerarquía física de Plantas, Áreas, Estaciones, Turnos y Capacidades
          </p>
        </div>

        {canCreatePlant && (
          <button
            type="button"
            onClick={() => {
              setMutationError(null);
              setShowCreatePlant(true);
            }}
            data-testid="toggle-create-plant-btn"
            className="meca-org-btn meca-org-btn--primary"
            style={{ minHeight: '36px', padding: '0 14px' }}
          >
            <Plus size={15} aria-hidden="true" />
            <span>Nueva planta</span>
          </button>
        )}
      </header>

      {mutationError && (
        <div
          data-testid="org-mutation-error"
          role="alert"
          className="meca-org-error-state"
        >
          <p className="meca-org-error-msg">{mutationError}</p>
        </div>
      )}

      {loadingPlants && (
        <div
          className="meca-org-empty-state"
          data-testid="loading-state"
          role="status"
          aria-live="polite"
        >
          <p className="meca-org-empty-title">Cargando plantas...</p>
        </div>
      )}

      {plantsError && (
        <div
          className="meca-org-error-state"
          data-testid="error-state"
          role="alert"
        >
          <h3 className="meca-org-error-title">Error en Organización</h3>
          <p className="meca-org-error-msg">{plantsError}</p>
          <div>
            <button
              type="button"
              className="meca-org-btn meca-org-btn--sm"
              data-testid="error-retry-button"
              onClick={() => void fetchPlants()}
            >
              Reintentar
            </button>
          </div>
        </div>
      )}

      {!loadingPlants && !plantsError && plants.length === 0 && (
        <div className="meca-org-empty-state" data-testid="empty-state">
          <h3 className="meca-org-empty-title">No hay plantas disponibles</h3>
          <p className="meca-org-empty-msg">
            No se encontraron plantas dentro de sus scopes autorizados.
          </p>
        </div>
      )}

      {!loadingPlants && !plantsError && plants.length > 0 && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          {/* Plants section */}
          <section data-testid="plants-section" className="meca-org-section">
            <div className="meca-org-section-header">
              <h2 className="meca-org-section-title">
                <Building2 size={16} aria-hidden="true" />
                <span>Plantas Industriales ({plants.length})</span>
              </h2>
            </div>

            <div className="meca-org-table-wrap">
              <table
                data-testid="plants-table"
                className="meca-org-table meca-org-table--plants"
                aria-label="Plantas industriales"
              >
                <thead>
                  <tr>
                    <th scope="col" className="meca-org-th">
                      Planta
                    </th>
                    <th scope="col" className="meca-org-th">
                      Ubicación
                    </th>
                    <th scope="col" className="meca-org-th meca-org-col-status">
                      Estado
                    </th>
                    <th scope="col" className="meca-org-th meca-org-col-action">
                      Selección
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {plants.map((plant) => {
                    const isSelected = selectedPlant?.id === plant.id;
                    const active = isStatusActive(plant.status);
                    return (
                      <tr
                        key={plant.id}
                        data-testid={`plant-row-${plant.code}`}
                        aria-current={isSelected ? 'true' : undefined}
                        className={isSelected ? 'meca-org-row--selected' : ''}
                      >
                        <td className="meca-org-td">
                          <div className="meca-org-plant-cell">
                            <span className="meca-org-plant-name">
                              {plant.name}
                            </span>
                            <span className="meca-org-code meca-org-code--secondary">
                              {plant.code}
                            </span>
                          </div>
                        </td>
                        <td className="meca-org-td meca-org-secondary">
                          {plant.location || '—'}
                        </td>
                        <td className="meca-org-td meca-org-col-status">
                          <span
                            className={`meca-org-pill ${active ? 'meca-org-pill--ok' : 'meca-org-pill--muted'}`}
                          >
                            {active ? (
                              <CheckCircle2 size={12} aria-hidden="true" />
                            ) : (
                              <MinusCircle size={12} aria-hidden="true" />
                            )}
                            <span>{plant.status}</span>
                          </span>
                        </td>
                        <td className="meca-org-td meca-org-col-action">
                          {isSelected ? (
                            <span
                              className="meca-org-selected-state"
                              data-testid={`selected-plant-badge-${plant.code}`}
                            >
                              <CheckCircle2 size={13} aria-hidden="true" />
                              <span>Seleccionada</span>
                            </span>
                          ) : (
                            <button
                              type="button"
                              onClick={() => setSelectedPlant(plant)}
                              data-testid={`select-plant-${plant.code}`}
                              className="meca-org-btn meca-org-btn--sm"
                            >
                              Ver Áreas
                            </button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </section>

          {/* Hierarchy Breadcrumb */}
          <nav
            className="meca-org-breadcrumb"
            data-testid="org-hierarchy-breadcrumb"
            aria-label="Ruta jerárquica seleccionada"
          >
            <span className="meca-org-breadcrumb-step">
              <Building2 size={14} aria-hidden="true" />
              <span className="meca-org-breadcrumb-kicker">Planta:</span>
              <span>
                {selectedPlant
                  ? `${selectedPlant.code} — ${selectedPlant.name}`
                  : 'Ninguna'}
              </span>
            </span>
            <ChevronRight
              size={14}
              className="meca-org-breadcrumb-sep"
              aria-hidden="true"
            />
            <span className="meca-org-breadcrumb-step">
              <Layers size={14} aria-hidden="true" />
              <span className="meca-org-breadcrumb-kicker">Área:</span>
              <span>
                {selectedArea
                  ? `${selectedArea.code} — ${selectedArea.name}`
                  : !selectedPlant
                    ? '—'
                    : loadingAreas
                      ? 'Cargando...'
                      : areas.length === 0
                        ? 'Sin áreas registradas'
                        : 'Selecciona un área'}
              </span>
            </span>
            <ChevronRight
              size={14}
              className="meca-org-breadcrumb-sep"
              aria-hidden="true"
            />
            <span className="meca-org-breadcrumb-step">
              <Cpu size={14} aria-hidden="true" />
              <span className="meca-org-breadcrumb-kicker">Estaciones:</span>
              <span>
                {selectedArea
                  ? loadingWorkstations
                    ? 'Cargando...'
                    : `${workstations.length} ${workstations.length === 1 ? 'estación' : 'estaciones'}`
                  : !selectedPlant || (!loadingAreas && areas.length === 0)
                    ? '—'
                    : 'Pendiente de área'}
              </span>
            </span>
          </nav>

          {/* Areas and Workstations Split Grid */}
          {selectedPlant && (
            <div className="meca-org-split-grid">
              {/* Areas list */}
              <section data-testid="areas-section" className="meca-org-panel">
                <div className="meca-org-panel-head">
                  <h3 className="meca-org-panel-title">
                    Áreas de {selectedPlant.name} ({selectedPlant.code})
                  </h3>
                  {canCreateAreaForPlant(selectedPlant) && (
                    <button
                      type="button"
                      onClick={() => setShowCreateArea(true)}
                      data-testid="toggle-create-area-btn"
                      className="meca-org-btn meca-org-btn--sm"
                    >
                      + Nueva Área
                    </button>
                  )}
                </div>

                {loadingAreas && (
                  <div
                    className="meca-org-empty-state"
                    role="status"
                    aria-live="polite"
                  >
                    <p className="meca-org-empty-title">Cargando áreas...</p>
                  </div>
                )}
                {areasError && (
                  <div className="meca-org-error-state" role="alert">
                    <p className="meca-org-error-msg">{areasError}</p>
                  </div>
                )}
                {!loadingAreas && !areasError && areas.length === 0 && (
                  <div
                    className="meca-org-empty-state"
                    data-testid="areas-empty-state"
                  >
                    <h4 className="meca-org-empty-title">Sin áreas</h4>
                    <p className="meca-org-empty-msg">
                      Esta planta no cuenta con áreas registradas.
                    </p>
                  </div>
                )}

                {!loadingAreas && !areasError && areas.length > 0 && (
                  <div className="meca-org-list">
                    {areas.map((area) => {
                      const isAreaSelected = selectedArea?.id === area.id;
                      const active = isStatusActive(area.status);
                      return (
                        <button
                          type="button"
                          key={area.id}
                          data-testid={`area-card-${area.code}`}
                          aria-pressed={isAreaSelected}
                          onClick={() => setSelectedArea(area)}
                          className={`meca-org-area-row ${isAreaSelected ? 'meca-org-area-row--selected' : ''}`}
                        >
                          <div>
                            <div className="meca-org-area-name">
                              <span className="meca-org-code">{area.code}</span>{' '}
                              — {area.name}
                            </div>
                            <div className="meca-org-area-type">
                              Tipo: {area.areaType}
                            </div>
                          </div>
                          <span
                            className={`meca-org-pill ${active ? 'meca-org-pill--ok' : 'meca-org-pill--muted'}`}
                          >
                            {area.status}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                )}
              </section>

              {/* Workstations list */}
              <section
                data-testid="workstations-section"
                className="meca-org-panel"
              >
                <div className="meca-org-panel-head">
                  <h3 className="meca-org-panel-title">
                    Estaciones{' '}
                    {selectedArea
                      ? `en ${selectedArea.name} (${selectedArea.code})`
                      : ''}
                  </h3>
                  {selectedArea && canManageWorkstation && (
                    <button
                      type="button"
                      onClick={() => setShowCreateWorkstation(true)}
                      data-testid="toggle-create-workstation-btn"
                      className="meca-org-btn meca-org-btn--sm"
                    >
                      + Nueva Estación
                    </button>
                  )}
                </div>

                {wsCapsSuccess && (
                  <div
                    data-testid="ws-capabilities-success"
                    className="meca-org-feedback"
                    role="status"
                  >
                    ✓ {wsCapsSuccess}
                  </div>
                )}

                {!selectedArea && (
                  <div
                    className="meca-org-empty-state"
                    data-testid="workstations-no-area-state"
                  >
                    <h4 className="meca-org-empty-title">
                      Ninguna área seleccionada
                    </h4>
                    <p className="meca-org-empty-msg">
                      Seleccione un área para visualizar sus estaciones de
                      trabajo.
                    </p>
                  </div>
                )}

                {selectedArea && loadingWorkstations && (
                  <div
                    className="meca-org-empty-state"
                    role="status"
                    aria-live="polite"
                  >
                    <p className="meca-org-empty-title">
                      Cargando estaciones...
                    </p>
                  </div>
                )}
                {selectedArea && workstationsError && (
                  <div className="meca-org-error-state" role="alert">
                    <p className="meca-org-error-msg">{workstationsError}</p>
                  </div>
                )}
                {selectedArea &&
                  !loadingWorkstations &&
                  !workstationsError &&
                  workstations.length === 0 && (
                    <div
                      className="meca-org-empty-state"
                      data-testid="workstations-empty-state"
                    >
                      <h4 className="meca-org-empty-title">Sin estaciones</h4>
                      <p className="meca-org-empty-msg">
                        No hay estaciones asignadas a esta área.
                      </p>
                    </div>
                  )}

                {selectedArea &&
                  !loadingWorkstations &&
                  !workstationsError &&
                  workstations.length > 0 && (
                    <>
                      <div className="meca-org-ws-toolbar">
                        <div className="meca-org-ws-search-wrap">
                          <Search
                            size={14}
                            className="meca-org-ws-search-icon"
                            aria-hidden="true"
                          />
                          <input
                            type="search"
                            className="meca-org-input meca-org-ws-search-input"
                            placeholder="Buscar por código o nombre..."
                            aria-label="Buscar estaciones por código o nombre"
                            value={wsSearch}
                            onChange={(e) =>
                              handleWsSearchChange(e.target.value)
                            }
                            data-testid="workstations-search-input"
                          />
                          {wsSearch && (
                            <button
                              type="button"
                              className="meca-org-ws-search-clear"
                              onClick={() => handleWsSearchChange('')}
                              aria-label="Limpiar búsqueda de estaciones"
                              data-testid="workstations-search-clear"
                            >
                              <X size={13} aria-hidden="true" />
                            </button>
                          )}
                        </div>
                        <span
                          className="meca-org-ws-range"
                          data-testid="workstations-range-summary"
                        >
                          {filteredWorkstations.length > 0
                            ? `Mostrando ${wsRangeStart}–${wsRangeEnd} de ${filteredWorkstations.length} ${filteredWorkstations.length === 1 ? 'estación' : 'estaciones'}`
                            : `0 de ${workstations.length} estaciones`}
                          {wsSearch.trim() && filteredWorkstations.length > 0
                            ? ` (de ${workstations.length} en el área)`
                            : ''}
                        </span>
                      </div>

                      {filteredWorkstations.length === 0 ? (
                        <div
                          className="meca-org-empty-state"
                          data-testid="workstations-search-empty"
                        >
                          <h4 className="meca-org-empty-title">
                            Sin coincidencias
                          </h4>
                          <p className="meca-org-empty-msg">
                            No hay estaciones que coincidan con «
                            {wsSearch.trim()}».
                          </p>
                          <button
                            type="button"
                            className="meca-org-btn meca-org-btn--sm"
                            onClick={() => handleWsSearchChange('')}
                            data-testid="workstations-clear-search-btn"
                          >
                            Limpiar búsqueda
                          </button>
                        </div>
                      ) : (
                        <>
                          <div className="meca-org-list">
                            {visibleWorkstations.map((ws) => {
                              const active = isStatusActive(ws.status);
                              return (
                                <div
                                  key={ws.id}
                                  data-testid={`workstation-card-${ws.code}`}
                                  className="meca-org-ws-row"
                                >
                                  <div className="meca-org-ws-info">
                                    <div className="meca-org-ws-name">
                                      <span className="meca-org-code">
                                        {ws.code}
                                      </span>{' '}
                                      — {ws.name}
                                    </div>
                                    <div className="meca-org-ws-type">
                                      Tipo: {ws.workstationType}
                                    </div>
                                  </div>
                                  <div className="meca-org-ws-actions">
                                    <span
                                      className={`meca-org-pill ${active ? 'meca-org-pill--ok' : 'meca-org-pill--muted'}`}
                                    >
                                      {ws.status}
                                    </span>
                                    {canManageWorkstation && (
                                      <button
                                        type="button"
                                        onClick={() => {
                                          setEditingWsCaps(ws);
                                          setWsCapsSuccess(null);
                                        }}
                                        data-testid={`ws-capabilities-btn-${ws.code}`}
                                        className="meca-org-btn meca-org-btn--sm"
                                      >
                                        Capacidades
                                      </button>
                                    )}
                                  </div>
                                </div>
                              );
                            })}
                          </div>

                          {filteredWorkstations.length >
                            WORKSTATIONS_PAGE_SIZE && (
                            <nav
                              className="meca-org-pagination"
                              aria-label="Paginación de estaciones"
                              data-testid="workstations-pagination"
                            >
                              <span className="meca-org-pagination-info">
                                Página <strong>{safeWsPage + 1}</strong> de{' '}
                                <strong>{wsPageCount}</strong> (paginación
                                local)
                              </span>
                              <div className="meca-org-pagination-actions">
                                <button
                                  type="button"
                                  className="meca-org-btn meca-org-btn--sm"
                                  data-testid="workstations-prev-page"
                                  onClick={() =>
                                    setWsPageState({
                                      areaId: currentAreaId,
                                      page: Math.max(0, safeWsPage - 1),
                                    })
                                  }
                                  disabled={safeWsPage === 0}
                                >
                                  <ChevronLeft size={14} aria-hidden="true" />
                                  Anterior
                                </button>
                                <button
                                  type="button"
                                  className="meca-org-btn meca-org-btn--sm"
                                  data-testid="workstations-next-page"
                                  onClick={() =>
                                    setWsPageState({
                                      areaId: currentAreaId,
                                      page: Math.min(
                                        wsPageCount - 1,
                                        safeWsPage + 1,
                                      ),
                                    })
                                  }
                                  disabled={safeWsPage >= wsPageCount - 1}
                                >
                                  Siguiente
                                  <ChevronRight size={14} aria-hidden="true" />
                                </button>
                              </div>
                            </nav>
                          )}
                        </>
                      )}
                    </>
                  )}
              </section>
            </div>
          )}
        </div>
      )}

      {/* Shifts & Capabilities Catalog Grid */}
      {(canViewShifts || canViewCapabilities) && (
        <div className="meca-org-catalog-grid" data-testid="org-catalog-grid">
          {/* Shifts Catalog Section */}
          {canViewShifts && (
            <section
              data-testid="shifts-section"
              className="meca-org-section meca-org-section--catalog"
            >
              <div className="meca-org-section-header">
                <h2 className="meca-org-section-title">
                  <Clock size={16} aria-hidden="true" />
                  <span>Turnos Operativos ({shifts.length})</span>
                </h2>
                {canManageShifts && (
                  <button
                    type="button"
                    onClick={() => setShowCreateShift(true)}
                    data-testid="toggle-create-shift-btn"
                    className="meca-org-btn meca-org-btn--sm"
                  >
                    + Nuevo Turno
                  </button>
                )}
              </div>

              {loadingShifts && (
                <div
                  className="meca-org-empty-state"
                  style={{ margin: '14px' }}
                  role="status"
                  aria-live="polite"
                >
                  <p className="meca-org-empty-title">Cargando turnos...</p>
                </div>
              )}
              {shiftsError && (
                <div
                  className="meca-org-error-state"
                  style={{ margin: '14px' }}
                  role="alert"
                >
                  <p className="meca-org-error-msg">{shiftsError}</p>
                </div>
              )}
              {!loadingShifts && !shiftsError && shifts.length === 0 && (
                <div
                  className="meca-org-empty-state"
                  style={{ margin: '14px' }}
                >
                  <h3 className="meca-org-empty-title">Sin turnos</h3>
                  <p className="meca-org-empty-msg">
                    No hay turnos registrados en su empresa.
                  </p>
                </div>
              )}
              {!loadingShifts && !shiftsError && shifts.length > 0 && (
                <div className="meca-org-table-wrap">
                  <table
                    className="meca-org-table"
                    aria-label="Turnos operativos"
                  >
                    <thead>
                      <tr>
                        <th scope="col" className="meca-org-th">
                          Código
                        </th>
                        <th scope="col" className="meca-org-th">
                          Nombre
                        </th>
                        <th scope="col" className="meca-org-th">
                          Horario
                        </th>
                        <th scope="col" className="meca-org-th">
                          Estado
                        </th>
                        {canManageShifts && (
                          <th scope="col" className="meca-org-th">
                            Acción
                          </th>
                        )}
                      </tr>
                    </thead>
                    <tbody>
                      {shifts.map((shift) => (
                        <tr
                          key={shift.id}
                          data-testid={`shift-row-${shift.code}`}
                        >
                          <td className="meca-org-td meca-org-code meca-org-code--secondary">
                            {shift.code}
                          </td>
                          <td className="meca-org-td meca-org-shift-name">
                            {shift.name}
                          </td>
                          <td className="meca-org-td meca-org-shift-time">
                            {shift.startTime} – {shift.endTime}
                          </td>
                          <td className="meca-org-td">
                            <span
                              className={`meca-org-pill ${shift.active ? 'meca-org-pill--ok' : 'meca-org-pill--muted'}`}
                            >
                              {shift.active ? (
                                <CheckCircle2 size={12} aria-hidden="true" />
                              ) : (
                                <MinusCircle size={12} aria-hidden="true" />
                              )}
                              <span>
                                {shift.active ? 'Activo' : 'Inactivo'}
                              </span>
                            </span>
                          </td>
                          {canManageShifts && (
                            <td className="meca-org-td">
                              <button
                                type="button"
                                onClick={() =>
                                  void handleToggleShiftStatus(shift)
                                }
                                data-testid={`toggle-shift-${shift.code}`}
                                className={`meca-org-btn meca-org-btn--sm ${
                                  shift.active
                                    ? 'meca-org-btn--danger'
                                    : 'meca-org-btn--ok'
                                }`}
                              >
                                {shift.active ? 'Desactivar' : 'Activar'}
                              </button>
                            </td>
                          )}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          )}

          {/* Admin Capabilities Catalog Section */}
          {canViewCapabilities && (
            <section
              data-testid="capabilities-section"
              className="meca-org-section meca-org-section--catalog"
            >
              <div className="meca-org-section-header">
                <h2 className="meca-org-section-title">
                  <ShieldCheck size={16} aria-hidden="true" />
                  <span>
                    Catálogo Global de Capacidades ({capabilities.length})
                  </span>
                </h2>
                <span className="meca-org-pill meca-org-pill--info">
                  Catálogo global · Solo lectura
                </span>
              </div>

              {loadingCapabilities && (
                <div
                  className="meca-org-empty-state"
                  style={{ margin: '14px' }}
                  role="status"
                  aria-live="polite"
                >
                  <p className="meca-org-empty-title">
                    Cargando capacidades...
                  </p>
                </div>
              )}
              {capabilitiesError && (
                <div
                  className="meca-org-error-state"
                  style={{ margin: '14px' }}
                  role="alert"
                >
                  <p className="meca-org-error-msg">{capabilitiesError}</p>
                </div>
              )}
              {!loadingCapabilities &&
                !capabilitiesError &&
                capabilities.length === 0 && (
                  <div
                    className="meca-org-empty-state"
                    style={{ margin: '14px' }}
                  >
                    <h3 className="meca-org-empty-title">Sin capacidades</h3>
                    <p className="meca-org-empty-msg">
                      No hay capacidades registradas.
                    </p>
                  </div>
                )}
              {!loadingCapabilities &&
                !capabilitiesError &&
                capabilities.length > 0 && (
                  <div className="meca-org-table-wrap">
                    <table
                      className="meca-org-table"
                      aria-label="Catálogo global de capacidades"
                    >
                      <thead>
                        <tr>
                          <th scope="col" className="meca-org-th">
                            Código
                          </th>
                          <th scope="col" className="meca-org-th">
                            Nombre
                          </th>
                          <th scope="col" className="meca-org-th">
                            Descripción
                          </th>
                        </tr>
                      </thead>
                      <tbody>
                        {capabilities.map((cap) => (
                          <tr
                            key={cap.id}
                            data-testid={`capability-row-${cap.code}`}
                          >
                            <td className="meca-org-td meca-org-code meca-org-code--secondary">
                              {cap.code}
                            </td>
                            <td className="meca-org-td meca-org-name">
                              {cap.name}
                            </td>
                            <td className="meca-org-td meca-org-secondary">
                              {cap.description || '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
            </section>
          )}
        </div>
      )}

      <CreatePlantModal
        isOpen={Boolean(canCreatePlant && showCreatePlant)}
        companyIds={companyIds}
        onClose={() => setShowCreatePlant(false)}
        onSuccess={async (created) => {
          await fetchPlants();
          setSelectedPlant(created);
        }}
      />

      <CreateAreaModal
        isOpen={Boolean(
          selectedPlant &&
          canCreateAreaForPlant(selectedPlant) &&
          showCreateArea,
        )}
        plant={selectedPlant}
        onClose={() => setShowCreateArea(false)}
        onSuccess={async () => {
          if (selectedPlant) {
            await fetchAreas(selectedPlant.id);
          }
        }}
      />

      <CreateShiftModal
        isOpen={Boolean(canManageShifts && showCreateShift)}
        companyIds={companyIds}
        onClose={() => setShowCreateShift(false)}
        onSuccess={fetchShifts}
      />

      <CreateWorkstationModal
        isOpen={Boolean(
          selectedArea && canManageWorkstation && showCreateWorkstation,
        )}
        plant={selectedPlant}
        area={selectedArea}
        onClose={() => setShowCreateWorkstation(false)}
        onSuccess={async () => {
          if (selectedArea) {
            await fetchWorkstations(selectedArea.id);
          }
        }}
      />

      <WorkstationCapabilitiesModal
        isOpen={Boolean(editingWsCaps && canManageWorkstation)}
        workstation={editingWsCaps}
        capabilities={capabilities}
        loadingCatalog={loadingCapabilities}
        catalogError={capabilitiesError}
        canEdit={canManageWorkstation}
        onClose={() => setEditingWsCaps(null)}
        onSuccess={(res) => {
          setWsCapsSuccess(
            `Capacidades actualizadas para ${res.resourceCode}: ${
              res.capabilityCodes.length > 0
                ? res.capabilityCodes.join(', ')
                : 'ninguna'
            }`,
          );
        }}
      />
    </div>
  );
};
