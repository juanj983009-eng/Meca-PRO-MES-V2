import React, { useEffect, useState } from 'react';
import { useAuth } from '../../context/useAuth';
import { WorkOrderListPage } from './WorkOrderListPage';
import { WorkOrderDetailPage } from './WorkOrderDetailPage';

export interface ProductionViewProps {
  initialWorkOrderId?: string | null;
}

export const ProductionView: React.FC<ProductionViewProps> = ({
  initialWorkOrderId = null,
}) => {
  const { activeScope, user } = useAuth();
  const [currentWorkOrderId, setCurrentWorkOrderId] = useState<string | null>(
    initialWorkOrderId,
  );

  // Parse path or react to window popstate
  useEffect(() => {
    const handlePopState = () => {
      const path = window.location.pathname;
      const match = path.match(/^\/production\/work-orders\/([a-zA-Z0-9_-]+)$/);
      if (match) {
        setCurrentWorkOrderId(match[1]);
      } else if (path.startsWith('/production/work-orders')) {
        setCurrentWorkOrderId(null);
      }
    };

    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  // Check if user has exclusively AREA scope (no PLANT or COMPANY scopes)
  const isAreaOnlyScope =
    user?.scopes &&
    user.scopes.length > 0 &&
    user.scopes.every((s) => s.scopeType === 'AREA') &&
    activeScope?.scopeType === 'AREA';

  if (isAreaOnlyScope) {
    return (
      <div
        data-testid="production-area-denied"
        className="meca-production-denied"
      >
        <h2>Acceso Restringido en Scope de Área</h2>
        <p>
          Tu cuenta posee exclusivamente un scope operacional de tipo{' '}
          <strong>ÁREA</strong>. En Fase 3, la administración de Órdenes de
          Trabajo y HPs requiere un scope fabril de nivel{' '}
          <strong>PLANTA</strong> o <strong>EMPRESA</strong>.
        </p>
        <p className="meca-production-denied-help">
          Consulte con su supervisor o administrador de planta para obtener
          acceso fabril.
        </p>
      </div>
    );
  }

  const handleSelectOrder = (id: string) => {
    setCurrentWorkOrderId(id);
    if (typeof window !== 'undefined' && window.history) {
      window.history.pushState({}, '', `/production/work-orders/${id}`);
    }
  };

  const handleBackToList = () => {
    setCurrentWorkOrderId(null);
    if (typeof window !== 'undefined' && window.history) {
      window.history.pushState({}, '', '/production/work-orders');
    }
  };

  return (
    <div data-testid="production-view">
      {currentWorkOrderId ? (
        <WorkOrderDetailPage
          workOrderId={currentWorkOrderId}
          onBack={handleBackToList}
        />
      ) : (
        <WorkOrderListPage onSelectOrder={handleSelectOrder} />
      )}
    </div>
  );
};
