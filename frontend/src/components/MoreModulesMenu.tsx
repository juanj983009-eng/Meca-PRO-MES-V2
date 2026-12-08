import React, { useEffect, useId, useRef, useState } from 'react';
import {
  Building2,
  Check,
  ChevronDown,
  ChevronUp,
  ClipboardList,
  Cpu,
  Package,
  ShieldCheck,
  TabletSmartphone,
  Users,
  Wrench,
  type LucideIcon,
} from 'lucide-react';

export type MoreNavSection =
  | 'warehouse'
  | 'sig'
  | 'maintenance'
  | 'organization'
  | 'resources'
  | 'identity'
  | 'audit'
  | 'device';

export interface MoreModuleItem {
  id: MoreNavSection;
  label: string;
  group: 'operation' | 'admin';
  visible: boolean;
  path?: string;
  testId: string;
  icon: LucideIcon;
}

interface MoreModulesMenuProps {
  currentSection: string;
  canViewWarehouse: boolean;
  canViewSig: boolean;
  canViewMaintenance: boolean;
  canViewOrg: boolean;
  canViewResources: boolean;
  canViewIdentity: boolean;
  canViewAudit: boolean;
  onSelectSection: (section: MoreNavSection, path?: string) => void;
}

export const MoreModulesMenu: React.FC<MoreModulesMenuProps> = ({
  currentSection,
  canViewWarehouse,
  canViewSig,
  canViewMaintenance,
  canViewOrg,
  canViewResources,
  canViewIdentity,
  canViewAudit,
  onSelectSection,
}) => {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const menuId = useId();

  const items: MoreModuleItem[] = [
    {
      id: 'warehouse',
      label: 'Almacén',
      group: 'operation',
      visible: canViewWarehouse,
      path: '/warehouse',
      testId: 'nav-warehouse',
      icon: Package,
    },
    {
      id: 'sig',
      label: 'SIG',
      group: 'operation',
      visible: canViewSig,
      path: '/sig',
      testId: 'nav-sig',
      icon: ShieldCheck,
    },
    {
      id: 'maintenance',
      label: 'Mantenimiento',
      group: 'operation',
      visible: canViewMaintenance,
      path: '/maintenance',
      testId: 'nav-maintenance',
      icon: Wrench,
    },
    {
      id: 'device',
      label: 'Modo Dispositivo',
      group: 'operation',
      visible: true,
      testId: 'nav-device',
      icon: TabletSmartphone,
    },
    {
      id: 'organization',
      label: 'Organización',
      group: 'admin',
      visible: canViewOrg,
      testId: 'nav-organization',
      icon: Building2,
    },
    {
      id: 'resources',
      label: 'Recursos',
      group: 'admin',
      visible: canViewResources,
      testId: 'nav-resources',
      icon: Cpu,
    },
    {
      id: 'identity',
      label: 'Identidad',
      group: 'admin',
      visible: canViewIdentity,
      testId: 'nav-identity',
      icon: Users,
    },
    {
      id: 'audit',
      label: 'Auditoría',
      group: 'admin',
      visible: canViewAudit,
      testId: 'nav-audit',
      icon: ClipboardList,
    },
  ];

  const visibleItems = items.filter((item) => item.visible);
  const operationItems = visibleItems.filter(
    (item) => item.group === 'operation',
  );
  const adminItems = visibleItems.filter((item) => item.group === 'admin');
  const showGroups = operationItems.length > 0 && adminItems.length > 0;

  const activeItem = items.find((item) => item.id === currentSection);
  const triggerLabel = activeItem ? activeItem.label : 'Más módulos';

  useEffect(() => {
    if (!open) return;

    const handlePointerDown = (event: PointerEvent) => {
      if (
        containerRef.current &&
        !containerRef.current.contains(event.target as Node)
      ) {
        setOpen(false);
      }
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        setOpen(false);
        triggerRef.current?.focus();
      }
    };

    document.addEventListener('pointerdown', handlePointerDown);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [open]);

  const renderItem = (item: MoreModuleItem) => {
    const Icon = item.icon;
    const isActive = currentSection === item.id;
    return (
      <button
        key={item.id}
        type="button"
        role="menuitem"
        onClick={() => {
          onSelectSection(item.id, item.path);
          setOpen(false);
        }}
        data-testid={item.testId}
        aria-current={isActive ? 'page' : undefined}
        className={`meca-nav-item meca-nav-more-item ${isActive ? 'meca-nav-item--active' : ''}`}
      >
        <span className="meca-nav-more-icon" aria-hidden="true">
          <Icon size={16} strokeWidth={1.85} />
        </span>
        <span className="meca-nav-more-label">{item.label}</span>
        {isActive && (
          <span className="meca-nav-more-check" aria-hidden="true">
            <Check size={14} strokeWidth={2.4} />
          </span>
        )}
      </button>
    );
  };

  return (
    <div ref={containerRef} className="meca-nav-more">
      <button
        ref={triggerRef}
        type="button"
        data-testid="nav-more-trigger"
        aria-expanded={open}
        aria-haspopup="menu"
        aria-controls={menuId}
        onClick={() => setOpen((prev) => !prev)}
        className={`meca-nav-item meca-nav-more-trigger ${activeItem ? 'meca-nav-item--active' : ''}`}
      >
        <span>{triggerLabel}</span>
        <span className="meca-nav-more-chevron" aria-hidden="true">
          {open ? (
            <ChevronUp size={15} strokeWidth={2.1} />
          ) : (
            <ChevronDown size={15} strokeWidth={2.1} />
          )}
        </span>
      </button>

      <div
        id={menuId}
        role="menu"
        aria-label="Más módulos"
        data-testid="nav-more-menu"
        className="meca-nav-more-menu"
        hidden={!open}
      >
        {showGroups ? (
          <>
            <div className="meca-nav-more-group">
              <div className="meca-nav-more-heading">Operación</div>
              {operationItems.map(renderItem)}
            </div>
            <div className="meca-nav-more-divider" role="separator" />
            <div className="meca-nav-more-group">
              <div className="meca-nav-more-heading">Administración</div>
              {adminItems.map(renderItem)}
            </div>
          </>
        ) : (
          visibleItems.map(renderItem)
        )}
      </div>
    </div>
  );
};
