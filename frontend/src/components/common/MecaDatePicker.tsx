import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { createPortal } from 'react-dom';
import { Calendar, ChevronLeft, ChevronRight, X } from 'lucide-react';

export interface MecaDatePickerProps {
  id?: string;
  value: string; // YYYY-MM-DD (local calendar date, empty string when unset)
  onChange: (value: string) => void;
  min?: string; // YYYY-MM-DD
  max?: string; // YYYY-MM-DD
  placeholder?: string;
  disabled?: boolean;
  required?: boolean;
  hasError?: boolean;
  size?: 'sm' | 'md';
  className?: string;
  ariaLabel?: string;
  testId?: string;
}

const MONTH_NAMES = [
  'enero',
  'febrero',
  'marzo',
  'abril',
  'mayo',
  'junio',
  'julio',
  'agosto',
  'septiembre',
  'octubre',
  'noviembre',
  'diciembre',
];

const WEEKDAYS = ['Lu', 'Ma', 'Mi', 'Ju', 'Vi', 'Sá', 'Do'];

function pad2(n: number): string {
  return String(n).padStart(2, '0');
}

function toLocalIsoDate(year: number, monthIndex: number, day: number): string {
  return `${year}-${pad2(monthIndex + 1)}-${pad2(day)}`;
}

function parseIsoDate(
  iso: string,
): { year: number; month: number; day: number } | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso.trim());
  if (!m) return null;
  const year = Number(m[1]);
  const month = Number(m[2]) - 1;
  const day = Number(m[3]);
  if (month < 0 || month > 11 || day < 1 || day > 31) return null;
  return { year, month, day };
}

function formatDisplayDate(iso: string): string {
  const parsed = parseIsoDate(iso);
  if (!parsed) return iso;
  return `${pad2(parsed.day)}/${pad2(parsed.month + 1)}/${parsed.year}`;
}

function getTodayIso(): string {
  const now = new Date();
  return toLocalIsoDate(now.getFullYear(), now.getMonth(), now.getDate());
}

export const MecaDatePicker: React.FC<MecaDatePickerProps> = ({
  id,
  value,
  onChange,
  min,
  max,
  placeholder = 'dd/mm/aaaa',
  disabled = false,
  required = false,
  hasError = false,
  size = 'md',
  className = '',
  ariaLabel,
  testId,
}) => {
  const dialogId = useId();
  const triggerRef = useRef<HTMLButtonElement | null>(null);
  const popoverRef = useRef<HTMLDivElement | null>(null);

  const todayIso = getTodayIso();
  const initialRef = parseIsoDate(value) ?? parseIsoDate(todayIso)!;

  const [open, setOpen] = useState(false);
  const [viewYear, setViewYear] = useState(initialRef.year);
  const [viewMonth, setViewMonth] = useState(initialRef.month);
  const [announcement, setAnnouncement] = useState('');
  const [coords, setCoords] = useState<{ top: number; left: number }>({
    top: 0,
    left: 0,
  });

  const updatePosition = useCallback(() => {
    const trigger = triggerRef.current;
    if (!trigger) return;
    const rect = trigger.getBoundingClientRect();
    const viewportHeight = window.innerHeight || 800;
    const viewportWidth = window.innerWidth || 1200;
    const estimatedHeight = 310;
    const spaceBelow = viewportHeight - rect.bottom - 8;
    const spaceAbove = rect.top - 8;
    const openAbove = spaceBelow < estimatedHeight && spaceAbove > spaceBelow;
    const top = openAbove
      ? Math.max(8, rect.top - estimatedHeight - 4)
      : Math.min(viewportHeight - 280, rect.bottom + 4);
    const left = Math.max(8, Math.min(rect.left, viewportWidth - 296));
    setCoords({ top, left });
  }, []);

  const closeCalendar = useCallback((restoreFocus = false) => {
    setOpen(false);
    if (restoreFocus) {
      window.setTimeout(() => {
        triggerRef.current?.focus();
      }, 0);
    }
  }, []);

  const openCalendar = useCallback(() => {
    if (disabled) return;
    const refDate = parseIsoDate(value) ?? parseIsoDate(getTodayIso())!;
    setViewYear(refDate.year);
    setViewMonth(refDate.month);
    updatePosition();
    setOpen(true);
  }, [disabled, updatePosition, value]);

  useEffect(() => {
    if (!open) return;

    const handlePointerDown = (event: MouseEvent) => {
      const target = event.target as Node;
      if (
        triggerRef.current?.contains(target) ||
        popoverRef.current?.contains(target)
      ) {
        return;
      }
      closeCalendar(false);
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        event.stopPropagation();
        closeCalendar(true);
      }
    };

    const handleViewportChange = () => updatePosition();

    document.addEventListener('mousedown', handlePointerDown);
    window.addEventListener('keydown', handleKeyDown, true);
    window.addEventListener('resize', handleViewportChange);
    window.addEventListener('scroll', handleViewportChange, true);
    return () => {
      document.removeEventListener('mousedown', handlePointerDown);
      window.removeEventListener('keydown', handleKeyDown, true);
      window.removeEventListener('resize', handleViewportChange);
      window.removeEventListener('scroll', handleViewportChange, true);
    };
  }, [open, closeCalendar, updatePosition]);

  const calendarDays = useMemo(() => {
    const firstOfMonth = new Date(viewYear, viewMonth, 1);
    const startWeekday = (firstOfMonth.getDay() + 6) % 7; // Monday = 0
    const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
    const prevMonthYear = viewMonth === 0 ? viewYear - 1 : viewYear;
    const prevMonthIdx = viewMonth === 0 ? 11 : viewMonth - 1;
    const daysInPrevMonth = new Date(
      prevMonthYear,
      prevMonthIdx + 1,
      0,
    ).getDate();

    const cells: Array<{
      iso: string;
      day: number;
      outside: boolean;
      disabled: boolean;
    }> = [];

    for (let i = startWeekday - 1; i >= 0; i--) {
      const d = daysInPrevMonth - i;
      const iso = toLocalIsoDate(prevMonthYear, prevMonthIdx, d);
      cells.push({
        iso,
        day: d,
        outside: true,
        disabled: Boolean((min && iso < min) || (max && iso > max)),
      });
    }

    for (let d = 1; d <= daysInMonth; d++) {
      const iso = toLocalIsoDate(viewYear, viewMonth, d);
      cells.push({
        iso,
        day: d,
        outside: false,
        disabled: Boolean((min && iso < min) || (max && iso > max)),
      });
    }

    const nextMonthYear = viewMonth === 11 ? viewYear + 1 : viewYear;
    const nextMonthIdx = viewMonth === 11 ? 0 : viewMonth + 1;
    let nextDay = 1;
    while (cells.length % 7 !== 0) {
      const iso = toLocalIsoDate(nextMonthYear, nextMonthIdx, nextDay);
      cells.push({
        iso,
        day: nextDay,
        outside: true,
        disabled: Boolean((min && iso < min) || (max && iso > max)),
      });
      nextDay++;
    }

    return cells;
  }, [viewYear, viewMonth, min, max]);

  const goPrevMonth = () => {
    if (viewMonth === 0) {
      setViewYear((y) => y - 1);
      setViewMonth(11);
    } else {
      setViewMonth((m) => m - 1);
    }
  };

  const goNextMonth = () => {
    if (viewMonth === 11) {
      setViewYear((y) => y + 1);
      setViewMonth(0);
    } else {
      setViewMonth((m) => m + 1);
    }
  };

  const handleSelectDate = (iso: string) => {
    onChange(iso);
    setAnnouncement(`Fecha seleccionada: ${formatDisplayDate(iso)}`);
    closeCalendar(true);
  };

  const todayDisabled = Boolean(
    (min && todayIso < min) || (max && todayIso > max),
  );

  return (
    <div className={`meca-ctrl-wrap ${className}`.trim()}>
      {testId && (
        <input
          type="date"
          className="meca-ctrl-native-proxy"
          data-testid={testId}
          value={value}
          min={min}
          max={max}
          disabled={disabled}
          required={required}
          tabIndex={-1}
          aria-hidden="true"
          onChange={(e) => onChange(e.target.value)}
        />
      )}

      <button
        ref={triggerRef}
        id={id}
        type="button"
        aria-haspopup="dialog"
        aria-expanded={open}
        aria-controls={dialogId}
        aria-label={ariaLabel}
        aria-required={required || undefined}
        disabled={disabled}
        className={`meca-ctrl-trigger ${size === 'sm' ? 'meca-ctrl-trigger--sm' : ''} ${hasError ? 'has-error' : ''}`.trim()}
        onClick={() => (open ? closeCalendar(false) : openCalendar())}
      >
        <span
          className={`meca-ctrl-trigger-text ${!value ? 'is-placeholder' : ''}`}
        >
          {value ? formatDisplayDate(value) : placeholder}
        </span>
        <span className="meca-ctrl-trigger-icons">
          {!required && value && !disabled && (
            <span
              role="button"
              tabIndex={-1}
              className="meca-ctrl-clear-btn"
              aria-label="Limpiar fecha"
              onClick={(e) => {
                e.stopPropagation();
                onChange('');
                setAnnouncement('Fecha limpiada');
              }}
            >
              <X size={13} aria-hidden="true" />
            </span>
          )}
          <Calendar size={15} aria-hidden="true" />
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
            id={dialogId}
            role="dialog"
            aria-label="Selector de fecha"
            className="meca-ctrl-popover meca-date-popover"
            style={{
              top: `${coords.top}px`,
              left: `${coords.left}px`,
            }}
          >
            <div className="meca-date-head">
              <button
                type="button"
                className="meca-date-nav-btn"
                onClick={goPrevMonth}
                aria-label="Mes anterior"
              >
                <ChevronLeft size={15} aria-hidden="true" />
              </button>
              <span className="meca-date-month-label">
                {MONTH_NAMES[viewMonth]} {viewYear}
              </span>
              <button
                type="button"
                className="meca-date-nav-btn"
                onClick={goNextMonth}
                aria-label="Mes siguiente"
              >
                <ChevronRight size={15} aria-hidden="true" />
              </button>
            </div>

            <div className="meca-date-weekdays" aria-hidden="true">
              {WEEKDAYS.map((wd) => (
                <span key={wd}>{wd}</span>
              ))}
            </div>

            <div
              className="meca-date-grid"
              role="grid"
              aria-label="Días del mes"
            >
              {calendarDays.map((cell) => {
                const isSelected = cell.iso === value;
                const isToday = cell.iso === todayIso;
                return (
                  <button
                    key={cell.iso}
                    type="button"
                    disabled={cell.disabled}
                    aria-label={formatDisplayDate(cell.iso)}
                    aria-pressed={isSelected}
                    className={`meca-date-day ${cell.outside ? 'is-outside' : ''} ${isToday ? 'is-today' : ''} ${isSelected ? 'is-selected' : ''}`.trim()}
                    onClick={() => handleSelectDate(cell.iso)}
                  >
                    {cell.day}
                  </button>
                );
              })}
            </div>

            <div className="meca-date-footer">
              <button
                type="button"
                className="meca-date-foot-btn"
                disabled={todayDisabled}
                onClick={() => handleSelectDate(todayIso)}
              >
                Hoy
              </button>
              {!required && (
                <button
                  type="button"
                  className="meca-date-foot-btn"
                  onClick={() => {
                    onChange('');
                    setAnnouncement('Fecha limpiada');
                    closeCalendar(true);
                  }}
                >
                  Limpiar
                </button>
              )}
            </div>
          </div>,
          document.body,
        )}
    </div>
  );
};
