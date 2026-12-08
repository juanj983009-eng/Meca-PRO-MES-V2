import React from 'react';

export interface EmptyStateProps {
  title?: string;
  message?: string;
}

export const EmptyState: React.FC<EmptyStateProps> = ({
  title = 'No hay datos disponibles',
  message = 'No se encontraron registros para mostrar.',
}) => {
  return (
    <div
      data-testid="empty-state"
      style={{
        padding: 'var(--space-8) var(--space-4)',
        textAlign: 'center',
        backgroundColor: 'var(--color-surface-muted)',
        borderRadius: 'var(--radius-card)',
        border: '1px dashed var(--color-border-default)',
        margin: 'var(--space-4) 0',
        fontFamily: 'var(--font-sans)',
      }}
    >
      <h3
        style={{
          margin: '0 0 var(--space-2) 0',
          fontSize: 'var(--font-size-section-title)',
          fontWeight: 'var(--font-weight-semibold)',
          color: 'var(--color-text-primary)',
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
    </div>
  );
};
