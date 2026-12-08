import { useCallback, useEffect, useState } from 'react';
import { maintenanceApi } from '../../../api/maintenanceApi';
import type { FailureReport, MaintenanceTechnician } from '../../../api/types';
import { formatApiErrorMessage } from '../../../utils/errorUtils';

interface TechniciansFetchState {
  key: string;
  technicians: MaintenanceTechnician[];
  loading: boolean;
  loadError: string | null;
}

export function useReportTechnicians(
  isOpen: boolean,
  report: FailureReport | null,
) {
  const reportId = report?.id ?? null;
  const companyId = report?.companyId ?? null;
  const plantId = report?.plantId ?? undefined;
  const areaId = report?.areaId ?? undefined;

  const activeKey =
    isOpen && reportId && companyId
      ? `${reportId}:${companyId}:${plantId ?? ''}:${areaId ?? ''}`
      : null;

  const [state, setState] = useState<TechniciansFetchState | null>(null);
  const [reloadCounter, setReloadCounter] = useState<number>(0);

  useEffect(() => {
    if (!activeKey || !companyId) {
      return;
    }
    let cancelled = false;
    maintenanceApi
      .listTechnicians({
        companyId,
        plantId,
        areaId,
      })
      .then((data) => {
        if (!cancelled) {
          setState({
            key: activeKey,
            technicians: data,
            loading: false,
            loadError: null,
          });
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setState({
            key: activeKey,
            technicians: [],
            loading: false,
            loadError: formatApiErrorMessage(
              err,
              'No se pudieron cargar los técnicos elegibles.',
            ),
          });
        }
      });

    return () => {
      cancelled = true;
    };
  }, [activeKey, companyId, plantId, areaId, reloadCounter]);

  const reload = useCallback(() => {
    setState(null);
    setReloadCounter((c) => c + 1);
  }, []);

  if (!activeKey) {
    return {
      technicians: [] as MaintenanceTechnician[],
      loading: false,
      loadError: null,
      reload,
    };
  }

  if (!state || state.key !== activeKey) {
    return {
      technicians: [] as MaintenanceTechnician[],
      loading: true,
      loadError: null,
      reload,
    };
  }

  return {
    technicians: state.technicians,
    loading: state.loading,
    loadError: state.loadError,
    reload,
  };
}
