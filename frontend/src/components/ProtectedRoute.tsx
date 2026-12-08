import React from 'react';
import { useAuth } from '../context/useAuth';

export interface ProtectedRouteProps {
  children: React.ReactNode;
  requiredPermission?: string;
  unauthenticatedFallback?: React.ReactNode;
}

export const ProtectedRoute: React.FC<ProtectedRouteProps> = ({
  children,
  requiredPermission,
  unauthenticatedFallback,
}) => {
  const { loading, authenticated, hasPermission } = useAuth();

  if (loading) {
    return (
      <div
        data-testid="protected-route-loading"
        className="meca-loading-screen"
        role="status"
      >
        <div className="meca-loading-card">
          <span className="meca-loading-mark" aria-hidden="true">
            M
          </span>
          <span className="meca-loading-brand">
            Meca-PRO <small>MES V2</small>
          </span>
          <span className="meca-loading-spinner" aria-hidden="true" />
          <p>Cargando sesión...</p>
        </div>
      </div>
    );
  }

  if (!authenticated) {
    if (unauthenticatedFallback) {
      return <>{unauthenticatedFallback}</>;
    }
    return (
      <div
        data-testid="protected-route-unauthenticated"
        style={{ padding: '2rem', textAlign: 'center' }}
      >
        <p>Debe iniciar sesión para acceder a este recurso.</p>
      </div>
    );
  }

  if (requiredPermission && !hasPermission(requiredPermission)) {
    return (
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
          No tiene los permisos requeridos para esta sección (
          <code style={{ fontFamily: 'var(--font-mono)' }}>
            {requiredPermission}
          </code>
          ).
        </p>
      </div>
    );
  }

  return <>{children}</>;
};
