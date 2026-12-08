import React, { useEffect, useState, useCallback, useMemo } from 'react';
import {
  Ban,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Cpu,
  MinusCircle,
  Plus,
  Search,
  Tablet,
} from 'lucide-react';
import { resourcesApi } from '../../api/resources';
import type { Device, DeviceStatus, Machine } from '../../api/types';
import { useAuth } from '../../context/useAuth';
import { TransferMachineModal } from './TransferMachineModal';
import { MachineHistoryModal } from './MachineHistoryModal';
import { MachineCapabilitiesModal } from './MachineCapabilitiesModal';
import { CreateMachineModal } from './CreateMachineModal';
import { DeviceTokenModal } from './DeviceTokenModal';
import { AssignDeviceModal } from './AssignDeviceModal';
import { MecaSelect } from '../common/MecaSelect';
import '../../styles/resources.css';

const PAGE_SIZE = 10;

function getMachineStatusTone(status: string): string {
  const s = status.toUpperCase();
  if (s === 'OPERATIVA' || s === 'DISPONIBLE') return 'meca-resources-pill--ok';
  if (s === 'EN_PRODUCCION') return 'meca-resources-pill--info';
  if (s === 'MANTENIMIENTO' || s === 'DETENIDA') {
    return 'meca-resources-pill--warning';
  }
  if (s === 'FUERA_DE_SERVICIO') return 'meca-resources-pill--danger';
  return 'meca-resources-pill--muted';
}

const DEVICE_STATUS_CONFIG: Record<
  DeviceStatus,
  { label: string; tone: string }
> = {
  PROVISIONED: { label: 'Aprovisionado', tone: 'meca-resources-pill--ok' },
  UNPROVISIONED: {
    label: 'Sin aprovisionar',
    tone: 'meca-resources-pill--warning',
  },
  REVOKED: { label: 'Revocado', tone: 'meca-resources-pill--danger' },
  INACTIVE: { label: 'Inactivo', tone: 'meca-resources-pill--muted' },
};

export const ResourcesView: React.FC = () => {
  const { user, scopes, hasPermission } = useAuth();
  const [activeTab, setActiveTab] = useState<'machines' | 'devices'>(
    'machines',
  );

  const companyIds = useMemo(() => {
    const effectiveScopes =
      scopes && scopes.length > 0 ? scopes : (user?.scopes ?? []);
    const ids = new Set<string>();
    for (const s of effectiveScopes) {
      if (s.scopeType === 'COMPANY' && s.companyId) {
        ids.add(s.companyId);
      }
    }
    return Array.from(ids);
  }, [scopes, user]);

  const canManageMachines = hasPermission('MAQUINA_GESTIONAR');
  const canCreateMachine = canManageMachines && companyIds.length > 0;

  // Filters & local pagination
  const [machineSearch, setMachineSearch] = useState<string>('');
  const [machineStatusFilter, setMachineStatusFilter] = useState<string>('ALL');
  const [machinesPage, setMachinesPage] = useState<number>(0);

  const [deviceSearch, setDeviceSearch] = useState<string>('');
  const [deviceStatusFilter, setDeviceStatusFilter] = useState<string>('ALL');
  const [devicesPage, setDevicesPage] = useState<number>(0);

  // Machines state
  const [machines, setMachines] = useState<Machine[]>([]);
  const [loadingMachines, setLoadingMachines] = useState<boolean>(true);
  const [machinesError, setMachinesError] = useState<string | null>(null);
  const [machineToTransfer, setMachineToTransfer] = useState<Machine | null>(
    null,
  );
  const [machineForHistory, setMachineForHistory] = useState<Machine | null>(
    null,
  );

  // Devices state
  const [devices, setDevices] = useState<Device[]>([]);
  const [loadingDevices, setLoadingDevices] = useState<boolean>(true);
  const [devicesError, setDevicesError] = useState<string | null>(null);
  const [deviceToAssign, setDeviceToAssign] = useState<Device | null>(null);

  // Token Provisioning Modal state
  const [tokenModalOpen, setTokenModalOpen] = useState<boolean>(false);
  const [tokenModalDeviceCode, setTokenModalDeviceCode] = useState<string>('');
  const [rawProvisionedToken, setRawProvisionedToken] = useState<string | null>(
    null,
  );

  // Machine creation & capabilities state
  const [mutationError, setMutationError] = useState<string | null>(null);
  const [showCreateMachine, setShowCreateMachine] = useState<boolean>(false);

  const [editingMachineCaps, setEditingMachineCaps] = useState<Machine | null>(
    null,
  );
  const [machineCapsSuccess, setMachineCapsSuccess] = useState<string | null>(
    null,
  );

  const fetchMachines = useCallback(async () => {
    setLoadingMachines(true);
    setMachinesError(null);
    try {
      const data = await resourcesApi.getMachines();
      setMachines(data);
    } catch (err: unknown) {
      setMachinesError(
        err instanceof Error ? err.message : 'Error al cargar máquinas',
      );
    } finally {
      setLoadingMachines(false);
    }
  }, []);

  const fetchDevices = useCallback(async () => {
    setLoadingDevices(true);
    setDevicesError(null);
    try {
      const data = await resourcesApi.getDevices();
      setDevices(data);
    } catch (err: unknown) {
      setDevicesError(
        err instanceof Error ? err.message : 'Error al cargar dispositivos',
      );
    } finally {
      setLoadingDevices(false);
    }
  }, []);

  useEffect(() => {
    let isMounted = true;
    const init = async () => {
      try {
        const [machinesData, devicesData] = await Promise.all([
          resourcesApi.getMachines(),
          resourcesApi.getDevices(),
        ]);
        if (isMounted) {
          setMachines(machinesData);
          setDevices(devicesData);
        }
      } catch (err: unknown) {
        if (isMounted) {
          setMachinesError(
            err instanceof Error ? err.message : 'Error al cargar recursos',
          );
        }
      } finally {
        if (isMounted) {
          setLoadingMachines(false);
          setLoadingDevices(false);
        }
      }
    };
    void init();
    return () => {
      isMounted = false;
    };
  }, []);

  const handleProvisionToken = async (device: Device) => {
    try {
      const res = await resourcesApi.provisionDevice(device.id);
      setTokenModalDeviceCode(device.code);
      setRawProvisionedToken(res.deviceToken);
      setTokenModalOpen(true);
      void fetchDevices();
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Error al aprovisionar token');
    }
  };

  const handleRotateToken = async (device: Device) => {
    if (
      !window.confirm(
        `¿Confirmar rotación de token para ${device.code}? El token anterior será revocado de inmediato.`,
      )
    ) {
      return;
    }
    try {
      const res = await resourcesApi.rotateToken(device.id);
      setTokenModalDeviceCode(device.code);
      setRawProvisionedToken(res.deviceToken);
      setTokenModalOpen(true);
      void fetchDevices();
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Error al rotar token');
    }
  };

  const handleRevokeToken = async (device: Device) => {
    if (
      !window.confirm(
        `¿Revocar token técnico del dispositivo ${device.code}? Quedará inoperativo hasta nuevo aprovisionamiento.`,
      )
    ) {
      return;
    }
    try {
      await resourcesApi.revokeDeviceToken(device.id);
      void fetchDevices();
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Error al revocar token');
    }
  };

  const handleCloseTokenModal = () => {
    // Crucial security requirement: erase raw token from UI state immediately
    setRawProvisionedToken(null);
    setTokenModalDeviceCode('');
    setTokenModalOpen(false);
  };

  // Filtered & paginated Machines
  const filteredMachines = useMemo(() => {
    const q = machineSearch.trim().toLowerCase();
    return machines.filter((m) => {
      if (
        machineStatusFilter !== 'ALL' &&
        m.operationalStatus !== machineStatusFilter
      ) {
        return false;
      }
      if (!q) return true;
      const station = m.currentLocation
        ? `${m.currentLocation.workstationCode} ${m.currentLocation.workstationName} ${m.currentLocation.plantName || ''} ${m.currentLocation.areaName || ''}`
        : '';
      return (
        m.code.toLowerCase().includes(q) ||
        m.name.toLowerCase().includes(q) ||
        (m.manufacturer || '').toLowerCase().includes(q) ||
        (m.model || '').toLowerCase().includes(q) ||
        station.toLowerCase().includes(q)
      );
    });
  }, [machines, machineSearch, machineStatusFilter]);

  const machinesPageCount = Math.max(
    1,
    Math.ceil(filteredMachines.length / PAGE_SIZE),
  );
  const safeMachinesPage = Math.min(machinesPage, machinesPageCount - 1);
  const machinesStart =
    filteredMachines.length === 0 ? 0 : safeMachinesPage * PAGE_SIZE + 1;
  const machinesEnd = Math.min(
    filteredMachines.length,
    (safeMachinesPage + 1) * PAGE_SIZE,
  );
  const visibleMachines = useMemo(
    () =>
      filteredMachines.slice(
        safeMachinesPage * PAGE_SIZE,
        (safeMachinesPage + 1) * PAGE_SIZE,
      ),
    [filteredMachines, safeMachinesPage],
  );

  // Filtered & paginated Devices
  const filteredDevices = useMemo(() => {
    const q = deviceSearch.trim().toLowerCase();
    return devices.filter((d) => {
      if (deviceStatusFilter !== 'ALL' && d.status !== deviceStatusFilter) {
        return false;
      }
      if (!q) return true;
      const ws = d.currentWorkstation
        ? `${d.currentWorkstation.code} ${d.currentWorkstation.name}`
        : '';
      return (
        d.code.toLowerCase().includes(q) ||
        d.name.toLowerCase().includes(q) ||
        d.deviceType.toLowerCase().includes(q) ||
        ws.toLowerCase().includes(q)
      );
    });
  }, [devices, deviceSearch, deviceStatusFilter]);

  const devicesPageCount = Math.max(
    1,
    Math.ceil(filteredDevices.length / PAGE_SIZE),
  );
  const safeDevicesPage = Math.min(devicesPage, devicesPageCount - 1);
  const devicesStart =
    filteredDevices.length === 0 ? 0 : safeDevicesPage * PAGE_SIZE + 1;
  const devicesEnd = Math.min(
    filteredDevices.length,
    (safeDevicesPage + 1) * PAGE_SIZE,
  );
  const visibleDevices = useMemo(
    () =>
      filteredDevices.slice(
        safeDevicesPage * PAGE_SIZE,
        (safeDevicesPage + 1) * PAGE_SIZE,
      ),
    [filteredDevices, safeDevicesPage],
  );

  return (
    <div className="meca-resources-workspace" data-testid="resources-view">
      <header className="meca-resources-header">
        <div className="meca-resources-header-top">
          <div className="meca-resources-title-group">
            <span className="meca-resources-eyebrow">
              <span className="meca-resources-eyebrow-dot" aria-hidden="true" />
              <span>Activos de Planta y Terminales</span>
            </span>
            <h1 className="meca-resources-title">
              Recursos Industriales y Dispositivos
            </h1>
            <p className="meca-resources-subtitle">
              Control de maquinaria, asignaciones operativas y terminales de
              taller
            </p>
          </div>

          {activeTab === 'machines' && canCreateMachine && (
            <button
              type="button"
              onClick={() => {
                setMutationError(null);
                setShowCreateMachine(true);
              }}
              data-testid="toggle-create-machine-btn"
              className="meca-btn-resource-action meca-btn-resource-action--primary"
              style={{ minHeight: '36px', padding: '0 14px' }}
            >
              <Plus size={15} aria-hidden="true" />
              <span>Nueva máquina</span>
            </button>
          )}
        </div>

        <nav
          className="meca-resources-tabs"
          aria-label="Secciones de recursos industriales"
        >
          <button
            type="button"
            onClick={() => setActiveTab('machines')}
            data-testid="tab-machines"
            className={`meca-resources-tab-btn ${activeTab === 'machines' ? 'meca-resources-tab-btn--active' : ''}`}
          >
            <Cpu size={15} aria-hidden="true" />
            <span>Máquinas</span>
            <span className="meca-resources-tab-count">{machines.length}</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('devices')}
            data-testid="tab-devices"
            className={`meca-resources-tab-btn ${activeTab === 'devices' ? 'meca-resources-tab-btn--active' : ''}`}
          >
            <Tablet size={15} aria-hidden="true" />
            <span>Dispositivos / Tablets</span>
            <span className="meca-resources-tab-count">{devices.length}</span>
          </button>
        </nav>
      </header>

      {/* Machines Tab */}
      {activeTab === 'machines' && (
        <section
          data-testid="machines-section"
          style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
        >
          {mutationError && (
            <div
              data-testid="resources-mutation-error"
              role="alert"
              className="meca-resources-error-state"
            >
              <p className="meca-resources-error-msg">{mutationError}</p>
            </div>
          )}

          {machineCapsSuccess && (
            <div
              data-testid="machine-capabilities-success"
              className="meca-resources-feedback"
              role="status"
            >
              ✓ {machineCapsSuccess}
            </div>
          )}

          <div
            className="meca-resources-toolbar"
            role="region"
            aria-label="Filtros de máquinas"
          >
            <div className="meca-resources-filters">
              <div className="meca-resources-search-wrap">
                <Search
                  size={15}
                  className="meca-resources-search-icon"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  className="meca-resources-search-input"
                  placeholder="Buscar por código, nombre, estación..."
                  aria-label="Buscar máquinas"
                  value={machineSearch}
                  onChange={(e) => {
                    setMachineSearch(e.target.value);
                    setMachinesPage(0);
                  }}
                  data-testid="machines-search-input"
                />
              </div>

              <MecaSelect
                size="sm"
                ariaLabel="Filtrar máquinas por estado"
                value={machineStatusFilter}
                onChange={(val) => {
                  setMachineStatusFilter(val);
                  setMachinesPage(0);
                }}
                testId="machines-status-filter"
                options={[
                  { value: 'ALL', label: 'Todos los estados' },
                  { value: 'OPERATIVA', label: 'Operativa' },
                  { value: 'EN_PRODUCCION', label: 'En producción' },
                  { value: 'MANTENIMIENTO', label: 'Mantenimiento' },
                  { value: 'DETENIDA', label: 'Detenida' },
                  { value: 'FUERA_DE_SERVICIO', label: 'Fuera de servicio' },
                ]}
              />
            </div>

            <div
              className="meca-resources-summary"
              data-testid="machines-summary"
              aria-live="polite"
            >
              {filteredMachines.length === 0 ? (
                <span>0 máquinas</span>
              ) : (
                <span>
                  Mostrando{' '}
                  <strong>
                    {machinesStart}–{machinesEnd}
                  </strong>{' '}
                  de <strong>{filteredMachines.length}</strong>
                  {(machineSearch.trim() || machineStatusFilter !== 'ALL') &&
                  machines.length !== filteredMachines.length
                    ? ` (total: ${machines.length})`
                    : ''}
                </span>
              )}
            </div>
          </div>

          {loadingMachines && (
            <div
              className="meca-resources-empty-state"
              role="status"
              aria-live="polite"
            >
              <p className="meca-resources-empty-title">
                Cargando maquinaria...
              </p>
            </div>
          )}

          {machinesError && (
            <div
              className="meca-resources-error-state"
              data-testid="error-state"
              role="alert"
            >
              <h3 className="meca-resources-error-title">
                Error al cargar máquinas
              </h3>
              <p className="meca-resources-error-msg">{machinesError}</p>
              <div>
                <button
                  type="button"
                  className="meca-btn-resource-action"
                  onClick={() => void fetchMachines()}
                >
                  Reintentar
                </button>
              </div>
            </div>
          )}

          {!loadingMachines &&
            !machinesError &&
            filteredMachines.length === 0 && (
              <div
                className="meca-resources-empty-state"
                data-testid="machines-empty-state"
              >
                <h3 className="meca-resources-empty-title">
                  {machines.length === 0
                    ? 'No hay máquinas disponibles'
                    : 'Sin máquinas coincidentes'}
                </h3>
                <p className="meca-resources-empty-msg">
                  {machines.length === 0
                    ? 'No se encontraron máquinas en las plantas autorizadas para su scope.'
                    : 'No se encontraron máquinas para los filtros aplicados.'}
                </p>
                {machines.length > 0 &&
                  (machineSearch.trim() || machineStatusFilter !== 'ALL') && (
                    <button
                      type="button"
                      className="meca-btn-resource-action"
                      onClick={() => {
                        setMachineSearch('');
                        setMachineStatusFilter('ALL');
                        setMachinesPage(0);
                      }}
                    >
                      Restablecer filtros
                    </button>
                  )}
              </div>
            )}

          {!loadingMachines &&
            !machinesError &&
            filteredMachines.length > 0 && (
              <div className="meca-resources-table-card">
                <div className="meca-resources-table-wrap">
                  <table
                    data-testid="machines-table"
                    className="meca-resources-table"
                    aria-label="Maquinaria industrial"
                  >
                    <thead>
                      <tr>
                        <th scope="col">Código</th>
                        <th scope="col">Nombre</th>
                        <th scope="col">Fabricante / Modelo</th>
                        <th scope="col">Estado</th>
                        <th scope="col">Estación actual</th>
                        <th scope="col">Ubicación derivada</th>
                        <th scope="col">Acciones</th>
                      </tr>
                    </thead>
                    <tbody>
                      {visibleMachines.map((m) => (
                        <tr key={m.id} data-testid={`machine-row-${m.code}`}>
                          <td>
                            <span className="meca-tech-code">{m.code}</span>
                          </td>
                          <td>
                            <div className="meca-resources-name">{m.name}</div>
                          </td>
                          <td className="meca-resource-secondary">
                            {m.manufacturer || m.model
                              ? `${m.manufacturer || ''} ${m.model || ''}`.trim()
                              : '—'}
                          </td>
                          <td>
                            <span
                              className={`meca-resources-pill ${getMachineStatusTone(m.operationalStatus)}`}
                            >
                              {m.operationalStatus}
                            </span>
                          </td>
                          <td data-testid={`machine-station-${m.code}`}>
                            {m.currentLocation ? (
                              <span>
                                <span className="meca-tech-code">
                                  {m.currentLocation.workstationCode}
                                </span>{' '}
                                - {m.currentLocation.workstationName}
                              </span>
                            ) : (
                              <span className="meca-resource-empty-val">
                                Sin estación
                              </span>
                            )}
                          </td>
                          <td className="meca-resource-secondary">
                            {m.currentLocation
                              ? `${m.currentLocation.plantName || m.currentLocation.plantCode} / ${m.currentLocation.areaName || m.currentLocation.areaCode}`
                              : '—'}
                          </td>
                          <td>
                            <div className="meca-resource-actions">
                              <button
                                type="button"
                                onClick={() => setMachineForHistory(m)}
                                data-testid={`history-machine-${m.code}`}
                                className="meca-btn-resource-action"
                              >
                                Historial
                              </button>
                              {hasPermission('MAQUINA_TRASLADAR') &&
                                (m.currentLocation !== null ||
                                  companyIds.includes(m.companyId)) && (
                                  <button
                                    type="button"
                                    onClick={() => setMachineToTransfer(m)}
                                    data-testid={`transfer-machine-${m.code}`}
                                    className="meca-btn-resource-action meca-btn-resource-action--primary"
                                  >
                                    Trasladar
                                  </button>
                                )}
                              {canManageMachines &&
                                (m.currentLocation !== null ||
                                  companyIds.includes(m.companyId)) && (
                                  <button
                                    type="button"
                                    onClick={() => {
                                      setMachineCapsSuccess(null);
                                      setMutationError(null);
                                      setEditingMachineCaps(m);
                                    }}
                                    data-testid={`machine-capabilities-btn-${m.code}`}
                                    className="meca-btn-resource-action"
                                  >
                                    Capacidades
                                  </button>
                                )}
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {filteredMachines.length > PAGE_SIZE && (
                  <div
                    className="meca-resources-pagination"
                    role="navigation"
                    aria-label="Paginación de máquinas"
                  >
                    <span className="meca-resources-pagination-info">
                      Página <strong>{safeMachinesPage + 1}</strong> de{' '}
                      <strong>{machinesPageCount}</strong> (paginación local)
                    </span>
                    <div className="meca-resources-pagination-actions">
                      <button
                        type="button"
                        className="meca-btn-resource-action"
                        data-testid="machines-prev-page"
                        onClick={() =>
                          setMachinesPage((prev) => Math.max(0, prev - 1))
                        }
                        disabled={safeMachinesPage === 0}
                      >
                        <ChevronLeft size={14} aria-hidden="true" />
                        Anterior
                      </button>
                      <button
                        type="button"
                        className="meca-btn-resource-action"
                        data-testid="machines-next-page"
                        onClick={() =>
                          setMachinesPage((prev) =>
                            Math.min(machinesPageCount - 1, prev + 1),
                          )
                        }
                        disabled={safeMachinesPage >= machinesPageCount - 1}
                      >
                        Siguiente
                        <ChevronRight size={14} aria-hidden="true" />
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
        </section>
      )}

      {/* Devices Tab */}
      {activeTab === 'devices' && (
        <section
          data-testid="devices-section"
          style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
        >
          <div
            className="meca-resources-toolbar"
            role="region"
            aria-label="Filtros de dispositivos"
          >
            <div className="meca-resources-filters">
              <div className="meca-resources-search-wrap">
                <Search
                  size={15}
                  className="meca-resources-search-icon"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  className="meca-resources-search-input"
                  placeholder="Buscar por código, nombre, tipo o estación..."
                  aria-label="Buscar dispositivos"
                  value={deviceSearch}
                  onChange={(e) => {
                    setDeviceSearch(e.target.value);
                    setDevicesPage(0);
                  }}
                  data-testid="devices-search-input"
                />
              </div>

              <MecaSelect
                size="sm"
                ariaLabel="Filtrar dispositivos por estado"
                value={deviceStatusFilter}
                onChange={(val) => {
                  setDeviceStatusFilter(val);
                  setDevicesPage(0);
                }}
                testId="devices-status-filter"
                options={[
                  { value: 'ALL', label: 'Todos los estados' },
                  { value: 'PROVISIONED', label: 'Aprovisionado' },
                  { value: 'UNPROVISIONED', label: 'Sin aprovisionar' },
                  { value: 'REVOKED', label: 'Revocado' },
                  { value: 'INACTIVE', label: 'Inactivo' },
                ]}
              />
            </div>

            <div
              className="meca-resources-summary"
              data-testid="devices-summary"
              aria-live="polite"
            >
              {filteredDevices.length === 0 ? (
                <span>0 dispositivos</span>
              ) : (
                <span>
                  Mostrando{' '}
                  <strong>
                    {devicesStart}–{devicesEnd}
                  </strong>{' '}
                  de <strong>{filteredDevices.length}</strong>
                  {(deviceSearch.trim() || deviceStatusFilter !== 'ALL') &&
                  devices.length !== filteredDevices.length
                    ? ` (total: ${devices.length})`
                    : ''}
                </span>
              )}
            </div>
          </div>

          {loadingDevices && (
            <div
              className="meca-resources-empty-state"
              role="status"
              aria-live="polite"
            >
              <p className="meca-resources-empty-title">
                Cargando dispositivos...
              </p>
            </div>
          )}

          {devicesError && (
            <div
              className="meca-resources-error-state"
              data-testid="error-state"
              role="alert"
            >
              <h3 className="meca-resources-error-title">
                Error al cargar dispositivos
              </h3>
              <p className="meca-resources-error-msg">{devicesError}</p>
              <div>
                <button
                  type="button"
                  className="meca-btn-resource-action"
                  onClick={() => void fetchDevices()}
                >
                  Reintentar
                </button>
              </div>
            </div>
          )}

          {!loadingDevices && !devicesError && filteredDevices.length === 0 && (
            <div
              className="meca-resources-empty-state"
              data-testid="devices-empty-state"
            >
              <h3 className="meca-resources-empty-title">
                {devices.length === 0
                  ? 'No hay dispositivos'
                  : 'Sin dispositivos coincidentes'}
              </h3>
              <p className="meca-resources-empty-msg">
                {devices.length === 0
                  ? 'No se encontraron terminales ni tablets registradas.'
                  : 'No se encontraron dispositivos para los filtros aplicados.'}
              </p>
              {devices.length > 0 &&
                (deviceSearch.trim() || deviceStatusFilter !== 'ALL') && (
                  <button
                    type="button"
                    className="meca-btn-resource-action"
                    onClick={() => {
                      setDeviceSearch('');
                      setDeviceStatusFilter('ALL');
                      setDevicesPage(0);
                    }}
                  >
                    Restablecer filtros
                  </button>
                )}
            </div>
          )}

          {!loadingDevices && !devicesError && filteredDevices.length > 0 && (
            <div className="meca-resources-table-card">
              <div className="meca-resources-table-wrap">
                <table
                  data-testid="devices-table"
                  className="meca-resources-table"
                  aria-label="Dispositivos y tablets"
                >
                  <thead>
                    <tr>
                      <th scope="col">Dispositivo</th>
                      <th scope="col">Tipo</th>
                      <th scope="col">Estado</th>
                      <th scope="col">Estación actual</th>
                      <th scope="col">Acciones</th>
                    </tr>
                  </thead>
                  <tbody>
                    {visibleDevices.map((d) => {
                      const statusCfg = DEVICE_STATUS_CONFIG[d.status] || {
                        label: d.status,
                        tone: 'meca-resources-pill--muted',
                      };
                      return (
                        <tr key={d.id} data-testid={`device-row-${d.code}`}>
                          <td>
                            <div className="meca-resources-device-cell">
                              <span className="meca-resources-name">
                                {d.name}
                              </span>
                              <span className="meca-resources-device-code">
                                {d.code}
                              </span>
                            </div>
                          </td>
                          <td className="meca-resource-secondary">
                            {d.deviceType}
                          </td>
                          <td>
                            <span
                              className={`meca-resources-pill ${statusCfg.tone}`}
                            >
                              {d.status === 'PROVISIONED' ? (
                                <CheckCircle2 size={12} aria-hidden="true" />
                              ) : d.status === 'UNPROVISIONED' ? (
                                <Clock size={12} aria-hidden="true" />
                              ) : d.status === 'REVOKED' ? (
                                <Ban size={12} aria-hidden="true" />
                              ) : (
                                <MinusCircle size={12} aria-hidden="true" />
                              )}
                              <span>{statusCfg.label}</span>
                            </span>
                          </td>
                          <td
                            className="meca-resources-station-cell"
                            data-testid={`device-workstation-${d.code}`}
                          >
                            {d.currentWorkstation ? (
                              <span>
                                <span className="meca-tech-code">
                                  {d.currentWorkstation.code}
                                </span>{' '}
                                - {d.currentWorkstation.name}
                              </span>
                            ) : (
                              <span className="meca-resource-empty-val">
                                Sin estación
                              </span>
                            )}
                          </td>
                          <td>
                            <div className="meca-resource-actions">
                              {hasPermission(
                                'DISPOSITIVO_ASIGNAR_ESTACION',
                              ) && (
                                <button
                                  type="button"
                                  onClick={() => setDeviceToAssign(d)}
                                  data-testid={`assign-station-${d.code}`}
                                  className="meca-btn-resource-action"
                                >
                                  Asignar Estación
                                </button>
                              )}

                              {hasPermission('DISPOSITIVO_GESTIONAR') &&
                                !d.isProvisioned && (
                                  <button
                                    type="button"
                                    onClick={() => void handleProvisionToken(d)}
                                    data-testid={`provision-device-${d.code}`}
                                    className="meca-btn-resource-action meca-btn-resource-action--success"
                                  >
                                    Aprovisionar Token
                                  </button>
                                )}

                              {hasPermission('DISPOSITIVO_GESTIONAR') &&
                                d.isProvisioned && (
                                  <>
                                    <button
                                      type="button"
                                      onClick={() => void handleRotateToken(d)}
                                      data-testid={`rotate-device-${d.code}`}
                                      className="meca-btn-resource-action meca-btn-resource-action--warning"
                                    >
                                      Rotar Token
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() => void handleRevokeToken(d)}
                                      data-testid={`revoke-device-${d.code}`}
                                      className="meca-btn-resource-action meca-btn-resource-action--danger"
                                    >
                                      Revocar
                                    </button>
                                  </>
                                )}
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {filteredDevices.length > PAGE_SIZE && (
                <div
                  className="meca-resources-pagination"
                  role="navigation"
                  aria-label="Paginación de dispositivos"
                >
                  <span className="meca-resources-pagination-info">
                    Página <strong>{safeDevicesPage + 1}</strong> de{' '}
                    <strong>{devicesPageCount}</strong> (paginación local)
                  </span>
                  <div className="meca-resources-pagination-actions">
                    <button
                      type="button"
                      className="meca-btn-resource-action"
                      data-testid="devices-prev-page"
                      onClick={() =>
                        setDevicesPage((prev) => Math.max(0, prev - 1))
                      }
                      disabled={safeDevicesPage === 0}
                    >
                      <ChevronLeft size={14} aria-hidden="true" />
                      Anterior
                    </button>
                    <button
                      type="button"
                      className="meca-btn-resource-action"
                      data-testid="devices-next-page"
                      onClick={() =>
                        setDevicesPage((prev) =>
                          Math.min(devicesPageCount - 1, prev + 1),
                        )
                      }
                      disabled={safeDevicesPage >= devicesPageCount - 1}
                    >
                      Siguiente
                      <ChevronRight size={14} aria-hidden="true" />
                    </button>
                  </div>
                </div>
              )}
            </div>
          )}
        </section>
      )}

      {/* Modals */}
      <TransferMachineModal
        isOpen={Boolean(machineToTransfer)}
        machine={machineToTransfer}
        onClose={() => setMachineToTransfer(null)}
        onSuccess={() => void fetchMachines()}
      />

      <MachineHistoryModal
        isOpen={Boolean(machineForHistory)}
        machine={machineForHistory}
        onClose={() => setMachineForHistory(null)}
      />

      <MachineCapabilitiesModal
        isOpen={Boolean(editingMachineCaps && canManageMachines)}
        machine={canManageMachines ? editingMachineCaps : null}
        onClose={() => setEditingMachineCaps(null)}
        onSuccess={(res) => {
          setMachineCapsSuccess(
            `Capacidades actualizadas para ${res.resourceCode}: ${res.capabilityCodes.length > 0 ? res.capabilityCodes.join(', ') : 'ninguna'}`,
          );
        }}
      />

      <CreateMachineModal
        isOpen={Boolean(canCreateMachine && showCreateMachine)}
        companyIds={companyIds}
        onClose={() => setShowCreateMachine(false)}
        onSuccess={() => fetchMachines()}
      />

      <AssignDeviceModal
        isOpen={Boolean(deviceToAssign)}
        device={deviceToAssign}
        onClose={() => setDeviceToAssign(null)}
        onSuccess={() => void fetchDevices()}
      />

      <DeviceTokenModal
        isOpen={tokenModalOpen}
        deviceCode={tokenModalDeviceCode}
        token={rawProvisionedToken}
        onClose={handleCloseTokenModal}
      />
    </div>
  );
};
