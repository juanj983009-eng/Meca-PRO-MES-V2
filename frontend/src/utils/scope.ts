import type { UserScope } from '../api/types';

const isUuid = (val: string | null | undefined): boolean => {
  if (!val) return false;
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(
    val.trim(),
  );
};

export const formatScopeLabel = (scope: UserScope): string => {
  switch (scope.scopeType) {
    case 'COMPANY':
      return isUuid(scope.companyId)
        ? 'Empresa'
        : `Empresa (${scope.companyId || 'Global'})`;
    case 'PLANT':
      return isUuid(scope.plantId)
        ? 'Planta'
        : `Planta (${scope.plantId || 'N/A'})`;
    case 'AREA':
      return isUuid(scope.areaId)
        ? 'Área de Trabajo'
        : `Área (${scope.areaId || 'N/A'})`;
    default:
      return isUuid(scope.id) ? 'Scope Operativo' : `Scope (${scope.id})`;
  }
};
