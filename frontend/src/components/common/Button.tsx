import React from 'react';

export interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: 'primary' | 'secondary' | 'success' | 'danger' | 'ghost';
  size?: 'sm' | 'md' | 'lg';
  dominant?: boolean;
  touchTarget?: boolean;
  icon?: React.ReactNode;
  children?: React.ReactNode;
}

export const Button: React.FC<ButtonProps> = ({
  variant = 'primary',
  size = 'md',
  dominant = false,
  touchTarget,
  icon,
  children,
  className = '',
  disabled,
  style,
  ...rest
}) => {
  void touchTarget;
  // Base heights & padding - touch target >= 44px guaranteed
  const minHeight = dominant
    ? 'var(--control-height-dominant)'
    : 'var(--control-height-base)';

  let padding = '0 var(--space-4)';
  let fontSize = 'var(--font-size-button)';
  if (size === 'sm') {
    padding = '0 var(--space-3)';
    fontSize = 'var(--font-size-label)';
  } else if (size === 'lg') {
    padding = '0 var(--space-6)';
    fontSize = 'var(--font-size-tech-val)';
  }

  // Variant color definitions based on DESIGN.md
  let bg = 'var(--color-brand-cyprus)';
  let color = 'var(--color-surface-white)';
  let border = '1px solid transparent';
  const cursor = disabled ? 'not-allowed' : 'pointer';
  const opacity = disabled ? 0.6 : 1;

  if (variant === 'secondary') {
    bg = 'var(--color-brand-milky)';
    color = 'var(--color-brand-cyprus)';
    border = '1px solid var(--color-border-default)';
  } else if (variant === 'success') {
    bg = 'var(--color-brand-mantis)';
    color = 'var(--color-text-primary)';
    border = '1px solid transparent';
  } else if (variant === 'danger') {
    bg = 'var(--color-danger)';
    color = 'var(--color-surface-white)';
    border = '1px solid transparent';
  } else if (variant === 'ghost') {
    bg = 'transparent';
    color = 'var(--color-text-secondary)';
    border = '1px solid transparent';
  }

  return (
    <button
      disabled={disabled}
      className={`meca-btn meca-btn--${variant} ${className}`.trim()}
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 'var(--space-2)',
        minHeight,
        padding,
        fontSize,
        fontWeight: 'var(--font-weight-semibold)',
        fontFamily: 'var(--font-sans)',
        backgroundColor: bg,
        color,
        border,
        borderRadius: 'var(--radius-button)',
        cursor,
        opacity,
        transition: 'all var(--transition-fast)',
        whiteSpace: 'nowrap',
        ...style,
      }}
      {...rest}
    >
      {icon && <span className="meca-btn-icon">{icon}</span>}
      {children}
    </button>
  );
};
