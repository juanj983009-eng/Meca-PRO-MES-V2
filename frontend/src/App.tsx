import React, { useState } from 'react';
import { AuthProvider } from './context/AuthContext';
import { useAuth } from './context/useAuth';
import { Navbar } from './components/Navbar';
import { MoreModulesMenu } from './components/MoreModulesMenu';
import { LoginForm } from './components/LoginForm';
import { ProtectedRoute } from './components/ProtectedRoute';
import { OperationsDashboard } from './components/dashboard/OperationsDashboard';
import { OrganizationView } from './components/organization/OrganizationView';
import { ResourcesView } from './components/resources/ResourcesView';
import { IdentityView } from './components/identity/IdentityView';
import { AuditLogsView } from './components/audit/AuditLogsView';
import { DeviceModeView } from './components/device/DeviceModeView';
import { ProductionView } from './components/production/ProductionView';
import { PlanningBoardPage } from './features/planning/pages/PlanningBoardPage';
import { OperatorStationPage } from './features/execution/pages/OperatorStationPage';
import { DeviceCredentialProvider } from './features/execution/context/DeviceCredentialContext';
import { QualityWorkspacePage } from './features/quality/pages/QualityWorkspacePage';
import { WarehouseWorkspacePage } from './features/warehouse/pages/WarehouseWorkspacePage';
import { SigWorkspacePage } from './features/sig/pages/SigWorkspacePage';
import { MaintenanceWorkspacePage } from './features/maintenance/pages/MaintenanceWorkspacePage';

type AppNavSection =
  | 'dashboard'
  | 'operator'
  | 'planning'
  | 'production'
  | 'quality'
  | 'warehouse'
  | 'sig'
  | 'maintenance'
  | 'organization'
  | 'resources'
  | 'identity'
  | 'audit'
  | 'device';

const MainLayout: React.FC = () => {
  const { loading, authenticated, user, activeScope, hasPermission, hasRole } =
    useAuth();
  const [currentSection, setCurrentSection] =
    useState<AppNavSection>('dashboard');
  const [workOrderId, setWorkOrderId] = useState<string | null>(null);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [slowStartup, setSlowStartup] = useState(false);

  React.useEffect(() => {
    if (!loading) return;
    const timer = window.setTimeout(() => setSlowStartup(true), 12000);
    return () => window.clearTimeout(timer);
  }, [loading]);

  React.useEffect(() => {
    const syncFromUrl = () => {
      const path = window.location.pathname;
      const woMatch = path.match(
        /^\/production\/work-orders\/([a-zA-Z0-9_-]+)$/,
      );
      if (path === '/') {
        setCurrentSection('dashboard');
        setWorkOrderId(null);
      } else if (woMatch) {
        setCurrentSection('production');
        setWorkOrderId(woMatch[1]);
      } else if (path.startsWith('/production/work-orders')) {
        setCurrentSection('production');
        setWorkOrderId(null);
      } else if (path === '/planning' || path.startsWith('/planning')) {
        setCurrentSection('planning');
        setWorkOrderId(null);
      } else if (path === '/operator' || path.startsWith('/operator')) {
        setCurrentSection('operator');
        setWorkOrderId(null);
      } else if (path === '/quality' || path.startsWith('/quality')) {
        setCurrentSection('quality');
        setWorkOrderId(null);
      } else if (path === '/warehouse' || path.startsWith('/warehouse')) {
        setCurrentSection('warehouse');
        setWorkOrderId(null);
      } else if (path === '/audit' || path.startsWith('/audit')) {
        setCurrentSection('audit');
        setWorkOrderId(null);
      } else if (path === '/sig' || path.startsWith('/sig')) {
        setCurrentSection('sig');
        setWorkOrderId(null);
      } else if (path === '/maintenance' || path.startsWith('/maintenance')) {
        setCurrentSection('maintenance');
        setWorkOrderId(null);
      }
    };
    syncFromUrl();
    window.addEventListener('popstate', syncFromUrl);
    return () => window.removeEventListener('popstate', syncFromUrl);
  }, []);

  if (loading) {
    return (
      <div
        data-testid="app-loading"
        className="meca-loading-screen"
        role="status"
        aria-live="polite"
      >
        <div className="meca-loading-card">
          <span className="meca-loading-mark" aria-hidden="true">
            M
          </span>
          <span className="meca-loading-brand">
            Meca-PRO <small>MES V2</small>
          </span>
          <span className="meca-loading-spinner" aria-hidden="true" />
          <p>Iniciando Meca-PRO MES...</p>
          {slowStartup && (
            <>
              <p className="meca-loading-explanation">
                El servidor está tardando en iniciar. La demo puede necesitar
                unos minutos después de un período de inactividad.
              </p>
              <button
                className="meca-loading-retry"
                type="button"
                onClick={() => window.location.reload()}
              >
                Reintentar
              </button>
            </>
          )}
        </div>
      </div>
    );
  }

  if (!authenticated || !user) {
    return (
      <main className="meca-login-layout">
        <LoginForm />
      </main>
    );
  }

  const hasAdministrativeScope = user.scopes?.some(
    (s) => s.scopeType === 'COMPANY' || s.scopeType === 'PLANT',
  );
  const isAreaOnlyUser =
    user.scopes &&
    user.scopes.length > 0 &&
    user.scopes.every((s) => s.scopeType === 'AREA');

  const canViewPlanningNav =
    hasPermission('PROGRAMACION_VER') && Boolean(hasAdministrativeScope);

  const canViewOperator = hasPermission('EJECUCION_VER');
  const canViewProduction = hasPermission('ORDEN_TRABAJO_VER');
  const canViewQuality = hasPermission('CALIDAD_VER');
  const hasWarehouseAccess =
    hasPermission('ALMACEN_VER') ||
    hasPermission('ALMACEN_GESTIONAR') ||
    hasPermission('ITEM_GESTIONAR') ||
    hasPermission('ALMACEN_RECIBIR') ||
    hasPermission('ALMACEN_DESPACHAR') ||
    hasPermission('ALMACEN_TRANSFERIR') ||
    hasPermission('ALMACEN_AJUSTAR');
  const canViewWarehouse = !isAreaOnlyUser && hasWarehouseAccess;
  const canViewOrg = hasPermission('PLANTA_VER') || hasRole('ADMINISTRADOR');
  const canViewResources =
    hasPermission('MAQUINA_VER') ||
    hasPermission('DISPOSITIVO_GESTIONAR') ||
    hasRole('ADMINISTRADOR');
  const canViewIdentity =
    hasPermission('USUARIO_VER') || hasRole('ADMINISTRADOR');
  const canViewAudit = hasPermission('AUDITORIA_VER');
  const canViewSig =
    hasPermission('SIG_VER') ||
    hasPermission('SIG_EVENTO_REGISTRAR') ||
    hasPermission('SIG_EVENTO_GESTIONAR') ||
    hasPermission('SIG_CERRAR') ||
    hasPermission('SIG_IPERC_GESTIONAR') ||
    hasPermission('SIG_EPP_GESTIONAR') ||
    hasPermission('SIG_RESIDUO_GESTIONAR');
  const canViewMaintenance =
    hasPermission('MANTENIMIENTO_VER') ||
    hasPermission('MANTENIMIENTO_REPORTAR') ||
    hasPermission('MANTENIMIENTO_ASIGNAR') ||
    hasPermission('MANTENIMIENTO_INTERVENIR') ||
    hasPermission('MANTENIMIENTO_CERRAR') ||
    hasPermission('MANTENIMIENTO_LIBERAR');

  return (
    <div className="meca-app">
      <Navbar>
        {/* Navigation Subheader */}
        <button
          type="button"
          className="meca-mobile-nav-toggle"
          aria-expanded={mobileNavOpen}
          aria-controls="main-navigation"
          onClick={() => setMobileNavOpen((open) => !open)}
        >
          {mobileNavOpen ? 'Cerrar menú' : 'Menú de módulos'}
          <span aria-hidden="true">{mobileNavOpen ? '−' : '+'}</span>
        </button>
        <nav
          id="main-navigation"
          aria-label="Navegación principal"
          data-testid="main-navigation"
          className={`meca-app-nav ${mobileNavOpen ? 'meca-app-nav--open' : ''}`}
          onClick={(event) => {
            if (
              event.target instanceof Element &&
              event.target.closest('.meca-nav-more-trigger')
            ) {
              return;
            }
            if (
              event.target instanceof Element &&
              event.target.closest('button')
            ) {
              setMobileNavOpen(false);
            }
          }}
        >
          <button
            type="button"
            onClick={() => {
              setCurrentSection('dashboard');
              setWorkOrderId(null);
              if (window.location.pathname !== '/') {
                window.history.pushState({}, '', '/');
              }
            }}
            data-testid="nav-dashboard"
            className={`meca-nav-item ${currentSection === 'dashboard' ? 'meca-nav-item--active' : ''}`}
          >
            Resumen
          </button>

          {canViewOperator && (
            <button
              type="button"
              onClick={() => {
                setCurrentSection('operator');
                setWorkOrderId(null);
                if (typeof window !== 'undefined' && window.history) {
                  window.history.pushState({}, '', '/operator');
                }
              }}
              data-testid="nav-operator"
              className={`meca-nav-item ${currentSection === 'operator' ? 'meca-nav-item--active' : ''}`}
            >
              Puesto de trabajo
            </button>
          )}

          {canViewPlanningNav && (
            <button
              type="button"
              onClick={() => {
                setCurrentSection('planning');
                setWorkOrderId(null);
                if (typeof window !== 'undefined' && window.history) {
                  window.history.pushState({}, '', '/planning');
                }
              }}
              data-testid="nav-planning"
              className={`meca-nav-item ${currentSection === 'planning' ? 'meca-nav-item--active' : ''}`}
            >
              Planificación
            </button>
          )}

          {canViewProduction && (
            <button
              type="button"
              onClick={() => {
                setCurrentSection('production');
                setWorkOrderId(null);
                if (typeof window !== 'undefined' && window.history) {
                  window.history.pushState({}, '', '/production/work-orders');
                }
              }}
              data-testid="nav-production"
              className={`meca-nav-item ${currentSection === 'production' ? 'meca-nav-item--active' : ''}`}
            >
              Producción
            </button>
          )}

          {canViewQuality && (
            <button
              type="button"
              onClick={() => {
                setCurrentSection('quality');
                setWorkOrderId(null);
                if (typeof window !== 'undefined' && window.history) {
                  window.history.pushState({}, '', '/quality');
                }
              }}
              data-testid="nav-quality"
              className={`meca-nav-item ${currentSection === 'quality' ? 'meca-nav-item--active' : ''}`}
            >
              Calidad
            </button>
          )}

          <MoreModulesMenu
            currentSection={currentSection}
            canViewWarehouse={canViewWarehouse}
            canViewSig={canViewSig}
            canViewMaintenance={canViewMaintenance}
            canViewOrg={canViewOrg}
            canViewResources={canViewResources}
            canViewIdentity={canViewIdentity}
            canViewAudit={canViewAudit}
            onSelectSection={(section, path) => {
              setCurrentSection(section);
              setWorkOrderId(null);
              setMobileNavOpen(false);
              if (path && typeof window !== 'undefined' && window.history) {
                window.history.pushState({}, '', path);
              }
            }}
          />
        </nav>
      </Navbar>

      {/* Main Content Area */}
      <main className="meca-app-main">
        {currentSection === 'dashboard' && (
          <OperationsDashboard
            key={activeScope?.id ?? 'none'}
            name={user.workerName || user.username}
            scope={activeScope}
            canMachines={Boolean(activeScope) && hasPermission('MAQUINA_VER')}
            canOrders={
              Boolean(activeScope) && hasPermission('ORDEN_TRABAJO_VER')
            }
            canMaintenance={
              Boolean(activeScope) && hasPermission('MANTENIMIENTO_VER')
            }
            canWarehouse={
              Boolean(activeScope) &&
              hasPermission('ALMACEN_VER') &&
              !isAreaOnlyUser
            }
            onOpenOrder={(id) => {
              setWorkOrderId(id);
              setCurrentSection('production');
              window.history.pushState({}, '', `/production/work-orders/${id}`);
            }}
            onNavigate={(destination) => {
              setCurrentSection(destination);
              setWorkOrderId(null);
              if (destination === 'production')
                window.history.pushState({}, '', '/production/work-orders');
              if (destination === 'maintenance')
                window.history.pushState({}, '', '/maintenance');
              if (destination === 'warehouse')
                window.history.pushState({}, '', '/warehouse');
            }}
          />
        )}
        {currentSection === 'operator' && (
          <ProtectedRoute requiredPermission="EJECUCION_VER">
            <OperatorStationPage />
          </ProtectedRoute>
        )}

        {currentSection === 'planning' && (
          <ProtectedRoute requiredPermission="PROGRAMACION_VER">
            {isAreaOnlyUser ? (
              <div
                data-testid="planning-area-denied"
                style={{
                  padding: '2rem',
                  backgroundColor: 'rgba(215, 139, 33, 0.12)',
                  border: '1px solid rgba(215, 139, 33, 0.3)',
                  borderRadius: 'var(--radius-card)',
                  color: 'var(--color-warning)',
                  textAlign: 'center',
                  maxWidth: '700px',
                  margin: '2rem auto',
                }}
              >
                <h2
                  style={{ marginTop: 0, fontSize: '1.25rem', fontWeight: 700 }}
                >
                  Acceso Restringido en Scope de Área
                </h2>
                <p
                  style={{
                    margin: '0.75rem 0',
                    fontSize: '0.9375rem',
                    lineHeight: 1.5,
                  }}
                >
                  La planificación administrativa requiere alcance de compañía o
                  planta.
                </p>
              </div>
            ) : (
              <PlanningBoardPage />
            )}
          </ProtectedRoute>
        )}

        {currentSection === 'production' && (
          <ProtectedRoute requiredPermission="ORDEN_TRABAJO_VER">
            <ProductionView initialWorkOrderId={workOrderId} />
          </ProtectedRoute>
        )}

        {currentSection === 'quality' && (
          <ProtectedRoute requiredPermission="CALIDAD_VER">
            <QualityWorkspacePage />
          </ProtectedRoute>
        )}

        {currentSection === 'warehouse' && (
          <ProtectedRoute>
            {isAreaOnlyUser ? (
              <div
                data-testid="warehouse-area-denied"
                className="meca-warehouse-area-denied"
              >
                <h2>Acceso Restringido en Scope de Área</h2>
                <p>
                  El módulo de Almacén e Inventario opera a nivel de Planta o
                  Compañía. Su usuario posee únicamente alcance de área local.
                  Para gestionar existencias, seleccione un contexto operacional
                  de Planta o Compañía.
                </p>
              </div>
            ) : !hasWarehouseAccess ? (
              <div
                role="alert"
                data-testid="protected-route-denied"
                style={{
                  padding: 'var(--space-4) var(--space-5)',
                  margin: 'var(--space-4)',
                  border: '1px solid rgba(200, 60, 60, 0.35)',
                  backgroundColor: 'var(--color-brand-milky)',
                  color: 'var(--color-text-primary)',
                  borderRadius: 'var(--radius-card)',
                  fontFamily: 'var(--font-sans)',
                }}
              >
                <h3
                  style={{
                    margin: '0 0 var(--space-2) 0',
                    fontSize: 'var(--font-size-section-title)',
                    fontWeight: 'var(--font-weight-semibold)',
                    color: 'var(--color-danger)',
                  }}
                >
                  Acceso denegado
                </h3>
                <p
                  style={{
                    margin: 0,
                    fontSize: 'var(--font-size-nav)',
                    color: 'var(--color-text-secondary)',
                  }}
                >
                  No tiene permisos asignados para el módulo de Almacén.
                </p>
              </div>
            ) : (
              <WarehouseWorkspacePage />
            )}
          </ProtectedRoute>
        )}

        {currentSection === 'sig' && (
          <ProtectedRoute>
            {!canViewSig ? (
              <div data-testid="sig-access-denied" className="meca-empty-state">
                <h3
                  style={{
                    margin: '0 0 var(--space-2) 0',
                    fontSize: 'var(--font-size-section-title)',
                    fontWeight: 'var(--font-weight-semibold)',
                    color: 'var(--color-danger)',
                  }}
                >
                  Acceso denegado
                </h3>
                <p
                  style={{
                    margin: 0,
                    fontSize: 'var(--font-size-nav)',
                    color: 'var(--color-text-secondary)',
                  }}
                >
                  No tiene permisos asignados para el módulo SIG.
                </p>
              </div>
            ) : (
              <SigWorkspacePage />
            )}
          </ProtectedRoute>
        )}

        {currentSection === 'maintenance' && (
          <ProtectedRoute>
            {!canViewMaintenance ? (
              <div
                data-testid="maintenance-access-denied"
                className="meca-empty-state"
              >
                <h3
                  style={{
                    margin: '0 0 var(--space-2) 0',
                    fontSize: 'var(--font-size-section-title)',
                    fontWeight: 'var(--font-weight-semibold)',
                    color: 'var(--color-danger)',
                  }}
                >
                  Acceso denegado
                </h3>
                <p
                  style={{
                    margin: 0,
                    fontSize: 'var(--font-size-nav)',
                    color: 'var(--color-text-secondary)',
                  }}
                >
                  No tiene permisos asignados para el módulo de Mantenimiento.
                </p>
              </div>
            ) : (
              <MaintenanceWorkspacePage />
            )}
          </ProtectedRoute>
        )}

        {currentSection === 'organization' && (
          <ProtectedRoute requiredPermission="PLANTA_VER">
            <OrganizationView />
          </ProtectedRoute>
        )}

        {currentSection === 'resources' && (
          <ProtectedRoute>
            <ResourcesView />
          </ProtectedRoute>
        )}

        {currentSection === 'identity' && (
          <ProtectedRoute requiredPermission="USUARIO_VER">
            <IdentityView />
          </ProtectedRoute>
        )}

        {currentSection === 'audit' && (
          <ProtectedRoute requiredPermission="AUDITORIA_VER">
            <AuditLogsView />
          </ProtectedRoute>
        )}

        {currentSection === 'device' && <DeviceModeView />}
      </main>
    </div>
  );
};

export default function App() {
  return (
    <AuthProvider>
      <DeviceCredentialProvider>
        <MainLayout />
      </DeviceCredentialProvider>
    </AuthProvider>
  );
}
