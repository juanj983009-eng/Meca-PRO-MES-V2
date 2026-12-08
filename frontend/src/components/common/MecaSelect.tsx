import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { createPortal } from 'react-dom';
import { Check, ChevronDown, Search } from 'lucide-react';

export interface MecaSelectOption {
  value: string;
  label: string;
  description?: string;
  disabled?: boolean;
}

export interface MecaSelectProps {
  id?: string;
  value: string;
  onChange: (value: string) => void;
  options: MecaSelectOption[];
  placeholder?: string;
  disabled?: boolean;
  required?: boolean;
  hasError?: boolean;
  searchable?: boolean;
  size?: 'sm' | 'md';
  className?: string;
  ariaLabel?: string;
  ariaLabelledBy?: string;
  testId?: string;
  emptyMessage?: string;
  title?: string;
  triggerRef?: React.RefObject<HTMLButtonElement | null>;
}

export const MecaSelect: React.FC<MecaSelectProps> = ({
  id,
  value,
  onChange,
  options,
  placeholder = 'Seleccionar...',
  disabled = false,
  required = false,
  hasError = false,
  searchable,
  size = 'md',
  className = '',
  ariaLabel,
  ariaLabelledBy,
  testId,
  emptyMessage = 'Sin opciones disponibles',
  title,
  triggerRef: externalTriggerRef,
}) => {
  const listboxId = useId();
  const internalTriggerRef = useRef<HTMLButtonElement | null>(null);
  const triggerRef = externalTriggerRef ?? internalTriggerRef;
  const popoverRef = useRef<HTMLDivElement | null>(null);
  const searchRef = useRef<HTMLInputElement | null>(null);

  const [open, setOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState<number>(-1);
  const [announcement, setAnnouncement] = useState('');
  const [coords, setCoords] = useState<{
    top: number;
    left: number;
    width: number;
    maxListHeight: number;
  }>({ top: 0, left: 0, width: 220, maxListHeight: 380 });

  const enableSearch = searchable ?? options.length > 8;

  const selectedOption = useMemo(
    () => options.find((opt) => opt.value === value) ?? null,
    [options, value],
  );

  const filteredOptions = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return options;
    return options.filter(
      (opt) =>
        opt.label.toLowerCase().includes(q) ||
        opt.value.toLowerCase().includes(q) ||
        (opt.description ? opt.description.toLowerCase().includes(q) : false),
    );
  }, [options, searchQuery]);

  const updatePosition = useCallback(() => {
    const trigger = triggerRef.current;
    if (!trigger) return;
    const rect = trigger.getBoundingClientRect();
    const viewportHeight = window.innerHeight || 800;
    const viewportWidth = window.innerWidth || 1200;
    const chromeHeight = enableSearch ? 50 : 14;
    const desiredHeight = Math.max(88, options.length * 36 + chromeHeight);
    const spaceBelow = viewportHeight - rect.bottom - 8;
    const spaceAbove = rect.top - 8;
    const openAbove =
      spaceBelow < Math.min(394, desiredHeight) && spaceAbove > spaceBelow;
    const available = Math.max(120, openAbove ? spaceAbove : spaceBelow);
    const maxListHeight = Math.max(
      100,
      Math.min(380, available - chromeHeight),
    );
    const estimatedHeight = Math.min(
      desiredHeight,
      maxListHeight + chromeHeight,
    );
    const top = openAbove
      ? Math.max(8, rect.top - estimatedHeight - 4)
      : Math.min(viewportHeight - 60, rect.bottom + 4);
    const width = Math.max(rect.width, 180);
    const left = Math.max(8, Math.min(rect.left, viewportWidth - width - 8));
    setCoords({ top, left, width, maxListHeight });
  }, [options.length, enableSearch]);

  const closeMenu = useCallback((restoreFocus = false) => {
    setOpen(false);
    setSearchQuery('');
    setActiveIndex(-1);
    if (restoreFocus) {
      window.setTimeout(() => {
        triggerRef.current?.focus();
      }, 0);
    }
  }, []);

  const openMenu = useCallback(() => {
    if (disabled) return;
    updatePosition();
    const initialIdx = Math.max(
      0,
      options.findIndex((opt) => opt.value === value && !opt.disabled),
    );
    setActiveIndex(initialIdx);
    setOpen(true);
  }, [disabled, options, updatePosition, value]);

  const selectOption = useCallback(
    (opt: MecaSelectOption) => {
      if (opt.disabled) return;
      onChange(opt.value);
      setAnnouncement(`${opt.label} seleccionado`);
      closeMenu(true);
    },
    [onChange, closeMenu],
  );

  useEffect(() => {
    if (!open) return;

    const focusTimer = window.setTimeout(() => {
      if (enableSearch && searchRef.current) {
        searchRef.current.focus();
      }
    }, 0);

    const handlePointerDown = (event: MouseEvent) => {
      const target = event.target as Node;
      if (
        triggerRef.current?.contains(target) ||
        popoverRef.current?.contains(target)
      ) {
        return;
      }
      closeMenu(false);
    };

    const handleViewportChange = () => {
      updatePosition();
    };

    document.addEventListener('mousedown', handlePointerDown);
    window.addEventListener('resize', handleViewportChange);
    window.addEventListener('scroll', handleViewportChange, true);
    return () => {
      window.clearTimeout(focusTimer);
      document.removeEventListener('mousedown', handlePointerDown);
      window.removeEventListener('resize', handleViewportChange);
      window.removeEventListener('scroll', handleViewportChange, true);
    };
  }, [open, enableSearch, closeMenu, updatePosition]);

  const moveActive = (delta: number) => {
    if (filteredOptions.length === 0) return;
    let next = activeIndex;
    for (let step = 0; step < filteredOptions.length; step++) {
      next = (next + delta + filteredOptions.length) % filteredOptions.length;
      if (!filteredOptions[next].disabled) {
        setActiveIndex(next);
        return;
      }
    }
  };

  const handleKeyDown = (event: React.KeyboardEvent) => {
    if (disabled) return;

    if (!open) {
      if (
        event.key === 'ArrowDown' ||
        event.key === 'ArrowUp' ||
        event.key === 'Enter' ||
        event.key === ' '
      ) {
        event.preventDefault();
        openMenu();
      }
      return;
    }

    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        moveActive(1);
        break;
      case 'ArrowUp':
        event.preventDefault();
        moveActive(-1);
        break;
      case 'Home': {
        event.preventDefault();
        const firstIdx = filteredOptions.findIndex((o) => !o.disabled);
        if (firstIdx >= 0) setActiveIndex(firstIdx);
        break;
      }
      case 'End': {
        event.preventDefault();
        for (let i = filteredOptions.length - 1; i >= 0; i--) {
          if (!filteredOptions[i].disabled) {
            setActiveIndex(i);
            break;
          }
        }
        break;
      }
      case 'Enter': {
        event.preventDefault();
        const target = filteredOptions[activeIndex];
        if (target && !target.disabled) {
          selectOption(target);
        }
        break;
      }
      case ' ': {
        if (!enableSearch || document.activeElement !== searchRef.current) {
          event.preventDefault();
          const target = filteredOptions[activeIndex];
          if (target && !target.disabled) {
            selectOption(target);
          }
        }
        break;
      }
      case 'Escape':
        event.preventDefault();
        event.stopPropagation();
        closeMenu(true);
        break;
      case 'Tab':
        closeMenu(false);
        break;
      default:
        break;
    }
  };

  const activeOptionId =
    open && activeIndex >= 0 && filteredOptions[activeIndex]
      ? `${listboxId}-opt-${activeIndex}`
      : undefined;

  return (
    <div
      className={`meca-ctrl-wrap ${className}`.trim()}
      onKeyDown={handleKeyDown}
    >
      {testId && (
        <select
          className="meca-ctrl-native-proxy"
          data-testid={testId}
          value={value}
          disabled={disabled}
          required={required}
          tabIndex={-1}
          aria-hidden="true"
          onChange={(e) => onChange(e.target.value)}
        >
          {options.map((opt) => (
            <option key={opt.value} value={opt.value} disabled={opt.disabled} />
          ))}
        </select>
      )}

      <button
        ref={triggerRef}
        id={id}
        type="button"
        role="combobox"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={listboxId}
        aria-activedescendant={activeOptionId}
        aria-label={ariaLabel}
        aria-labelledby={ariaLabelledBy}
        aria-required={required || undefined}
        disabled={disabled}
        title={title}
        className={`meca-ctrl-trigger ${size === 'sm' ? 'meca-ctrl-trigger--sm' : ''} ${hasError ? 'has-error' : ''}`.trim()}
        onClick={() => (open ? closeMenu(false) : openMenu())}
      >
        <span
          className={`meca-ctrl-trigger-text ${!selectedOption ? 'is-placeholder' : ''}`}
        >
          {selectedOption ? selectedOption.label : placeholder}
        </span>
        <span className="meca-ctrl-trigger-icons" aria-hidden="true">
          <ChevronDown
            size={15}
            className={`meca-ctrl-chevron ${open ? 'is-open' : ''}`}
          />
        </span>
      </button>

      <span className="meca-sr-only" aria-live="polite">
        {announcement}
      </span>

      {open &&
        typeof document !== 'undefined' &&
        createPortal(
          <div
            ref={popoverRef}
            className="meca-ctrl-popover"
            style={{
              top: `${coords.top}px`,
              left: `${coords.left}px`,
              width: `${coords.width}px`,
            }}
            onKeyDown={handleKeyDown}
          >
            {enableSearch && (
              <div className="meca-ctrl-search-wrap">
                <Search
                  size={13}
                  className="meca-ctrl-search-icon"
                  aria-hidden="true"
                />
                <input
                  ref={searchRef}
                  type="text"
                  className="meca-ctrl-search-input"
                  placeholder="Buscar..."
                  aria-label="Filtrar opciones"
                  value={searchQuery}
                  onChange={(e) => {
                    setSearchQuery(e.target.value);
                    setActiveIndex(0);
                  }}
                />
              </div>
            )}

            <ul
              id={listboxId}
              role="listbox"
              aria-label={ariaLabel || 'Opciones'}
              className="meca-ctrl-listbox"
              style={{ maxHeight: `${coords.maxListHeight}px` }}
            >
              {filteredOptions.length === 0 ? (
                <li className="meca-ctrl-empty">{emptyMessage}</li>
              ) : (
                filteredOptions.map((opt, idx) => {
                  const isSelected = opt.value === value;
                  const isActive = idx === activeIndex;
                  return (
                    <li
                      key={`${opt.value}-${idx}`}
                      id={`${listboxId}-opt-${idx}`}
                      role="option"
                      aria-selected={isSelected}
                      aria-disabled={opt.disabled || undefined}
                      className={`meca-ctrl-option ${isSelected ? 'is-selected' : ''} ${isActive ? 'is-active' : ''} ${opt.disabled ? 'is-disabled' : ''}`.trim()}
                      onMouseEnter={() => {
                        if (!opt.disabled) setActiveIndex(idx);
                      }}
                      onMouseDown={(e) => {
                        e.preventDefault();
                        selectOption(opt);
                      }}
                    >
                      <span className="meca-ctrl-option-main">
                        <span>{opt.label}</span>
                        {opt.description && (
                          <span className="meca-ctrl-option-desc">
                            {opt.description}
                          </span>
                        )}
                      </span>
                      {isSelected && (
                        <Check
                          size={14}
                          className="meca-ctrl-option-check"
                          aria-hidden="true"
                        />
                      )}
                    </li>
                  );
                })
              )}
            </ul>
          </div>,
          document.body,
        )}
    </div>
  );
};
