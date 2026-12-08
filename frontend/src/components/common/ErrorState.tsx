import React from 'react';

export interface ErrorStateProps {
  title?: string;
  message: string;
  onRetry?: () => void;
}

export const ErrorState: React.FC<ErrorStateProps> = ({
  title = 'Error al cargar los datos',
  message,
  onRetry,
}) => {
  return (
    <div
      role="alert"
      data-testid="error-state"
      style={{
        padding: 'var(--space-4) var(--space-5)',
        backgroundColor: 'var(--color-brand-milky)',
        border: '1px solid rgba(200, 60, 60, 0.35)',
        borderRadius: 'var(--radius-card)',
        color: 'var(--color-text-primary)',
        margin: 'var(--space-4) 0',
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
        {title}
      </h3>
      <p
        style={{
          margin: 0,
          fontSize: 'var(--font-size-nav)',
          color: 'var(--color-text-secondary)',
        }}
      >
        {message}
      </p>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          data-testid="error-retry-button"
          className="meca-btn meca-btn--danger"
          style={{
            marginTop: 'var(--space-3)',
            minHeight: 'var(--control-height-base)',
          }}
        >
          Reintentar
        </button>
      )}
    </div>
  );
};
