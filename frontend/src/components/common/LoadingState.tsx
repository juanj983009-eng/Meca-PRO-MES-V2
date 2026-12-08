import React from 'react';

export interface LoadingStateProps {
  message?: string;
}

export const LoadingState: React.FC<LoadingStateProps> = ({
  message = 'Cargando datos...',
}) => {
  return (
    <div
      data-testid="loading-state"
      className="meca-module-loading"
      role="status"
      aria-live="polite"
    >
      <div className="meca-module-loading-spinner" aria-hidden="true" />
      <p>{message}</p>
    </div>
  );
};
