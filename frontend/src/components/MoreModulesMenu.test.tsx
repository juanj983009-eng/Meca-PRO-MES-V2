import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { MoreModulesMenu } from './MoreModulesMenu';

describe('MoreModulesMenu', () => {
  it('opens, groups into Operación and Administración, closes on Escape restoring focus, and closes on outside click', () => {
    const onSelectSection = vi.fn();

    render(
      <div>
        <div data-testid="outside">Outside</div>
        <MoreModulesMenu
          currentSection="dashboard"
          canViewWarehouse
          canViewSig
          canViewMaintenance
          canViewOrg
          canViewResources
          canViewIdentity
          canViewAudit
          onSelectSection={onSelectSection}
        />
      </div>,
    );

    const trigger = screen.getByTestId('nav-more-trigger');
    expect(trigger).toHaveTextContent('Más módulos');
    expect(trigger).toHaveAttribute('aria-expanded', 'false');
    expect(screen.getByTestId('nav-more-menu')).toHaveAttribute('hidden');

    // Open menu
    fireEvent.click(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByTestId('nav-more-menu')).not.toHaveAttribute('hidden');
    expect(screen.getByText('Operación')).toBeInTheDocument();
    expect(screen.getByText('Administración')).toBeInTheDocument();

    // Escape closes and returns focus to trigger
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(trigger).toHaveAttribute('aria-expanded', 'false');
    expect(screen.getByTestId('nav-more-menu')).toHaveAttribute('hidden');
    expect(document.activeElement).toBe(trigger);

    // Open again and click outside to close
    fireEvent.click(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'true');
    fireEvent.pointerDown(screen.getByTestId('outside'));
    expect(trigger).toHaveAttribute('aria-expanded', 'false');
  });

  it('hides group headings when only Operación items are visible and keeps active module name on trigger', () => {
    render(
      <MoreModulesMenu
        currentSection="warehouse"
        canViewWarehouse
        canViewSig={false}
        canViewMaintenance={false}
        canViewOrg={false}
        canViewResources={false}
        canViewIdentity={false}
        canViewAudit={false}
        onSelectSection={vi.fn()}
      />,
    );

    const trigger = screen.getByTestId('nav-more-trigger');
    expect(trigger).toHaveTextContent('Almacén');
    expect(trigger).toHaveClass('meca-nav-item--active');

    fireEvent.click(trigger);
    expect(screen.queryByText('Operación')).not.toBeInTheDocument();
    expect(screen.queryByText('Administración')).not.toBeInTheDocument();
    expect(screen.getByTestId('nav-warehouse')).toHaveAttribute(
      'aria-current',
      'page',
    );
  });
});
