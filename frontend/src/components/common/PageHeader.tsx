import React from 'react';

export interface PageHeaderProps {
  title: string;
  subtitle?: string;
  actions?: React.ReactNode;
}

export const PageHeader: React.FC<PageHeaderProps> = ({
  title,
  subtitle,
  actions,
}) => {
  return (
    <div
      data-testid="page-header"
      style={{
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'flex-start',
        marginBottom: 'var(--space-6)',
        paddingBottom: 'var(--space-4)',
        borderBottom: '1px solid var(--color-border-default)',
        fontFamily: 'var(--font-sans)',
      }}
    >
      <div>
        <h1
          style={{
            margin: 0,
            fontSize: 'var(--font-size-screen-title)',
            fontWeight: 'var(--font-weight-bold)',
            color: 'var(--color-text-primary)',
          }}
        >
          {title}
        </h1>
        {subtitle && (
          <p
            style={{
              margin: 'var(--space-1) 0 0 0',
              fontSize: 'var(--font-size-nav)',
              color: 'var(--color-text-secondary)',
            }}
          >
            {subtitle}
          </p>
        )}
      </div>
      {actions && (
        <div style={{ display: 'flex', gap: 'var(--space-2)' }}>{actions}</div>
      )}
    </div>
  );
};
