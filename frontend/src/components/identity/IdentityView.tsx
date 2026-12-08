import React, {
  useEffect,
  useState,
  useCallback,
  useMemo,
  useRef,
} from 'react';
import {
  ArrowDown,
  ArrowUp,
  ArrowUpDown,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  ClipboardCheck,
  Eye,
  HardHat,
  Info,
  Lock,
  MinusCircle,
  Package,
  Plus,
  Search,
  Shield,
  ShieldCheck,
  UserCheck,
  UserPlus,
  Users,
  Wrench,
  X,
} from 'lucide-react';
import { identityApi } from '../../api/identity';
import { WorkersSummaryChart } from './WorkersSummaryChart';
import { MecaSelect } from '../common/MecaSelect';
import {
  adminApi,
  type RoleCatalogItem,
  type ScopeAssignmentItem,
} from '../../api/adminApi';
import { organizationApi } from '../../api/organization';
import type {
  Area,
  Plant,
  ScopeType,
  UserDetail,
  UserScope,
  Worker,
} from '../../api/types';
import { useAuth } from '../../context/useAuth';
import { formatApiErrorMessage } from '../../utils/errorUtils';
import { formatScopeLabel } from '../../utils/scope';
import '../../styles/identity.css';

const PAGE_SIZE = 10;

function getRoleIcon(code: string): React.ReactNode {
  const upper = code.toUpperCase();
  if (upper.includes('ADMIN')) {
    return (
      <ShieldCheck size={17} className="meca-role-icon" aria-hidden="true" />
    );
  }
  if (upper.includes('MANTENIMIENTO')) {
    return <Wrench size={17} className="meca-role-icon" aria-hidden="true" />;
  }
  if (upper.includes('CALIDAD') || upper.includes('SIG')) {
    return (
      <ClipboardCheck size={17} className="meca-role-icon" aria-hidden="true" />
    );
  }
  if (upper.includes('ALMACEN')) {
    return <Package size={17} className="meca-role-icon" aria-hidden="true" />;
  }
  if (upper.includes('SUPERVISOR') || upper.includes('PLANIFICADOR')) {
    return (
      <UserCheck size={17} className="meca-role-icon" aria-hidden="true" />
    );
  }
  if (upper.includes('CONSULTA')) {
    return <Eye size={17} className="meca-role-icon" aria-hidden="true" />;
  }
  return <Shield size={17} className="meca-role-icon" aria-hidden="true" />;
}

function getRoleTone(code: string): string {
  const role = code.toUpperCase();
  if (role.includes('ADMIN')) return 'dark';
  if (role === 'SIG') return 'lime';
  if (role.includes('ALMACEN') || role.includes('MANTENIMIENTO')) return 'blue';
  return 'light';
}

function hasStrictCompanyScope(
  actorScopes: UserScope[],
  companyId: string,
): boolean {
  return (
    Boolean(companyId) &&
    actorScopes.some(
      (s) => s.scopeType === 'COMPANY' && s.companyId === companyId,
    )
  );
}

function getAvailableScopeTypes(
  actorScopes: UserScope[],
  targetCompanyId: string,
): ScopeType[] {
  if (hasStrictCompanyScope(actorScopes, targetCompanyId)) {
    return ['COMPANY', 'PLANT', 'AREA'];
  }
  if (actorScopes.some((s) => s.scopeType === 'PLANT' && Boolean(s.plantId))) {
    return ['PLANT', 'AREA'];
  }
  if (actorScopes.some((s) => s.scopeType === 'AREA' && Boolean(s.areaId))) {
    return ['AREA'];
  }
  return [];
}

function getScopedPlants(
  plants: Plant[],
  actorScopes: UserScope[],
  targetCompanyId: string,
): Plant[] {
  const companyPlants = plants.filter((p) => p.companyId === targetCompanyId);
  if (hasStrictCompanyScope(actorScopes, targetCompanyId)) {
    return companyPlants;
  }
  const allowedPlantIds = new Set(
    actorScopes
      .filter((s) => s.scopeType === 'PLANT' && Boolean(s.plantId))
      .map((s) => s.plantId as string),
  );
  return companyPlants.filter((p) => allowedPlantIds.has(p.id));
}

function getScopedAreas(
  areas: Area[],
  plants: Plant[],
  actorScopes: UserScope[],
  targetCompanyId: string,
): Area[] {
  const companyPlantIds = new Set(
    plants.filter((p) => p.companyId === targetCompanyId).map((p) => p.id),
  );
  const companyAreas = areas.filter(
    (a) => companyPlantIds.size === 0 || companyPlantIds.has(a.plantId),
  );
  if (hasStrictCompanyScope(actorScopes, targetCompanyId)) {
    return companyAreas;
  }
  const allowedPlantIds = new Set(
    actorScopes
      .filter((s) => s.scopeType === 'PLANT' && Boolean(s.plantId))
      .map((s) => s.plantId as string),
  );
  const allowedAreaIds = new Set(
    actorScopes
      .filter((s) => s.scopeType === 'AREA' && Boolean(s.areaId))
      .map((s) => s.areaId as string),
  );
  return companyAreas.filter(
    (a) => allowedPlantIds.has(a.plantId) || allowedAreaIds.has(a.id),
  );
}

function getDraftScopeParts(
  item: ScopeAssignmentItem,
  plants: Plant[],
  areas: Area[],
): { levelLabel: string; levelClass: string; name: string } {
  if (item.scopeType === 'COMPANY') {
    return {
      levelLabel: 'Empresa',
      levelClass: 'meca-scope-level',
      name: item.companyId ?? 'Empresa actual',
    };
  }
  if (item.scopeType === 'PLANT') {
    const plant = plants.find((p) => p.id === item.plantId);
    return {
      levelLabel: 'Planta',
      levelClass: 'meca-scope-level meca-scope-level--plant',
      name: plant ? `${plant.code} - ${plant.name}` : (item.plantId ?? ''),
    };
  }
  const area = areas.find((a) => a.id === item.areaId);
  return {
    levelLabel: 'Área',
    levelClass: 'meca-scope-level meca-scope-level--area',
    name: area ? `${area.code} - ${area.name}` : (item.areaId ?? ''),
  };
}

function isSameScopeItem(
  a: ScopeAssignmentItem,
  b: ScopeAssignmentItem,
): boolean {
  return (
    a.scopeType === b.scopeType &&
    (a.companyId ?? null) === (b.companyId ?? null) &&
    (a.plantId ?? null) === (b.plantId ?? null) &&
    (a.areaId ?? null) === (b.areaId ?? null)
  );
}

interface ScopeBuilderProps {
  prefix: string;
  targetCompanyId: string;
  actorScopes: UserScope[];
  plants: Plant[];
  areas: Area[];
  items: ScopeAssignmentItem[];
  disabled?: boolean;
  compact?: boolean;
  onAdd: (item: ScopeAssignmentItem) => void;
  onRemove: (index: number) => void;
}

const SCOPE_TYPE_LABELS: Record<ScopeType, string> = {
  COMPANY: 'Empresa completa (COMPANY)',
  PLANT: 'Planta específica (PLANT)',
  AREA: 'Área específica (AREA)',
};

const ScopeBuilder: React.FC<ScopeBuilderProps> = ({
  prefix,
  targetCompanyId,
  actorScopes,
  plants,
  areas,
  items,
  disabled = false,
  compact = false,
  onAdd,
  onRemove,
}) => {
  const availableTypes = useMemo(
    () => getAvailableScopeTypes(actorScopes, targetCompanyId),
    [actorScopes, targetCompanyId],
  );
  const scopedPlants = useMemo(
    () => getScopedPlants(plants, actorScopes, targetCompanyId),
    [plants, actorScopes, targetCompanyId],
  );
  const scopedAreas = useMemo(
    () => getScopedAreas(areas, plants, actorScopes, targetCompanyId),
    [areas, plants, actorScopes, targetCompanyId],
  );

  const [scopeType, setScopeType] = useState<ScopeType>(
    availableTypes[0] ?? 'AREA',
  );
  const [selectedPlantId, setSelectedPlantId] = useState<string>(
    scopedPlants[0]?.id ?? '',
  );
  const [selectedAreaId, setSelectedAreaId] = useState<string>(
    scopedAreas[0]?.id ?? '',
  );

  const effectiveScopeType = availableTypes.includes(scopeType)
    ? scopeType
    : (availableTypes[0] ?? 'AREA');
  const effectivePlantId = scopedPlants.some((p) => p.id === selectedPlantId)
    ? selectedPlantId
    : (scopedPlants[0]?.id ?? '');
  const effectiveAreaId = scopedAreas.some((a) => a.id === selectedAreaId)
    ? selectedAreaId
    : (scopedAreas[0]?.id ?? '');

  const candidateScope: ScopeAssignmentItem | null =
    effectiveScopeType === 'COMPANY' && targetCompanyId
      ? { scopeType: 'COMPANY', companyId: targetCompanyId }
      : effectiveScopeType === 'PLANT' && effectivePlantId
        ? { scopeType: 'PLANT', plantId: effectivePlantId }
        : effectiveScopeType === 'AREA' && effectiveAreaId
          ? { scopeType: 'AREA', areaId: effectiveAreaId }
          : null;

  const alreadyIncluded = Boolean(
    candidateScope &&
    items.some((existing) => isSameScopeItem(existing, candidateScope)),
  );

  const handleAdd = () => {
    if (candidateScope && !alreadyIncluded) {
      onAdd(candidateScope);
    }
  };

  const canAdd =
    !disabled &&
    availableTypes.length > 0 &&
    Boolean(candidateScope) &&
    !alreadyIncluded;

  const isSingleControl = effectiveScopeType === 'COMPANY';

  return (
    <div
      className={`meca-scope-builder${compact ? ' meca-scope-builder--compact' : ''}`}
    >
      <div className="meca-scope-composer">
        {!compact && (
          <div className="meca-scope-section-head">
            <h4 className="meca-scope-section-title">Preparar nuevo ámbito</h4>
          </div>
        )}

        <div
          className={`meca-scope-controls-grid${isSingleControl ? ' meca-scope-controls-grid--single' : ''}`}
        >
          <label className="meca-identity-scope-field meca-identity-scope-field--type">
            <span className="meca-identity-scope-field-label">
              Nivel de acceso
            </span>
            <MecaSelect
              testId={`${prefix}-scope-type`}
              value={effectiveScopeType}
              onChange={(val) => setScopeType(val as ScopeType)}
              disabled={disabled || availableTypes.length === 0}
              options={availableTypes.map((t) => ({
                value: t,
                label: SCOPE_TYPE_LABELS[t],
              }))}
            />
          </label>

          {effectiveScopeType === 'PLANT' && (
            <label className="meca-identity-scope-field">
              <span className="meca-identity-scope-field-label">Planta</span>
              <MecaSelect
                testId={`${prefix}-scope-plant`}
                value={effectivePlantId}
                onChange={setSelectedPlantId}
                disabled={disabled || scopedPlants.length === 0}
                options={
                  scopedPlants.length === 0
                    ? [{ value: '', label: 'Sin plantas en alcance' }]
                    : scopedPlants.map((p) => ({
                        value: p.id,
                        label: `${p.code} - ${p.name}`,
                      }))
                }
              />
            </label>
          )}

          {effectiveScopeType === 'AREA' && (
            <label className="meca-identity-scope-field">
              <span className="meca-identity-scope-field-label">Área</span>
              <MecaSelect
                testId={`${prefix}-scope-area`}
                value={effectiveAreaId}
                onChange={setSelectedAreaId}
                disabled={disabled || scopedAreas.length === 0}
                options={
                  scopedAreas.length === 0
                    ? [{ value: '', label: 'Sin áreas en alcance' }]
                    : scopedAreas.map((a) => ({
                        value: a.id,
                        label: `${a.code} - ${a.name}`,
                      }))
                }
              />
            </label>
          )}

          <button
            type="button"
            className="meca-scope-add-btn"
            data-testid={`${prefix}-add-scope`}
            onClick={handleAdd}
            disabled={!canAdd}
          >
            <Plus size={14} aria-hidden="true" />
            <span>Agregar ámbito</span>
          </button>
        </div>

        {alreadyIncluded ? (
          <p className="meca-scope-composer-hint meca-scope-composer-hint--warn">
            Este ámbito ya está incluido en la lista preliminar.
          </p>
        ) : effectiveScopeType === 'COMPANY' && targetCompanyId ? (
          <p className="meca-scope-composer-hint">
            Aplica a toda la empresa autorizada ({targetCompanyId}).
          </p>
        ) : effectiveScopeType === 'PLANT' && scopedPlants.length === 0 ? (
          <p className="meca-scope-composer-hint meca-scope-composer-hint--warn">
            No hay plantas disponibles dentro de tu alcance autorizado.
          </p>
        ) : effectiveScopeType === 'AREA' && scopedAreas.length === 0 ? (
          <p className="meca-scope-composer-hint meca-scope-composer-hint--warn">
            No hay áreas disponibles dentro de tu alcance autorizado.
          </p>
        ) : null}
      </div>

      <div className="meca-scope-assigned">
        {!compact && (
          <div className="meca-scope-section-head">
            <h4 className="meca-scope-section-title">
              Ámbitos incluidos en el formulario
            </h4>
            <span className="meca-scope-count-pill">{items.length}</span>
          </div>
        )}

        {items.length > 0 ? (
          <ul data-testid={`${prefix}-scopes-list`} className="meca-scope-rows">
            {items.map((item, idx) => {
              const parts = getDraftScopeParts(item, plants, areas);
              return (
                <li
                  key={`${item.scopeType}-${item.companyId ?? ''}-${item.plantId ?? ''}-${item.areaId ?? ''}`}
                  className="meca-scope-row"
                >
                  <div className="meca-scope-row-info">
                    <span className={parts.levelClass}>{parts.levelLabel}</span>
                    <span className="meca-scope-name">{parts.name}</span>
                  </div>
                  <button
                    type="button"
                    className="meca-scope-remove-btn"
                    data-testid={`remove-${prefix}-scope-${idx}`}
                    onClick={() => onRemove(idx)}
                    disabled={disabled}
                    aria-label={`Quitar ámbito ${parts.levelLabel} ${parts.name}`}
                  >
                    <X size={12} aria-hidden="true" />
                    <span>Quitar</span>
                  </button>
                </li>
              );
            })}
          </ul>
        ) : (
          <p className="meca-scope-empty">
            {prefix === 'create'
              ? 'Aún no hay ámbitos iniciales agregados.'
              : 'Sin ámbitos en la lista. Agrega al menos un ámbito o guarda para dejar la cuenta sin ámbitos.'}
          </p>
        )}
      </div>
    </div>
  );
};

export const IdentityView: React.FC = () => {
  const { user: currentUser, scopes: actorScopes, hasPermission } = useAuth();
  const canManageUsers = hasPermission('USUARIO_GESTIONAR');
  const canAdminScopes = hasPermission('SCOPE_ADMINISTRAR');
  const hasAnyUserAction = canManageUsers || canAdminScopes;

  const [activeTab, setActiveTab] = useState<'users' | 'workers' | 'roles'>(
    'users',
  );

  // Filters & local pagination
  const [userSearch, setUserSearch] = useState<string>('');
  const [userStatusFilter, setUserStatusFilter] = useState<string>('ALL');
  const [userSortKey, setUserSortKey] = useState<'username' | 'status' | null>(
    null,
  );
  const [userSortDir, setUserSortDir] = useState<'asc' | 'desc'>('asc');
  const [usersPage, setUsersPage] = useState<number>(0);

  const [workerSearch, setWorkerSearch] = useState<string>('');
  const [workerStatusFilter, setWorkerStatusFilter] = useState<string>('ALL');
  const [workerSortKey, setWorkerSortKey] = useState<
    'name' | 'document' | 'status' | null
  >(null);
  const [workerSortDir, setWorkerSortDir] = useState<'asc' | 'desc'>('asc');
  const [workersPage, setWorkersPage] = useState<number>(0);

  const [roleSearch, setRoleSearch] = useState<string>('');

  const [users, setUsers] = useState<UserDetail[]>([]);
  const [loadingUsers, setLoadingUsers] = useState<boolean>(true);
  const [usersError, setUsersError] = useState<string | null>(null);
  const [mutationError, setMutationError] = useState<string | null>(null);
  const [mutatingUserId, setMutatingUserId] = useState<string | null>(null);
  const [editingRolesUserId, setEditingRolesUserId] = useState<string | null>(
    null,
  );
  const [selectedRoleCodes, setSelectedRoleCodes] = useState<string[]>([]);
  const [roleModalError, setRoleModalError] = useState<string | null>(null);
  const [editingScopesUserId, setEditingScopesUserId] = useState<string | null>(
    null,
  );
  const [editingScopes, setEditingScopes] = useState<ScopeAssignmentItem[]>([]);
  const [scopeModalError, setScopeModalError] = useState<string | null>(null);
  const roleEditTriggerRef = useRef<HTMLButtonElement | null>(null);
  const scopeEditTriggerRef = useRef<HTMLButtonElement | null>(null);
  const roleModalFirstInputRef = useRef<HTMLInputElement | null>(null);
  const roleModalCloseBtnRef = useRef<HTMLButtonElement | null>(null);
  const scopeModalCloseBtnRef = useRef<HTMLButtonElement | null>(null);

  const [plants, setPlants] = useState<Plant[]>([]);
  const [areas, setAreas] = useState<Area[]>([]);

  const [showCreateUser, setShowCreateUser] = useState<boolean>(false);
  const [createCompanyId, setCreateCompanyId] = useState<string>('');
  const [createUsername, setCreateUsername] = useState<string>('');
  const [createPassword, setCreatePassword] = useState<string>('');
  const [createRoleCode, setCreateRoleCode] = useState<string>('');
  const [createWorkerId, setCreateWorkerId] = useState<string>('');
  const [createScopes, setCreateScopes] = useState<ScopeAssignmentItem[]>([]);
  const [creatingUser, setCreatingUser] = useState<boolean>(false);
  const [createError, setCreateError] = useState<string | null>(null);
  const openCreateUserBtnRef = useRef<HTMLButtonElement | null>(null);
  const createCompanySelectRef = useRef<HTMLButtonElement | null>(null);
  const createUsernameInputRef = useRef<HTMLInputElement | null>(null);

  const [workers, setWorkers] = useState<Worker[]>([]);
  const [loadingWorkers, setLoadingWorkers] = useState<boolean>(true);
  const [workersError, setWorkersError] = useState<string | null>(null);

  const [roles, setRoles] = useState<RoleCatalogItem[]>([]);
  const [loadingRoles, setLoadingRoles] = useState<boolean>(true);
  const [rolesError, setRolesError] = useState<string | null>(null);

  const fetchUsers = useCallback(async () => {
    setLoadingUsers(true);
    setUsersError(null);
    try {
      const data = await identityApi.getUsers();
      setUsers(data);
    } catch (err: unknown) {
      setUsersError(formatApiErrorMessage(err, 'Error al cargar usuarios'));
    } finally {
      setLoadingUsers(false);
    }
  }, []);

  const fetchWorkers = useCallback(async () => {
    setLoadingWorkers(true);
    setWorkersError(null);
    try {
      const data = await identityApi.getWorkers();
      setWorkers(data);
    } catch (err: unknown) {
      setWorkersError(
        formatApiErrorMessage(err, 'Error al cargar trabajadores'),
      );
    } finally {
      setLoadingWorkers(false);
    }
  }, []);

  const fetchRoles = useCallback(async () => {
    setLoadingRoles(true);
    setRolesError(null);
    try {
      const data = await adminApi.getRoles();
      setRoles(data);
    } catch (err: unknown) {
      setRolesError(formatApiErrorMessage(err, 'Error al cargar roles'));
    } finally {
      setLoadingRoles(false);
    }
  }, []);

  useEffect(() => {
    let isMounted = true;
    const loadUsers = identityApi
      .getUsers()
      .then(
        (data) => {
          if (isMounted) setUsers(data);
        },
        (err: unknown) => {
          if (isMounted)
            setUsersError(
              formatApiErrorMessage(err, 'Error al cargar usuarios'),
            );
        },
      )
      .finally(() => {
        if (isMounted) setLoadingUsers(false);
      });
    const loadWorkers = identityApi
      .getWorkers()
      .then(
        (data) => {
          if (isMounted) setWorkers(data);
        },
        (err: unknown) => {
          if (isMounted)
            setWorkersError(
              formatApiErrorMessage(err, 'Error al cargar trabajadores'),
            );
        },
      )
      .finally(() => {
        if (isMounted) setLoadingWorkers(false);
      });
    const loadRoles = adminApi
      .getRoles()
      .then(
        (data) => {
          if (isMounted) setRoles(data);
        },
        (err: unknown) => {
          if (isMounted)
            setRolesError(formatApiErrorMessage(err, 'Error al cargar roles'));
        },
      )
      .finally(() => {
        if (isMounted) setLoadingRoles(false);
      });
    const loadOrganization = async () => {
      const [plantsData, areasFromApi] = await Promise.all([
        organizationApi.getPlants().catch(() => [] as Plant[]),
        organizationApi.getAreas().catch(() => [] as Area[]),
      ]);
      if (isMounted) setPlants(plantsData);
      const resolvedAreas =
        areasFromApi.length > 0
          ? areasFromApi
          : (
              await Promise.all(
                plantsData.map((p) =>
                  organizationApi.getPlantAreas(p.id).catch(() => [] as Area[]),
                ),
              )
            ).flat();
      if (isMounted) {
        setAreas(resolvedAreas);
      }
    };
    void loadUsers;
    void loadWorkers;
    void loadRoles;
    void loadOrganization();
    return () => {
      isMounted = false;
    };
  }, []);

  const availableCompanyIds = useMemo(() => {
    const ids = new Set<string>();
    actorScopes.forEach((s) => {
      if (s.scopeType === 'COMPANY' && s.companyId) ids.add(s.companyId);
    });
    plants.forEach((p) => {
      if (p.companyId) ids.add(p.companyId);
    });
    users.forEach((u) => {
      if (u.companyId) ids.add(u.companyId);
    });
    workers.forEach((w) => {
      if (w.companyId) ids.add(w.companyId);
    });
    return Array.from(ids);
  }, [actorScopes, plants, users, workers]);

  const effectiveCreateCompanyId =
    createCompanyId || availableCompanyIds[0] || '';
  const isStrictCompanyForCreate = hasStrictCompanyScope(
    actorScopes,
    effectiveCreateCompanyId,
  );
  const canSubmitCreateUser =
    !creatingUser &&
    Boolean(effectiveCreateCompanyId) &&
    Boolean(createUsername.trim()) &&
    Boolean(createPassword) &&
    Boolean(createRoleCode) &&
    (isStrictCompanyForCreate || (canAdminScopes && createScopes.length > 0));

  const createMissingSummary = useMemo(() => {
    const missing: string[] = [];
    if (!effectiveCreateCompanyId) missing.push('empresa');
    if (!createUsername.trim()) missing.push('usuario');
    if (!createPassword) missing.push('contraseña');
    if (!createRoleCode) missing.push('rol inicial');
    if (
      !isStrictCompanyForCreate &&
      canAdminScopes &&
      createScopes.length === 0
    ) {
      missing.push('al menos 1 ámbito inicial');
    }
    return missing;
  }, [
    effectiveCreateCompanyId,
    createUsername,
    createPassword,
    createRoleCode,
    isStrictCompanyForCreate,
    canAdminScopes,
    createScopes.length,
  ]);

  const handleOpenCreateUser = () => {
    setCreateError(null);
    setCreateCompanyId(availableCompanyIds[0] ?? '');
    setCreateUsername('');
    setCreatePassword('');
    setCreateRoleCode('');
    setCreateWorkerId('');
    setCreateScopes([]);
    setShowCreateUser(true);
  };

  const handleCloseCreateUser = useCallback(() => {
    if (creatingUser) return;
    setCreateUsername('');
    setCreatePassword('');
    setCreateRoleCode('');
    setCreateWorkerId('');
    setCreateError(null);
    setCreateScopes([]);
    setShowCreateUser(false);
    requestAnimationFrame(() => {
      openCreateUserBtnRef.current?.focus();
    });
  }, [creatingUser]);

  useEffect(() => {
    if (!showCreateUser) return;
    const focusTimer = requestAnimationFrame(() => {
      if (availableCompanyIds.length > 1 && createCompanySelectRef.current) {
        createCompanySelectRef.current.focus();
      } else {
        createUsernameInputRef.current?.focus();
      }
    });
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !creatingUser) {
        handleCloseCreateUser();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      cancelAnimationFrame(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [
    showCreateUser,
    creatingUser,
    availableCompanyIds.length,
    handleCloseCreateUser,
  ]);

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    const roleToAssign = createRoleCode;
    if (
      !effectiveCreateCompanyId ||
      !createUsername.trim() ||
      !createPassword ||
      !roleToAssign
    ) {
      return;
    }
    const passwordToSend = createPassword;
    setCreatePassword('');
    setCreatingUser(true);
    setCreateError(null);
    try {
      const created = await adminApi.createUser({
        companyId: effectiveCreateCompanyId,
        username: createUsername.trim(),
        password: passwordToSend,
        roleCodes: [roleToAssign],
        ...(createWorkerId ? { workerId: createWorkerId } : {}),
        ...(createScopes.length > 0 ? { scopes: createScopes } : {}),
      });
      setUsers((prev) => [created, ...prev]);
      setCreateUsername('');
      setCreateWorkerId('');
      setCreateScopes([]);
      setShowCreateUser(false);
    } catch (err: unknown) {
      setCreateError(formatApiErrorMessage(err, 'Error al crear usuario'));
    } finally {
      setCreatingUser(false);
    }
  };

  const editingRolesUser = useMemo(
    () => users.find((u) => u.id === editingRolesUserId) ?? null,
    [users, editingRolesUserId],
  );
  const editingScopesUser = useMemo(
    () => users.find((u) => u.id === editingScopesUserId) ?? null,
    [users, editingScopesUserId],
  );

  const handleCloseScopeEdit = useCallback(
    (restoreFocus: boolean = true) => {
      if (editingScopesUserId && mutatingUserId === editingScopesUserId) return;
      setEditingScopesUserId(null);
      setScopeModalError(null);
      if (restoreFocus) {
        requestAnimationFrame(() => {
          scopeEditTriggerRef.current?.focus();
        });
      }
    },
    [editingScopesUserId, mutatingUserId],
  );

  const handleCloseRoleEdit = useCallback(
    (restoreFocus: boolean = true) => {
      if (editingRolesUserId && mutatingUserId === editingRolesUserId) return;
      setEditingRolesUserId(null);
      setRoleModalError(null);
      if (restoreFocus) {
        requestAnimationFrame(() => {
          roleEditTriggerRef.current?.focus();
        });
      }
    },
    [editingRolesUserId, mutatingUserId],
  );

  useEffect(() => {
    if (!editingRolesUser) return;
    const focusTimer = requestAnimationFrame(() => {
      if (roleModalFirstInputRef.current) {
        roleModalFirstInputRef.current.focus();
      } else {
        roleModalCloseBtnRef.current?.focus();
      }
    });
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        handleCloseRoleEdit(true);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => {
      cancelAnimationFrame(focusTimer);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [editingRolesUser, handleCloseRoleEdit]);

  useEffect(() => {
    if (!editingScopesUser) return;
    const focusTimer = requestAnimationFrame(() => {
      scopeModalCloseBtnRef.current?.focus();
    });
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        handleCloseScopeEdit(true);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => {
      cancelAnimationFrame(focusTimer);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, [editingScopesUser, handleCloseScopeEdit]);

  const handleOpenScopeEdit = (
    target: UserDetail,
    trigger?: HTMLButtonElement | null,
  ) => {
    if (trigger) scopeEditTriggerRef.current = trigger;
    setMutationError(null);
    setScopeModalError(null);
    setEditingRolesUserId(null);
    setEditingScopesUserId(target.id);
    setEditingScopes(
      (target.scopes ?? []).map((s) => ({
        scopeType: s.scopeType,
        ...(s.companyId ? { companyId: s.companyId } : {}),
        ...(s.plantId ? { plantId: s.plantId } : {}),
        ...(s.areaId ? { areaId: s.areaId } : {}),
      })),
    );
  };

  const handleSaveScopes = async (target: UserDetail) => {
    setMutatingUserId(target.id);
    setMutationError(null);
    setScopeModalError(null);
    try {
      const updated = await adminApi.assignUserScopes(target.id, editingScopes);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      setEditingScopesUserId(null);
      requestAnimationFrame(() => {
        scopeEditTriggerRef.current?.focus();
      });
    } catch (err: unknown) {
      const msg = formatApiErrorMessage(
        err,
        'Error al actualizar ámbitos del usuario',
      );
      setScopeModalError(msg);
      setMutationError(msg);
    } finally {
      setMutatingUserId(null);
    }
  };

  const handleOpenRoleEdit = (
    target: UserDetail,
    trigger?: HTMLButtonElement | null,
  ) => {
    if (trigger) roleEditTriggerRef.current = trigger;
    setMutationError(null);
    setRoleModalError(null);
    setEditingScopesUserId(null);
    setEditingRolesUserId(target.id);
    setSelectedRoleCodes(target.roles.length > 0 ? [...target.roles] : []);
  };

  const handleToggleRoleCode = (roleCode: string) => {
    setSelectedRoleCodes((prev) =>
      prev.includes(roleCode)
        ? prev.filter((c) => c !== roleCode)
        : [...prev, roleCode],
    );
  };

  const handleSaveRoles = async (target: UserDetail) => {
    if (selectedRoleCodes.length === 0) return;
    setMutatingUserId(target.id);
    setMutationError(null);
    setRoleModalError(null);
    try {
      const updated = await adminApi.updateUserRoles(
        target.id,
        selectedRoleCodes,
      );
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      setEditingRolesUserId(null);
      requestAnimationFrame(() => {
        roleEditTriggerRef.current?.focus();
      });
    } catch (err: unknown) {
      const msg = formatApiErrorMessage(
        err,
        'Error al actualizar roles del usuario',
      );
      setRoleModalError(msg);
      setMutationError(msg);
    } finally {
      setMutatingUserId(null);
    }
  };

  const handleToggleStatus = async (target: UserDetail) => {
    const nextStatus = target.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    setMutatingUserId(target.id);
    setMutationError(null);
    try {
      const updated = await adminApi.updateUserStatus(target.id, nextStatus);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
    } catch (err: unknown) {
      setMutationError(
        formatApiErrorMessage(err, 'Error al actualizar estado del usuario'),
      );
    } finally {
      setMutatingUserId(null);
    }
  };

  const handleToggleUserSort = (key: 'username' | 'status') => {
    if (userSortKey === key) {
      setUserSortDir((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setUserSortKey(key);
      setUserSortDir('asc');
    }
    setUsersPage(0);
  };

  // Filtered, sorted & paginated Users (local over loaded users)
  const filteredUsers = useMemo(() => {
    const q = userSearch.trim().toLowerCase();
    const filtered = users.filter((u) => {
      if (userStatusFilter !== 'ALL' && u.status !== userStatusFilter) {
        return false;
      }
      if (!q) return true;
      const matchName = u.username.toLowerCase().includes(q);
      const matchRole = u.roles.some((r) => r.toLowerCase().includes(q));
      return matchName || matchRole;
    });

    if (!userSortKey) return filtered;

    return [...filtered].sort((a, b) => {
      let cmp = 0;
      if (userSortKey === 'username') {
        cmp = a.username.localeCompare(b.username, 'es', {
          sensitivity: 'base',
        });
      } else if (userSortKey === 'status') {
        const labelA = a.status === 'ACTIVE' ? 'Activo' : 'Inactivo';
        const labelB = b.status === 'ACTIVE' ? 'Activo' : 'Inactivo';
        cmp = labelA.localeCompare(labelB, 'es', { sensitivity: 'base' });
        if (cmp === 0) {
          cmp = a.username.localeCompare(b.username, 'es', {
            sensitivity: 'base',
          });
        }
      }
      return userSortDir === 'asc' ? cmp : -cmp;
    });
  }, [users, userSearch, userStatusFilter, userSortKey, userSortDir]);

  const usersPageCount = Math.max(
    1,
    Math.ceil(filteredUsers.length / PAGE_SIZE),
  );
  const safeUsersPage = Math.min(usersPage, usersPageCount - 1);
  const usersStart =
    filteredUsers.length === 0 ? 0 : safeUsersPage * PAGE_SIZE + 1;
  const usersEnd = Math.min(
    filteredUsers.length,
    (safeUsersPage + 1) * PAGE_SIZE,
  );
  const visibleUsers = useMemo(
    () =>
      filteredUsers.slice(
        safeUsersPage * PAGE_SIZE,
        (safeUsersPage + 1) * PAGE_SIZE,
      ),
    [filteredUsers, safeUsersPage],
  );

  const handleToggleWorkerSort = (key: 'name' | 'document' | 'status') => {
    if (workerSortKey === key) {
      setWorkerSortDir((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setWorkerSortKey(key);
      setWorkerSortDir('asc');
    }
    setWorkersPage(0);
  };

  // Filtered, sorted & paginated Workers (local over loaded workers)
  const filteredWorkers = useMemo(() => {
    const q = workerSearch.trim().toLowerCase();
    const filtered = workers.filter((w) => {
      if (workerStatusFilter === 'ACTIVE' && !w.active) return false;
      if (workerStatusFilter === 'INACTIVE' && w.active) return false;
      if (!q) return true;
      return (
        w.employeeCode.toLowerCase().includes(q) ||
        `${w.firstName} ${w.lastName}`.toLowerCase().includes(q) ||
        (w.documentNumber ? w.documentNumber.toLowerCase().includes(q) : false)
      );
    });

    if (!workerSortKey) return filtered;

    return [...filtered].sort((a, b) => {
      let cmp = 0;
      if (workerSortKey === 'name') {
        const nameA = `${a.firstName} ${a.lastName}`.trim();
        const nameB = `${b.firstName} ${b.lastName}`.trim();
        cmp = nameA.localeCompare(nameB, 'es', { sensitivity: 'base' });
        if (cmp === 0) {
          cmp = a.employeeCode.localeCompare(b.employeeCode, 'es', {
            sensitivity: 'base',
          });
        }
      } else if (workerSortKey === 'document') {
        const docA = (a.documentNumber ?? '').trim();
        const docB = (b.documentNumber ?? '').trim();
        if (!docA && !docB) cmp = 0;
        else if (!docA) return 1;
        else if (!docB) return -1;
        else cmp = docA.localeCompare(docB, 'es', { numeric: true });
      } else if (workerSortKey === 'status') {
        const stA = a.active ? 'Activo' : 'Inactivo';
        const stB = b.active ? 'Activo' : 'Inactivo';
        cmp = stA.localeCompare(stB, 'es', { sensitivity: 'base' });
        if (cmp === 0) {
          cmp = `${a.firstName} ${a.lastName}`.localeCompare(
            `${b.firstName} ${b.lastName}`,
            'es',
            { sensitivity: 'base' },
          );
        }
      }
      return workerSortDir === 'asc' ? cmp : -cmp;
    });
  }, [workers, workerSearch, workerStatusFilter, workerSortKey, workerSortDir]);

  const workersPageCount = Math.max(
    1,
    Math.ceil(filteredWorkers.length / PAGE_SIZE),
  );
  const safeWorkersPage = Math.min(workersPage, workersPageCount - 1);
  const workersStart =
    filteredWorkers.length === 0 ? 0 : safeWorkersPage * PAGE_SIZE + 1;
  const workersEnd = Math.min(
    filteredWorkers.length,
    (safeWorkersPage + 1) * PAGE_SIZE,
  );
  const visibleWorkers = useMemo(
    () =>
      filteredWorkers.slice(
        safeWorkersPage * PAGE_SIZE,
        (safeWorkersPage + 1) * PAGE_SIZE,
      ),
    [filteredWorkers, safeWorkersPage],
  );

  const workerMetrics = useMemo(() => {
    const total = workers.length;
    const active = workers.filter((w) => w.active).length;
    const inactive = total - active;
    const filteredTotal = filteredWorkers.length;
    const filteredActive = filteredWorkers.filter((w) => w.active).length;
    const filteredInactive = filteredTotal - filteredActive;
    const activePercent = total > 0 ? Math.round((active / total) * 100) : 0;
    const hasFilter = Boolean(
      workerSearch.trim() || workerStatusFilter !== 'ALL',
    );
    return {
      total,
      active,
      inactive,
      filteredTotal,
      filteredActive,
      filteredInactive,
      activePercent,
      hasFilter,
    };
  }, [workers, filteredWorkers, workerSearch, workerStatusFilter]);

  // Filtered Roles
  const filteredRoles = useMemo(() => {
    const q = roleSearch.trim().toLowerCase();
    if (!q) return roles;
    return roles.filter(
      (r) =>
        r.code.toLowerCase().includes(q) ||
        r.name.toLowerCase().includes(q) ||
        (r.description ? r.description.toLowerCase().includes(q) : false),
    );
  }, [roles, roleSearch]);

  return (
    <div data-testid="identity-view" className="meca-identity-page">
      <header className="meca-identity-header">
        <div className="meca-identity-header-top">
          <div className="meca-identity-title-group">
            <span className="meca-identity-eyebrow">
              <span className="meca-identity-eyebrow-dot" aria-hidden="true" />
              <span>Seguridad, Cuentas y Personal</span>
            </span>
            <h1 className="meca-identity-title">
              Gestión de Identidad y Accesos
            </h1>
            <p className="meca-identity-subtitle">
              Cuentas de usuario, personal operativo y catálogo de roles
            </p>
          </div>

          {activeTab === 'users' && canManageUsers && (
            <button
              ref={openCreateUserBtnRef}
              type="button"
              className="meca-identity-btn meca-identity-btn--primary"
              data-testid="open-create-user-btn"
              onClick={handleOpenCreateUser}
            >
              <UserPlus size={15} aria-hidden="true" />
              <span>Nuevo usuario</span>
            </button>
          )}
        </div>

        <nav
          className="meca-identity-tabs"
          aria-label="Secciones de identidad y accesos"
        >
          <button
            type="button"
            onClick={() => setActiveTab('users')}
            data-testid="tab-users"
            className={`meca-identity-tab-btn ${activeTab === 'users' ? 'meca-identity-tab-btn--active' : ''}`}
          >
            <Users size={15} aria-hidden="true" />
            <span>Usuarios</span>
            <span className="meca-identity-tab-count">{users.length}</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('workers')}
            data-testid="tab-workers"
            className={`meca-identity-tab-btn ${activeTab === 'workers' ? 'meca-identity-tab-btn--active' : ''}`}
          >
            <HardHat size={15} aria-hidden="true" />
            <span>Trabajadores</span>
            <span className="meca-identity-tab-count">{workers.length}</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('roles')}
            data-testid="tab-roles"
            className={`meca-identity-tab-btn ${activeTab === 'roles' ? 'meca-identity-tab-btn--active' : ''}`}
          >
            <Shield size={15} aria-hidden="true" />
            <span>Roles y Permisos</span>
            <span className="meca-identity-tab-count">{roles.length}</span>
          </button>
        </nav>
      </header>

      {/* Users Tab */}
      {activeTab === 'users' && (
        <section
          data-testid="users-section"
          style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
        >
          {showCreateUser && canManageUsers && (
            <div
              data-testid="modal-backdrop"
              className="meca-cu-backdrop"
              onClick={(e) => {
                if (e.target === e.currentTarget && !creatingUser) {
                  handleCloseCreateUser();
                }
              }}
            >
              <div
                data-testid="modal-content"
                className="meca-cu-dialog meca-cu-dialog--create"
                role="dialog"
                aria-modal="true"
                aria-labelledby="create-user-modal-title"
              >
                <div className="meca-cu-header">
                  <div className="meca-cu-title-wrap">
                    <span className="meca-cu-title-icon" aria-hidden="true">
                      <UserPlus size={18} />
                    </span>
                    <div>
                      <span className="meca-cu-eyebrow">
                        Identidad y accesos
                      </span>
                      <h3
                        id="create-user-modal-title"
                        className="meca-cu-title"
                      >
                        Nuevo usuario
                      </h3>
                    </div>
                  </div>
                  <button
                    type="button"
                    className="meca-cu-close"
                    onClick={handleCloseCreateUser}
                    disabled={creatingUser}
                    data-testid="modal-close-button"
                    aria-label="Cerrar modal"
                  >
                    <X size={18} aria-hidden="true" />
                  </button>
                </div>

                <div className="meca-cu-body">
                  <form
                    id="create-user-modal-form"
                    data-testid="create-user-form"
                    onSubmit={(e) => void handleCreateUser(e)}
                    className="meca-cu-form"
                  >
                    {createError && (
                      <div
                        data-testid="create-user-error"
                        className="meca-identity-error-state"
                        role="alert"
                      >
                        <h4 className="meca-identity-error-title">
                          No se pudo crear el usuario
                        </h4>
                        <p className="meca-identity-error-msg">{createError}</p>
                      </div>
                    )}

                    {!isStrictCompanyForCreate && !canAdminScopes && (
                      <div
                        data-testid="create-user-scope-permission-warning"
                        className="meca-identity-notice"
                      >
                        <Info size={16} aria-hidden="true" />
                        <span>
                          Para crear usuarios desde un alcance de planta o área
                          se requiere el permiso SCOPE_ADMINISTRAR para asignar
                          ámbitos iniciales.
                        </span>
                      </div>
                    )}

                    <section className="meca-cu-section">
                      <div className="meca-cu-section-head">
                        <h4 className="meca-cu-section-title">Cuenta</h4>
                        <span className="meca-cu-badge meca-cu-badge--required">
                          Campos obligatorios *
                        </span>
                      </div>
                      <div className="meca-cu-grid meca-cu-grid--3">
                        <label className="meca-identity-label">
                          <span className="meca-identity-label-row">
                            <span>Empresa</span>
                            <span className="meca-identity-required-mark">
                              *
                            </span>
                          </span>
                          <MecaSelect
                            triggerRef={createCompanySelectRef}
                            testId="create-user-company"
                            value={effectiveCreateCompanyId}
                            title={effectiveCreateCompanyId}
                            onChange={(val) => {
                              setCreateCompanyId(val);
                              setCreateScopes([]);
                            }}
                            disabled={
                              creatingUser || availableCompanyIds.length <= 1
                            }
                            options={availableCompanyIds.map((cid) => ({
                              value: cid,
                              label: cid,
                            }))}
                          />
                        </label>

                        <label className="meca-identity-label">
                          <span className="meca-identity-label-row">
                            <span>Usuario</span>
                            <span className="meca-identity-required-mark">
                              *
                            </span>
                          </span>
                          <input
                            ref={createUsernameInputRef}
                            type="text"
                            className="meca-identity-input"
                            data-testid="create-user-username"
                            value={createUsername}
                            onChange={(e) => setCreateUsername(e.target.value)}
                            placeholder="Ej. j.perez"
                            disabled={creatingUser}
                            autoComplete="off"
                          />
                        </label>

                        <label className="meca-identity-label">
                          <span className="meca-identity-label-row">
                            <span>Contraseña</span>
                            <span className="meca-identity-required-mark">
                              *
                            </span>
                          </span>
                          <input
                            type="password"
                            className="meca-identity-input"
                            data-testid="create-user-password"
                            value={createPassword}
                            onChange={(e) => setCreatePassword(e.target.value)}
                            placeholder="Contraseña inicial"
                            disabled={creatingUser}
                            autoComplete="new-password"
                          />
                          <span className="meca-cu-hint">
                            No se volverá a mostrar tras crear la cuenta.
                          </span>
                        </label>
                      </div>
                    </section>

                    <section className="meca-cu-section">
                      <div className="meca-cu-section-head">
                        <h4 className="meca-cu-section-title">Acceso</h4>
                      </div>
                      <div className="meca-cu-grid meca-cu-grid--2">
                        <label className="meca-identity-label">
                          <span className="meca-identity-label-row">
                            <span>Rol inicial</span>
                            <span className="meca-identity-required-mark">
                              *
                            </span>
                          </span>
                          <MecaSelect
                            testId="create-user-role"
                            value={createRoleCode}
                            onChange={setCreateRoleCode}
                            disabled={creatingUser || roles.length === 0}
                            options={[
                              {
                                value: '',
                                label: 'Selecciona un rol inicial…',
                              },
                              ...roles.map((r) => ({
                                value: r.code,
                                label: `${r.name} (${r.code})`,
                              })),
                            ]}
                          />
                          <span
                            className={`meca-cu-hint ${
                              !createRoleCode ? 'meca-cu-hint--warn' : ''
                            }`}
                          >
                            {!createRoleCode
                              ? 'Selecciona un rol explícitamente.'
                              : 'Solo roles delegables según tu permiso.'}
                          </span>
                        </label>

                        <label className="meca-identity-label">
                          <span className="meca-identity-label-row">
                            <span>Trabajador</span>
                            <span className="meca-cu-badge meca-cu-badge--optional">
                              Opcional
                            </span>
                          </span>
                          <MecaSelect
                            testId="create-user-worker"
                            value={createWorkerId}
                            onChange={setCreateWorkerId}
                            disabled={creatingUser}
                            options={[
                              { value: '', label: 'Sin trabajador vinculado' },
                              ...workers
                                .filter(
                                  (w) =>
                                    !effectiveCreateCompanyId ||
                                    w.companyId === effectiveCreateCompanyId,
                                )
                                .map((w) => ({
                                  value: w.id,
                                  label: `${w.employeeCode} - ${w.firstName} ${w.lastName}`,
                                })),
                            ]}
                          />
                        </label>
                      </div>
                    </section>

                    {canAdminScopes && (
                      <section className="meca-cu-section">
                        <div className="meca-cu-section-head">
                          <h4 className="meca-cu-section-title">
                            Ámbitos iniciales
                          </h4>
                          <span
                            className={`meca-cu-badge ${
                              !isStrictCompanyForCreate
                                ? 'meca-cu-badge--required'
                                : 'meca-cu-badge--optional'
                            }`}
                          >
                            {!isStrictCompanyForCreate
                              ? 'Obligatorio: mín. 1 en tu alcance'
                              : 'Opcional para alcance de empresa'}
                          </span>
                        </div>
                        <ScopeBuilder
                          prefix="create"
                          compact
                          targetCompanyId={effectiveCreateCompanyId}
                          actorScopes={actorScopes}
                          plants={plants}
                          areas={areas}
                          items={createScopes}
                          disabled={creatingUser}
                          onAdd={(item) =>
                            setCreateScopes((prev) => [...prev, item])
                          }
                          onRemove={(idx) =>
                            setCreateScopes((prev) =>
                              prev.filter((_, i) => i !== idx),
                            )
                          }
                        />
                      </section>
                    )}
                  </form>
                </div>

                <div className="meca-cu-footer">
                  <span className="meca-identity-field-help">
                    {creatingUser
                      ? 'Registrando cuenta y asignando acceso…'
                      : createMissingSummary.length > 0
                        ? `Falta: ${createMissingSummary.join(', ')}.`
                        : 'Listo para crear la cuenta.'}
                  </span>
                  <div className="meca-cu-footer-actions">
                    <button
                      type="button"
                      className="meca-identity-btn"
                      data-testid="cancel-create-user"
                      onClick={handleCloseCreateUser}
                      disabled={creatingUser}
                    >
                      Cancelar
                    </button>
                    <button
                      type="submit"
                      form="create-user-modal-form"
                      className="meca-identity-btn meca-identity-btn--primary"
                      data-testid="submit-create-user"
                      disabled={!canSubmitCreateUser}
                    >
                      {creatingUser ? 'Creando...' : 'Crear usuario'}
                    </button>
                  </div>
                </div>
              </div>
            </div>
          )}

          {mutationError && (
            <div
              data-testid="identity-mutation-error"
              className="meca-identity-error-state"
              role="alert"
            >
              <h3 className="meca-identity-error-title">
                Operación Denegada o Fallida
              </h3>
              <p className="meca-identity-error-msg">{mutationError}</p>
            </div>
          )}

          <div
            className="meca-identity-toolbar"
            role="region"
            aria-label="Filtros de usuarios"
          >
            <div className="meca-identity-filters">
              <div className="meca-identity-search-wrap">
                <Search
                  size={15}
                  className="meca-identity-search-icon"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  className="meca-identity-search-input"
                  placeholder="Buscar por usuario o rol..."
                  aria-label="Buscar usuarios"
                  value={userSearch}
                  onChange={(e) => {
                    setUserSearch(e.target.value);
                    setUsersPage(0);
                  }}
                  data-testid="users-search-input"
                />
              </div>

              <MecaSelect
                size="sm"
                ariaLabel="Filtrar usuarios por estado"
                value={userStatusFilter}
                onChange={(val) => {
                  setUserStatusFilter(val);
                  setUsersPage(0);
                }}
                testId="users-status-filter"
                options={[
                  { value: 'ALL', label: 'Todos los estados' },
                  { value: 'ACTIVE', label: 'Activos' },
                  { value: 'INACTIVE', label: 'Inactivos' },
                ]}
              />
            </div>

            <div
              className="meca-identity-summary"
              data-testid="users-summary"
              aria-live="polite"
            >
              {filteredUsers.length === 0 ? (
                <span>0 usuarios</span>
              ) : (
                <span>
                  Mostrando{' '}
                  <strong>
                    {usersStart}–{usersEnd}
                  </strong>{' '}
                  de <strong>{filteredUsers.length}</strong> (orden y paginación
                  local)
                </span>
              )}
            </div>
          </div>

          {loadingUsers && (
            <div
              className="meca-identity-empty-state"
              role="status"
              aria-live="polite"
            >
              <p className="meca-identity-empty-title">Cargando usuarios...</p>
            </div>
          )}

          {usersError && (
            <div
              className="meca-identity-error-state"
              data-testid="error-state"
              role="alert"
            >
              <h3 className="meca-identity-error-title">
                Error al cargar usuarios
              </h3>
              <p className="meca-identity-error-msg">{usersError}</p>
              <div>
                <button
                  type="button"
                  className="meca-identity-btn meca-identity-btn--sm"
                  onClick={() => void fetchUsers()}
                >
                  Reintentar
                </button>
              </div>
            </div>
          )}

          {!loadingUsers && !usersError && filteredUsers.length === 0 && (
            <div className="meca-identity-empty-state">
              <h3 className="meca-identity-empty-title">
                {users.length === 0
                  ? 'No hay usuarios'
                  : 'Sin usuarios coincidentes'}
              </h3>
              <p className="meca-identity-empty-msg">
                {users.length === 0
                  ? 'No se encontraron usuarios registrados en el sistema.'
                  : 'No hay cuentas que coincidan con los filtros aplicados.'}
              </p>
            </div>
          )}

          {!loadingUsers && !usersError && filteredUsers.length > 0 && (
            <div className="meca-identity-section meca-identity-section--users">
              <div className="meca-identity-table-wrap">
                <table
                  data-testid="users-table"
                  className="meca-identity-table meca-identity-table--users"
                  aria-label="Cuentas de usuario"
                >
                  <thead>
                    <tr>
                      <th
                        scope="col"
                        className="meca-identity-th"
                        aria-sort={
                          userSortKey === 'username'
                            ? userSortDir === 'asc'
                              ? 'ascending'
                              : 'descending'
                            : 'none'
                        }
                      >
                        <button
                          type="button"
                          className={`meca-users-sort-btn ${
                            userSortKey === 'username' ? 'is-sorted' : ''
                          }`}
                          data-testid="users-sort-username"
                          onClick={() => handleToggleUserSort('username')}
                        >
                          <span>Usuario</span>
                          {userSortKey === 'username' ? (
                            userSortDir === 'asc' ? (
                              <ArrowUp size={13} aria-hidden="true" />
                            ) : (
                              <ArrowDown size={13} aria-hidden="true" />
                            )
                          ) : (
                            <ArrowUpDown
                              size={13}
                              className="meca-users-sort-idle"
                              aria-hidden="true"
                            />
                          )}
                        </button>
                      </th>
                      <th
                        scope="col"
                        className="meca-identity-th"
                        aria-sort={
                          userSortKey === 'status'
                            ? userSortDir === 'asc'
                              ? 'ascending'
                              : 'descending'
                            : 'none'
                        }
                      >
                        <button
                          type="button"
                          className={`meca-users-sort-btn ${
                            userSortKey === 'status' ? 'is-sorted' : ''
                          }`}
                          data-testid="users-sort-status"
                          onClick={() => handleToggleUserSort('status')}
                        >
                          <span>Estado</span>
                          {userSortKey === 'status' ? (
                            userSortDir === 'asc' ? (
                              <ArrowUp size={13} aria-hidden="true" />
                            ) : (
                              <ArrowDown size={13} aria-hidden="true" />
                            )
                          ) : (
                            <ArrowUpDown
                              size={13}
                              className="meca-users-sort-idle"
                              aria-hidden="true"
                            />
                          )}
                        </button>
                      </th>
                      <th scope="col" className="meca-identity-th">
                        Roles asignados
                      </th>
                      <th scope="col" className="meca-identity-th">
                        Scopes organizacionales
                      </th>
                      {hasAnyUserAction && (
                        <th scope="col" className="meca-identity-th">
                          Acciones
                        </th>
                      )}
                    </tr>
                  </thead>
                  <tbody>
                    {visibleUsers.map((u) => {
                      const isSelf =
                        Boolean(currentUser) &&
                        (currentUser?.id === u.id ||
                          currentUser?.username === u.username);
                      const isBusy = mutatingUserId === u.id;

                      return (
                        <tr key={u.id} data-testid={`user-row-${u.username}`}>
                          <td className="meca-identity-td">
                            <div className="meca-identity-user-cell">
                              <span className="meca-identity-username">
                                {u.username}
                              </span>
                              {isSelf && (
                                <span className="meca-identity-self-chip">
                                  Tu cuenta
                                </span>
                              )}
                            </div>
                          </td>
                          <td className="meca-identity-td">
                            {u.status === 'ACTIVE' ? (
                              <span className="meca-identity-pill meca-identity-pill--ok">
                                <CheckCircle2 size={12} aria-hidden="true" />
                                <span>Activo</span>
                              </span>
                            ) : (
                              <span className="meca-identity-pill meca-identity-pill--muted">
                                <MinusCircle size={12} aria-hidden="true" />
                                <span>
                                  {u.status === 'INACTIVE'
                                    ? 'Inactivo'
                                    : u.status}
                                </span>
                              </span>
                            )}
                          </td>
                          <td className="meca-identity-td">
                            <div className="meca-identity-roles-wrap">
                              {u.roles.map((r) => (
                                <span
                                  key={r}
                                  className="meca-identity-role-chip"
                                >
                                  {r}
                                </span>
                              ))}
                            </div>
                          </td>
                          <td className="meca-identity-td">
                            {u.scopes && u.scopes.length > 0 ? (
                              <ul className="meca-identity-scopes-list">
                                {u.scopes.map((s) => (
                                  <li
                                    key={s.id}
                                    className="meca-identity-scope-chip"
                                  >
                                    {formatScopeLabel(s)}
                                  </li>
                                ))}
                              </ul>
                            ) : (
                              <span className="meca-identity-no-scopes">
                                Sin scopes asignados
                              </span>
                            )}
                          </td>
                          {hasAnyUserAction && (
                            <td className="meca-identity-td">
                              {isSelf ? (
                                <span
                                  data-testid={`self-lock-badge-${u.username}`}
                                  className="meca-identity-pill meca-identity-pill--muted"
                                >
                                  <Lock size={11} aria-hidden="true" />
                                  <span>Tu cuenta (autoedición bloqueada)</span>
                                </span>
                              ) : (
                                <div className="meca-identity-actions-cell">
                                  {canManageUsers && (
                                    <>
                                      <button
                                        type="button"
                                        className="meca-identity-btn meca-identity-btn--sm"
                                        data-testid={`edit-roles-${u.username}`}
                                        onClick={(e) =>
                                          handleOpenRoleEdit(u, e.currentTarget)
                                        }
                                        disabled={isBusy}
                                      >
                                        Editar Rol
                                      </button>
                                      <button
                                        type="button"
                                        className={`meca-identity-btn meca-identity-btn--sm ${
                                          u.status === 'ACTIVE'
                                            ? 'meca-identity-btn--danger'
                                            : 'meca-identity-btn--ok'
                                        }`}
                                        data-testid={`toggle-status-${u.username}`}
                                        onClick={() =>
                                          void handleToggleStatus(u)
                                        }
                                        disabled={isBusy}
                                      >
                                        {u.status === 'ACTIVE'
                                          ? 'Desactivar'
                                          : 'Activar'}
                                      </button>
                                    </>
                                  )}
                                  {canAdminScopes && (
                                    <button
                                      type="button"
                                      className="meca-identity-btn meca-identity-btn--sm"
                                      data-testid={`edit-scopes-${u.username}`}
                                      onClick={(e) =>
                                        handleOpenScopeEdit(u, e.currentTarget)
                                      }
                                      disabled={isBusy}
                                    >
                                      Scopes
                                    </button>
                                  )}
                                </div>
                              )}
                            </td>
                          )}
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {filteredUsers.length > PAGE_SIZE && (
                <div
                  className="meca-identity-pagination"
                  role="navigation"
                  aria-label="Paginación de usuarios"
                >
                  <span className="meca-identity-pagination-info">
                    Página <strong>{safeUsersPage + 1}</strong> de{' '}
                    <strong>{usersPageCount}</strong> (orden y paginación local
                    sobre datos cargados)
                  </span>
                  <div className="meca-identity-pagination-actions">
                    <button
                      type="button"
                      className="meca-identity-btn meca-identity-btn--sm"
                      data-testid="users-prev-page"
                      onClick={() =>
                        setUsersPage((prev) => Math.max(0, prev - 1))
                      }
                      disabled={safeUsersPage === 0}
                    >
                      <ChevronLeft size={14} aria-hidden="true" />
                      Anterior
                    </button>
                    <button
                      type="button"
                      className="meca-identity-btn meca-identity-btn--sm"
                      data-testid="users-next-page"
                      onClick={() =>
                        setUsersPage((prev) =>
                          Math.min(usersPageCount - 1, prev + 1),
                        )
                      }
                      disabled={safeUsersPage >= usersPageCount - 1}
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

      {/* Edit Roles Modal */}
      {editingRolesUser && canManageUsers && (
        <div
          data-testid="roles-modal-backdrop"
          className="meca-cu-backdrop"
          onClick={(e) => {
            if (e.target === e.currentTarget) {
              handleCloseRoleEdit(true);
            }
          }}
        >
          <div
            data-testid={`roles-editor-${editingRolesUser.username}`}
            className="meca-cu-dialog meca-cu-dialog--compact"
            role="dialog"
            aria-modal="true"
            aria-labelledby="edit-roles-modal-title"
          >
            <div className="meca-cu-header">
              <div className="meca-cu-title-wrap">
                <span className="meca-cu-title-icon" aria-hidden="true">
                  <Shield size={18} />
                </span>
                <div>
                  <span className="meca-cu-eyebrow">Gestión de roles</span>
                  <h3 id="edit-roles-modal-title" className="meca-cu-title">
                    Editar roles · {editingRolesUser.username}
                  </h3>
                </div>
              </div>
              <button
                ref={roleModalCloseBtnRef}
                type="button"
                className="meca-cu-close"
                data-testid="roles-modal-close"
                aria-label="Cerrar modal de roles"
                onClick={() => handleCloseRoleEdit(true)}
                disabled={mutatingUserId === editingRolesUser.id}
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <div className="meca-cu-body">
              <div className="meca-cu-form">
                {roleModalError && (
                  <div
                    data-testid="roles-modal-error"
                    className="meca-identity-error-state"
                    role="alert"
                  >
                    <h4 className="meca-identity-error-title">
                      No se pudieron actualizar los roles
                    </h4>
                    <p className="meca-identity-error-msg">{roleModalError}</p>
                  </div>
                )}

                <p className="meca-identity-field-help" style={{ margin: 0 }}>
                  Selecciona los roles asignados a{' '}
                  <strong>{editingRolesUser.username}</strong> dentro de los
                  roles que estás autorizado a delegar.
                </p>

                <div className="meca-cu-roles-list">
                  {roles.map((r, idx) => {
                    const checked = selectedRoleCodes.includes(r.code);
                    const isBusy = mutatingUserId === editingRolesUser.id;
                    return (
                      <label
                        key={r.id}
                        className={`meca-cu-role-option ${checked ? 'is-checked' : ''}`}
                      >
                        <input
                          ref={idx === 0 ? roleModalFirstInputRef : undefined}
                          type="checkbox"
                          data-testid={`role-checkbox-${editingRolesUser.username}-${r.code}`}
                          checked={checked}
                          onChange={() => handleToggleRoleCode(r.code)}
                          disabled={isBusy}
                        />
                        <span className="meca-cu-role-copy">
                          <span className="meca-cu-role-name">
                            {r.name || r.code}{' '}
                            <code className="meca-cu-role-code">{r.code}</code>
                          </span>
                          {r.description && (
                            <span className="meca-cu-role-desc">
                              {r.description}
                            </span>
                          )}
                        </span>
                      </label>
                    );
                  })}
                </div>

                {selectedRoleCodes.length === 0 && (
                  <span className="meca-identity-field-help meca-identity-field-help--warn">
                    Debes mantener seleccionado al menos un rol.
                  </span>
                )}
              </div>
            </div>

            <div className="meca-cu-footer">
              <span className="meca-identity-field-help">
                {selectedRoleCodes.length} rol(es) seleccionado(s).
              </span>
              <div className="meca-cu-footer-actions">
                <button
                  type="button"
                  className="meca-identity-btn"
                  data-testid="cancel-roles-modal"
                  onClick={() => handleCloseRoleEdit(true)}
                  disabled={mutatingUserId === editingRolesUser.id}
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  className="meca-identity-btn meca-identity-btn--primary"
                  data-testid={`save-roles-${editingRolesUser.username}`}
                  onClick={() => void handleSaveRoles(editingRolesUser)}
                  disabled={
                    mutatingUserId === editingRolesUser.id ||
                    selectedRoleCodes.length === 0
                  }
                >
                  {mutatingUserId === editingRolesUser.id
                    ? 'Guardando...'
                    : 'Guardar'}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Edit Scopes Modal */}
      {editingScopesUser && canAdminScopes && (
        <div
          data-testid="scopes-modal-backdrop"
          className="meca-cu-backdrop"
          onClick={(e) => {
            if (e.target === e.currentTarget) {
              handleCloseScopeEdit(true);
            }
          }}
        >
          <div
            data-testid={`scopes-editor-${editingScopesUser.username}`}
            className="meca-cu-dialog meca-cu-dialog--medium"
            role="dialog"
            aria-modal="true"
            aria-labelledby="edit-scopes-modal-title"
          >
            <div className="meca-cu-header">
              <div className="meca-cu-title-wrap">
                <span className="meca-cu-title-icon" aria-hidden="true">
                  <ShieldCheck size={18} />
                </span>
                <div>
                  <span className="meca-cu-eyebrow">
                    Ámbitos organizacionales
                  </span>
                  <h3 id="edit-scopes-modal-title" className="meca-cu-title">
                    Ámbitos de {editingScopesUser.username}
                  </h3>
                </div>
              </div>
              <button
                ref={scopeModalCloseBtnRef}
                type="button"
                className="meca-cu-close"
                data-testid="scopes-modal-close"
                aria-label="Cerrar modal de ámbitos"
                onClick={() => handleCloseScopeEdit(true)}
                disabled={mutatingUserId === editingScopesUser.id}
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <div className="meca-cu-body">
              <div className="meca-cu-form">
                {scopeModalError && (
                  <div
                    data-testid="scopes-modal-error"
                    className="meca-identity-error-state"
                    role="alert"
                  >
                    <h4 className="meca-identity-error-title">
                      No se pudieron actualizar los ámbitos
                    </h4>
                    <p className="meca-identity-error-msg">{scopeModalError}</p>
                  </div>
                )}

                <p className="meca-identity-field-help" style={{ margin: 0 }}>
                  Agrega o quita ámbitos en la lista preliminar dentro de tu
                  alcance autorizado. Ningún cambio se guarda hasta pulsar
                  «Guardar ámbitos».
                </p>

                <ScopeBuilder
                  prefix="editor"
                  targetCompanyId={editingScopesUser.companyId}
                  actorScopes={actorScopes}
                  plants={plants}
                  areas={areas}
                  items={editingScopes}
                  disabled={mutatingUserId === editingScopesUser.id}
                  onAdd={(item) => setEditingScopes((prev) => [...prev, item])}
                  onRemove={(idx) =>
                    setEditingScopes((prev) => prev.filter((_, i) => i !== idx))
                  }
                />
              </div>
            </div>

            <div className="meca-cu-footer">
              <span className="meca-identity-field-help">
                {editingScopes.length} ámbito(s) en la lista.
              </span>
              <div className="meca-cu-footer-actions">
                <button
                  type="button"
                  className="meca-identity-btn"
                  data-testid="cancel-scopes-modal"
                  onClick={() => handleCloseScopeEdit(true)}
                  disabled={mutatingUserId === editingScopesUser.id}
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  className="meca-identity-btn meca-identity-btn--primary"
                  data-testid={`save-scopes-${editingScopesUser.username}`}
                  onClick={() => void handleSaveScopes(editingScopesUser)}
                  disabled={mutatingUserId === editingScopesUser.id}
                >
                  {mutatingUserId === editingScopesUser.id
                    ? 'Guardando...'
                    : 'Guardar ámbitos'}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Workers Tab */}
      {activeTab === 'workers' && (
        <section data-testid="workers-section" className="meca-workers-layout">
          <div className="meca-workers-main">
            <div
              className="meca-identity-toolbar"
              role="region"
              aria-label="Filtros de trabajadores"
            >
              <div className="meca-identity-filters">
                <div className="meca-identity-search-wrap">
                  <Search
                    size={15}
                    className="meca-identity-search-icon"
                    aria-hidden="true"
                  />
                  <input
                    type="search"
                    className="meca-identity-search-input"
                    placeholder="Buscar por código, nombre o documento..."
                    aria-label="Buscar trabajadores"
                    value={workerSearch}
                    onChange={(e) => {
                      setWorkerSearch(e.target.value);
                      setWorkersPage(0);
                    }}
                    data-testid="workers-search-input"
                  />
                </div>

                <MecaSelect
                  size="sm"
                  ariaLabel="Filtrar trabajadores por estado"
                  value={workerStatusFilter}
                  onChange={(val) => {
                    setWorkerStatusFilter(val);
                    setWorkersPage(0);
                  }}
                  testId="workers-status-filter"
                  options={[
                    { value: 'ALL', label: 'Todos los estados' },
                    { value: 'ACTIVE', label: 'Activos' },
                    { value: 'INACTIVE', label: 'Inactivos' },
                  ]}
                />
              </div>

              <div
                className="meca-identity-summary"
                data-testid="workers-summary"
                aria-live="polite"
              >
                {filteredWorkers.length === 0 ? (
                  <span>0 trabajadores</span>
                ) : (
                  <span>
                    Mostrando{' '}
                    <strong>
                      {workersStart}–{workersEnd}
                    </strong>{' '}
                    de <strong>{filteredWorkers.length}</strong>
                    {(workerSearch.trim() || workerStatusFilter !== 'ALL') &&
                    workers.length !== filteredWorkers.length
                      ? ` (total: ${workers.length})`
                      : ''}
                  </span>
                )}
              </div>
            </div>

            {loadingWorkers && (
              <div
                className="meca-identity-empty-state"
                role="status"
                aria-live="polite"
              >
                <p className="meca-identity-empty-title">
                  Cargando trabajadores...
                </p>
              </div>
            )}

            {workersError && (
              <div
                className="meca-identity-error-state"
                data-testid="error-state"
                role="alert"
              >
                <h3 className="meca-identity-error-title">
                  Error al cargar trabajadores
                </h3>
                <p className="meca-identity-error-msg">{workersError}</p>
                <div>
                  <button
                    type="button"
                    className="meca-identity-btn meca-identity-btn--sm"
                    onClick={() => void fetchWorkers()}
                  >
                    Reintentar
                  </button>
                </div>
              </div>
            )}

            {!loadingWorkers &&
              !workersError &&
              filteredWorkers.length === 0 && (
                <div
                  className="meca-identity-empty-state"
                  data-testid="workers-empty-state"
                >
                  <h3 className="meca-identity-empty-title">
                    {workers.length === 0
                      ? 'No hay trabajadores'
                      : 'Sin trabajadores coincidentes'}
                  </h3>
                  <p className="meca-identity-empty-msg">
                    {workers.length === 0
                      ? 'No se encontraron trabajadores en la base de datos.'
                      : 'No hay trabajadores que coincidan con la búsqueda aplicada.'}
                  </p>
                  {workers.length > 0 &&
                    (workerSearch.trim() || workerStatusFilter !== 'ALL') && (
                      <button
                        type="button"
                        className="meca-identity-btn meca-identity-btn--sm"
                        data-testid="workers-reset-filters"
                        onClick={() => {
                          setWorkerSearch('');
                          setWorkerStatusFilter('ALL');
                          setWorkersPage(0);
                        }}
                      >
                        Restablecer filtros
                      </button>
                    )}
                </div>
              )}

            {!loadingWorkers && !workersError && filteredWorkers.length > 0 && (
              <div className="meca-identity-section meca-identity-section--workers">
                <div className="meca-identity-table-wrap">
                  <table
                    data-testid="workers-table"
                    className="meca-identity-table meca-identity-table--workers"
                    aria-label="Trabajadores registrados"
                  >
                    <thead>
                      <tr>
                        <th
                          scope="col"
                          className="meca-identity-th meca-workers-col-name"
                          aria-sort={
                            workerSortKey === 'name'
                              ? workerSortDir === 'asc'
                                ? 'ascending'
                                : 'descending'
                              : 'none'
                          }
                        >
                          <button
                            type="button"
                            className={`meca-users-sort-btn ${
                              workerSortKey === 'name' ? 'is-sorted' : ''
                            }`}
                            data-testid="workers-sort-name"
                            onClick={() => handleToggleWorkerSort('name')}
                          >
                            <span>Trabajador</span>
                            {workerSortKey === 'name' ? (
                              workerSortDir === 'asc' ? (
                                <ArrowUp size={13} aria-hidden="true" />
                              ) : (
                                <ArrowDown size={13} aria-hidden="true" />
                              )
                            ) : (
                              <ArrowUpDown
                                size={13}
                                className="meca-users-sort-idle"
                                aria-hidden="true"
                              />
                            )}
                          </button>
                        </th>
                        <th
                          scope="col"
                          className="meca-identity-th meca-workers-col-doc"
                          aria-sort={
                            workerSortKey === 'document'
                              ? workerSortDir === 'asc'
                                ? 'ascending'
                                : 'descending'
                              : 'none'
                          }
                        >
                          <button
                            type="button"
                            className={`meca-users-sort-btn ${
                              workerSortKey === 'document' ? 'is-sorted' : ''
                            }`}
                            data-testid="workers-sort-document"
                            onClick={() => handleToggleWorkerSort('document')}
                          >
                            <span>Documento</span>
                            {workerSortKey === 'document' ? (
                              workerSortDir === 'asc' ? (
                                <ArrowUp size={13} aria-hidden="true" />
                              ) : (
                                <ArrowDown size={13} aria-hidden="true" />
                              )
                            ) : (
                              <ArrowUpDown
                                size={13}
                                className="meca-users-sort-idle"
                                aria-hidden="true"
                              />
                            )}
                          </button>
                        </th>
                        <th
                          scope="col"
                          className="meca-identity-th meca-workers-col-status"
                          aria-sort={
                            workerSortKey === 'status'
                              ? workerSortDir === 'asc'
                                ? 'ascending'
                                : 'descending'
                              : 'none'
                          }
                        >
                          <button
                            type="button"
                            className={`meca-users-sort-btn ${
                              workerSortKey === 'status' ? 'is-sorted' : ''
                            }`}
                            data-testid="workers-sort-status"
                            onClick={() => handleToggleWorkerSort('status')}
                          >
                            <span>Estado</span>
                            {workerSortKey === 'status' ? (
                              workerSortDir === 'asc' ? (
                                <ArrowUp size={13} aria-hidden="true" />
                              ) : (
                                <ArrowDown size={13} aria-hidden="true" />
                              )
                            ) : (
                              <ArrowUpDown
                                size={13}
                                className="meca-users-sort-idle"
                                aria-hidden="true"
                              />
                            )}
                          </button>
                        </th>
                      </tr>
                    </thead>
                    <tbody>
                      {visibleWorkers.map((w) => (
                        <tr
                          key={w.id}
                          data-testid={`worker-row-${w.employeeCode}`}
                        >
                          <td className="meca-identity-td">
                            <div className="meca-identity-worker-cell">
                              <span className="meca-identity-worker-name">
                                {w.firstName} {w.lastName}
                              </span>
                              <span className="meca-identity-worker-code">
                                {w.employeeCode}
                              </span>
                            </div>
                          </td>
                          <td className="meca-identity-td">
                            <span className="meca-identity-doc">
                              {w.documentNumber || '—'}
                            </span>
                          </td>
                          <td className="meca-identity-td">
                            {w.active ? (
                              <span className="meca-identity-pill meca-identity-pill--ok">
                                <CheckCircle2 size={12} aria-hidden="true" />
                                <span>Activo</span>
                              </span>
                            ) : (
                              <span className="meca-identity-pill meca-identity-pill--muted">
                                <MinusCircle size={12} aria-hidden="true" />
                                <span>Inactivo</span>
                              </span>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {filteredWorkers.length > PAGE_SIZE && (
                  <div
                    className="meca-identity-pagination"
                    role="navigation"
                    aria-label="Paginación de trabajadores"
                  >
                    <span className="meca-identity-pagination-info">
                      Página <strong>{safeWorkersPage + 1}</strong> de{' '}
                      <strong>{workersPageCount}</strong> (paginación local)
                    </span>
                    <div className="meca-identity-pagination-actions">
                      <button
                        type="button"
                        className="meca-identity-btn meca-identity-btn--sm"
                        data-testid="workers-prev-page"
                        onClick={() =>
                          setWorkersPage((prev) => Math.max(0, prev - 1))
                        }
                        disabled={safeWorkersPage === 0}
                      >
                        <ChevronLeft size={14} aria-hidden="true" />
                        Anterior
                      </button>
                      <button
                        type="button"
                        className="meca-identity-btn meca-identity-btn--sm"
                        data-testid="workers-next-page"
                        onClick={() =>
                          setWorkersPage((prev) =>
                            Math.min(workersPageCount - 1, prev + 1),
                          )
                        }
                        disabled={safeWorkersPage >= workersPageCount - 1}
                      >
                        Siguiente
                        <ChevronRight size={14} aria-hidden="true" />
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>

          <aside
            className="meca-workers-summary-panel"
            data-testid="workers-summary-panel"
            aria-label="Resumen de trabajadores"
          >
            <div className="meca-workers-summary-head">
              <div className="meca-workers-summary-title-row">
                <span className="meca-workers-summary-dot" aria-hidden="true" />
                <h3 className="meca-workers-summary-title">
                  Resumen de trabajadores
                </h3>
              </div>
              <p className="meca-workers-summary-scope">
                Registros cargados en tu alcance autorizado.
              </p>
            </div>

            {loadingWorkers && (
              <div
                className="meca-workers-summary-state"
                role="status"
                aria-live="polite"
              >
                Cargando resumen de trabajadores...
              </div>
            )}

            {!loadingWorkers && workersError && (
              <div
                className="meca-workers-summary-state meca-workers-summary-state--error"
                role="alert"
                data-testid="workers-summary-error"
              >
                Resumen no disponible. No se pudieron cargar los trabajadores.
              </div>
            )}

            {!loadingWorkers && !workersError && (
              <>
                <div className="meca-workers-summary-total-box">
                  <span className="meca-workers-summary-total-label">
                    Total en alcance
                  </span>
                  <span
                    className="meca-workers-summary-total-value"
                    data-testid="workers-summary-total"
                  >
                    {workerMetrics.total}
                  </span>
                </div>

                <div className="meca-workers-summary-stats">
                  <div className="meca-workers-summary-stat">
                    <span className="meca-workers-summary-stat-label">
                      <span
                        className="meca-workers-summary-swatch meca-workers-summary-swatch--active"
                        aria-hidden="true"
                      />
                      Activos
                    </span>
                    <span
                      className="meca-workers-summary-stat-value"
                      data-testid="workers-summary-active"
                    >
                      {workerMetrics.active}
                    </span>
                  </div>

                  <div className="meca-workers-summary-stat">
                    <span className="meca-workers-summary-stat-label">
                      <span
                        className="meca-workers-summary-swatch meca-workers-summary-swatch--inactive"
                        aria-hidden="true"
                      />
                      Inactivos
                    </span>
                    <span
                      className="meca-workers-summary-stat-value"
                      data-testid="workers-summary-inactive"
                    >
                      {workerMetrics.inactive}
                    </span>
                  </div>
                </div>

                <WorkersSummaryChart
                  total={workerMetrics.total}
                  active={workerMetrics.active}
                  inactive={workerMetrics.inactive}
                />

                {workerMetrics.total === 0 && (
                  <div className="meca-workers-summary-state">
                    Sin trabajadores registrados en tu alcance.
                  </div>
                )}

                {workerMetrics.hasFilter && (
                  <div
                    className="meca-workers-summary-filtered"
                    data-testid="workers-summary-filtered"
                  >
                    <p className="meca-workers-summary-filtered-title">
                      Resultados filtrados
                    </p>
                    <div className="meca-workers-summary-filtered-row">
                      <span>Coincidentes</span>
                      <strong>{workerMetrics.filteredTotal}</strong>
                    </div>
                    <div className="meca-workers-summary-filtered-row">
                      <span>Activos / Inactivos</span>
                      <strong>
                        {workerMetrics.filteredActive} /{' '}
                        {workerMetrics.filteredInactive}
                      </strong>
                    </div>
                  </div>
                )}
              </>
            )}
          </aside>
        </section>
      )}

      {/* Roles Tab (Read-Only Canonical Roles) */}
      {activeTab === 'roles' && (
        <section
          data-testid="roles-section"
          style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}
        >
          <div
            data-testid="roles-readonly-banner"
            className="meca-identity-notice meca-identity-notice--compact"
          >
            <ShieldCheck
              size={16}
              aria-hidden="true"
              style={{ flexShrink: 0, color: '#155a8a' }}
            />
            <span>
              <strong>Catálogo canónico de solo lectura:</strong> los permisos
              de cada rol están definidos por la política del sistema y no se
              editan desde la interfaz.
            </span>
          </div>

          <div
            className="meca-identity-toolbar"
            role="region"
            aria-label="Filtros de roles"
          >
            <div className="meca-identity-filters">
              <div className="meca-identity-search-wrap">
                <Search
                  size={15}
                  className="meca-identity-search-icon"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  className="meca-identity-search-input"
                  placeholder="Buscar por código, nombre o descripción..."
                  aria-label="Buscar roles"
                  value={roleSearch}
                  onChange={(e) => setRoleSearch(e.target.value)}
                  data-testid="roles-search-input"
                />
              </div>
            </div>
            <div className="meca-identity-summary" aria-live="polite">
              Mostrando <strong>{filteredRoles.length}</strong> de{' '}
              <strong>{roles.length}</strong> roles
            </div>
          </div>

          {loadingRoles && (
            <div
              className="meca-identity-empty-state"
              role="status"
              aria-live="polite"
            >
              <p className="meca-identity-empty-title">Cargando roles...</p>
            </div>
          )}

          {rolesError && (
            <div
              className="meca-identity-error-state"
              data-testid="error-state"
              role="alert"
            >
              <h3 className="meca-identity-error-title">
                Error al cargar roles
              </h3>
              <p className="meca-identity-error-msg">{rolesError}</p>
              <div>
                <button
                  type="button"
                  className="meca-identity-btn meca-identity-btn--sm"
                  onClick={() => void fetchRoles()}
                >
                  Reintentar
                </button>
              </div>
            </div>
          )}

          {!loadingRoles && !rolesError && filteredRoles.length === 0 && (
            <div
              className="meca-identity-empty-state"
              data-testid="roles-empty-state"
            >
              <h3 className="meca-identity-empty-title">
                {roles.length === 0
                  ? 'Sin roles registrados'
                  : 'Sin roles coincidentes'}
              </h3>
              <p className="meca-identity-empty-msg">
                {roles.length === 0
                  ? 'No se encontraron roles en el catálogo del sistema.'
                  : 'No se encontraron roles para la búsqueda aplicada.'}
              </p>
              {roles.length > 0 && roleSearch.trim() && (
                <button
                  type="button"
                  className="meca-identity-btn meca-identity-btn--sm"
                  onClick={() => setRoleSearch('')}
                >
                  Restablecer búsqueda
                </button>
              )}
            </div>
          )}

          {!loadingRoles && !rolesError && filteredRoles.length > 0 && (
            <div className="meca-roles-grid">
              {filteredRoles.map((role) => (
                <article
                  key={role.code}
                  data-testid={`role-card-${role.code}`}
                  className={`meca-role-card meca-role-card--${getRoleTone(role.code)}`}
                >
                  <div className="meca-role-header">
                    <span className="meca-role-icon-badge" aria-hidden="true">
                      {getRoleIcon(role.code)}
                    </span>
                    <h3 className="meca-role-title">{role.name}</h3>
                  </div>
                  <p className="meca-role-desc">
                    {role.description || 'Rol canónico del sistema'}
                  </p>
                  <div className="meca-role-footer">
                    <span className="meca-role-code-label">Código</span>
                    <code className="meca-role-code">{role.code}</code>
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>
      )}
    </div>
  );
};
