import React, {
  useCallback,
  useEffect,
  useId,
  useMemo,
  useRef,
  useState,
} from 'react';
import { createPortal } from 'react-dom';
import {
  Calendar,
  ChevronLeft,
  ChevronRight,
  Clock,
  Minus,
  Plus,
  X,
} from 'lucide-react';

export interface MecaDateTimePickerProps {
  id?: string;
  value: string; // YYYY-MM-DDTHH:mm (or empty string when unset)
  onChange: (value: string) => void;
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

interface ParsedDateTime {
  year: number;
  month: number;
  day: number;
  hour: number;
  minute: number;
  dateIso: string;
}

function parseDateTime(raw: string): ParsedDateTime | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/.exec(raw.trim());
  if (!m) return null;
  const year = Number(m[1]);
  const month = Number(m[2]) - 1;
  const day = Number(m[3]);
  const hour = Number(m[4]);
  const minute = Number(m[5]);
  if (
    month < 0 ||
    month > 11 ||
    day < 1 ||
    day > 31 ||
    hour < 0 ||
    hour > 23 ||
    minute < 0 ||
    minute > 59
  ) {
    return null;
  }
  const check = new Date(year, month, day);
  if (
    check.getFullYear() !== year ||
    check.getMonth() !== month ||
    check.getDate() !== day
  ) {
    return null;
  }
  return {
    year,
    month,
    day,
    hour,
    minute,
    dateIso: toLocalIsoDate(year, month, day),
  };
}

function formatDisplayDateTime(raw: string): string {
  const parsed = parseDateTime(raw);
  if (!parsed) return raw;
  return `${pad2(parsed.day)}/${pad2(parsed.month + 1)}/${parsed.year}, ${pad2(parsed.hour)}:${pad2(parsed.minute)}`;
}

function getTodayIso(): string {
  const now = new Date();
  return toLocalIsoDate(now.getFullYear(), now.getMonth(), now.getDate());
}

function getLocalNowDateTime(): string {
  const now = new Date();
  return `${toLocalIsoDate(now.getFullYear(), now.getMonth(), now.getDate())}T${pad2(now.getHours())}:${pad2(now.getMinutes())}`;
}

export const MecaDateTimePicker: React.FC<MecaDateTimePickerProps> = ({
  id,
  value,
  onChange,
  placeholder = 'dd/mm/aaaa, --:--',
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
  const parsed = useMemo(() => parseDateTime(value), [value]);
  const initialDate = useMemo(() => {
    if (parsed) return { year: parsed.year, month: parsed.month };
    const now = new Date();
    return { year: now.getFullYear(), month: now.getMonth() };
  }, [parsed]);

  const [open, setOpen] = useState(false);
  const [viewYear, setViewYear] = useState(initialDate.year);
  const [viewMonth, setViewMonth] = useState(initialDate.month);
  const [announcement, setAnnouncement] = useState('');
  const [coords, setCoords] = useState<{ top: number; left: number }>({
    top: 0,
    left: 0,
  });

  const currentHour = parsed?.hour ?? 0;
  const currentMinute = parsed?.minute ?? 0;
  const selectedDateIso = parsed?.dateIso ?? '';

  const updatePosition = useCallback(() => {
    const trigger = triggerRef.current;
    if (!trigger) return;
    const rect = trigger.getBoundingClientRect();
    const viewportHeight = window.innerHeight || 800;
    const viewportWidth = window.innerWidth || 1200;
    const estimatedHeight = 405;
    const spaceBelow = viewportHeight - rect.bottom - 8;
    const spaceAbove = rect.top - 8;
    const openAbove = spaceBelow < estimatedHeight && spaceAbove > spaceBelow;
    const top = openAbove
      ? Math.max(8, rect.top - estimatedHeight - 4)
      : Math.min(
          Math.max(8, viewportHeight - estimatedHeight - 8),
          rect.bottom + 4,
        );
    const left = Math.max(8, Math.min(rect.left, viewportWidth - 316));
    setCoords({ top, left });
  }, []);

  const closePopover = useCallback((restoreFocus = false) => {
    setOpen(false);
    if (restoreFocus) {
      window.setTimeout(() => {
        triggerRef.current?.focus();
      }, 0);
    }
  }, []);

  const openPopover = useCallback(() => {
    if (disabled) return;
    if (parsed) {
      setViewYear(parsed.year);
      setViewMonth(parsed.month);
    } else {
      const now = new Date();
      setViewYear(now.getFullYear());
      setViewMonth(now.getMonth());
    }
    updatePosition();
    setOpen(true);
  }, [disabled, parsed, updatePosition]);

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
      closePopover(false);
    };

    const handleViewportChange = () => {
      updatePosition();
    };

    document.addEventListener('mousedown', handlePointerDown);
    window.addEventListener('resize', handleViewportChange);
    window.addEventListener('scroll', handleViewportChange, true);
    return () => {
      document.removeEventListener('mousedown', handlePointerDown);
      window.removeEventListener('resize', handleViewportChange);
      window.removeEventListener('scroll', handleViewportChange, true);
    };
  }, [open, closePopover, updatePosition]);

  const calendarDays = useMemo(() => {
    const firstDay = new Date(viewYear, viewMonth, 1);
    const startOffset = (firstDay.getDay() + 6) % 7; // Monday = 0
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
    }> = [];

    for (let i = startOffset - 1; i >= 0; i--) {
      const d = daysInPrevMonth - i;
      cells.push({
        iso: toLocalIsoDate(prevMonthYear, prevMonthIdx, d),
        day: d,
        outside: true,
      });
    }

    for (let d = 1; d <= daysInMonth; d++) {
      cells.push({
        iso: toLocalIsoDate(viewYear, viewMonth, d),
        day: d,
        outside: false,
      });
    }

    const nextMonthYear = viewMonth === 11 ? viewYear + 1 : viewYear;
    const nextMonthIdx = viewMonth === 11 ? 0 : viewMonth + 1;
    let nextDay = 1;
    while (cells.length % 7 !== 0) {
      cells.push({
        iso: toLocalIsoDate(nextMonthYear, nextMonthIdx, nextDay),
        day: nextDay,
        outside: true,
      });
      nextDay++;
    }

    return cells;
  }, [viewYear, viewMonth]);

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

  const emitDateTime = (dateIso: string, hour: number, minute: number) => {
    const next = `${dateIso}T${pad2(hour)}:${pad2(minute)}`;
    onChange(next);
    return next;
  };

  const handleSelectDate = (iso: string) => {
    const next = emitDateTime(iso, currentHour, currentMinute);
    setAnnouncement(`Fecha y hora: ${formatDisplayDateTime(next)}`);
  };

  const updateHour = (nextHour: number) => {
    const wrapped = ((nextHour % 24) + 24) % 24;
    const baseDate = selectedDateIso || todayIso;
    const next = emitDateTime(baseDate, wrapped, currentMinute);
    setAnnouncement(`Hora: ${formatDisplayDateTime(next)}`);
  };

  const updateMinute = (nextMinute: number) => {
    const wrapped = ((nextMinute % 60) + 60) % 60;
    const baseDate = selectedDateIso || todayIso;
    const next = emitDateTime(baseDate, currentHour, wrapped);
    setAnnouncement(`Minutos: ${formatDisplayDateTime(next)}`);
  };

  const handleHourInput = (raw: string) => {
    const digits = raw.replace(/\D/g, '').slice(0, 2);
    if (!digits) return;
    const num = Number(digits);
    if (num >= 0 && num <= 23) {
      updateHour(num);
    }
  };

  const handleMinuteInput = (raw: string) => {
    const digits = raw.replace(/\D/g, '').slice(0, 2);
    if (!digits) return;
    const num = Number(digits);
    if (num >= 0 && num <= 59) {
      updateMinute(num);
    }
  };

  const handleDialogKeyDown = (event: React.KeyboardEvent) => {
    if (event.key === 'Escape') {
      event.preventDefault();
      event.stopPropagation();
      event.nativeEvent.stopPropagation();
      closePopover(true);
    }
  };

  return (
    <div className={`meca-ctrl-wrap ${className}`.trim()}>
      {testId && (
        <input
          type="datetime-local"
          className="meca-ctrl-native-proxy"
          data-testid={testId}
          value={value}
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
        onClick={() => (open ? closePopover(false) : openPopover())}
        onKeyDown={(e) => {
          if (
            !open &&
            (e.key === 'ArrowDown' || e.key === 'Enter' || e.key === ' ')
          ) {
            e.preventDefault();
            openPopover();
          } else if (open && e.key === 'Escape') {
            e.preventDefault();
            e.stopPropagation();
            e.nativeEvent.stopPropagation();
            closePopover(true);
          }
        }}
      >
        <span
          className={`meca-ctrl-trigger-text ${!value ? 'is-placeholder' : ''}`}
        >
          {value ? formatDisplayDateTime(value) : placeholder}
        </span>
        <span className="meca-ctrl-trigger-icons">
          {!required && value && !disabled && (
            <span
              role="button"
              tabIndex={-1}
              className="meca-ctrl-clear-btn"
              aria-label="Limpiar fecha y hora"
              onClick={(e) => {
                e.stopPropagation();
                onChange('');
                setAnnouncement('Fecha y hora limpiada');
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
            aria-modal="false"
            aria-label="Selector de fecha y hora"
            className="meca-ctrl-popover meca-date-popover meca-datetime-popover"
            style={{
              top: `${coords.top}px`,
              left: `${coords.left}px`,
            }}
            onKeyDown={handleDialogKeyDown}
          >
            <div className="meca-date-head">
              <button
                type="button"
                className="meca-date-nav-btn"
                aria-label="Mes anterior"
                onClick={goPrevMonth}
              >
                <ChevronLeft size={16} aria-hidden="true" />
              </button>
              <span className="meca-date-month-label">
                {MONTH_NAMES[viewMonth]} {viewYear}
              </span>
              <button
                type="button"
                className="meca-date-nav-btn"
                aria-label="Mes siguiente"
                onClick={goNextMonth}
              >
                <ChevronRight size={16} aria-hidden="true" />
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
                const isSelected = cell.iso === selectedDateIso;
                const isToday = cell.iso === todayIso;
                return (
                  <button
                    key={cell.iso}
                    type="button"
                    aria-label={cell.iso}
                    aria-pressed={isSelected}
                    className={`meca-date-day ${cell.outside ? 'is-outside' : ''} ${isToday ? 'is-today' : ''} ${isSelected ? 'is-selected' : ''}`.trim()}
                    onClick={() => handleSelectDate(cell.iso)}
                  >
                    {cell.day}
                  </button>
                );
              })}
            </div>

            <div className="meca-datetime-timebar">
              <span className="meca-datetime-time-label">
                <Clock size={14} aria-hidden="true" />
                <span>Hora</span>
              </span>
              <div className="meca-datetime-spinners">
                <div className="meca-datetime-spin-group">
                  <button
                    type="button"
                    className="meca-datetime-step-btn"
                    aria-label="Disminuir hora"
                    onClick={() => updateHour(currentHour - 1)}
                  >
                    <Minus size={12} aria-hidden="true" />
                  </button>
                  <input
                    type="text"
                    inputMode="numeric"
                    role="spinbutton"
                    aria-label="Hora"
                    aria-valuemin={0}
                    aria-valuemax={23}
                    aria-valuenow={currentHour}
                    className="meca-datetime-num-input"
                    value={pad2(currentHour)}
                    onChange={(e) => handleHourInput(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'ArrowUp') {
                        e.preventDefault();
                        updateHour(currentHour + 1);
                      } else if (e.key === 'ArrowDown') {
                        e.preventDefault();
                        updateHour(currentHour - 1);
                      }
                    }}
                  />
                  <button
                    type="button"
                    className="meca-datetime-step-btn"
                    aria-label="Aumentar hora"
                    onClick={() => updateHour(currentHour + 1)}
                  >
                    <Plus size={12} aria-hidden="true" />
                  </button>
                </div>

                <span className="meca-datetime-colon" aria-hidden="true">
                  :
                </span>

                <div className="meca-datetime-spin-group">
                  <button
                    type="button"
                    className="meca-datetime-step-btn"
                    aria-label="Disminuir minutos"
                    onClick={() => updateMinute(currentMinute - 1)}
                  >
                    <Minus size={12} aria-hidden="true" />
                  </button>
                  <input
                    type="text"
                    inputMode="numeric"
                    role="spinbutton"
                    aria-label="Minutos"
                    aria-valuemin={0}
                    aria-valuemax={59}
                    aria-valuenow={currentMinute}
                    className="meca-datetime-num-input"
                    value={pad2(currentMinute)}
                    onChange={(e) => handleMinuteInput(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'ArrowUp') {
                        e.preventDefault();
                        updateMinute(currentMinute + 1);
                      } else if (e.key === 'ArrowDown') {
                        e.preventDefault();
                        updateMinute(currentMinute - 1);
                      }
                    }}
                  />
                  <button
                    type="button"
                    className="meca-datetime-step-btn"
                    aria-label="Aumentar minutos"
                    onClick={() => updateMinute(currentMinute + 1)}
                  >
                    <Plus size={12} aria-hidden="true" />
                  </button>
                </div>
              </div>
            </div>

            <div className="meca-date-footer">
              <button
                type="button"
                className="meca-date-foot-btn"
                onClick={() => {
                  const nowVal = getLocalNowDateTime();
                  const now = new Date();
                  setViewYear(now.getFullYear());
                  setViewMonth(now.getMonth());
                  onChange(nowVal);
                  setAnnouncement(
                    `Fecha y hora actual: ${formatDisplayDateTime(nowVal)}`,
                  );
                }}
              >
                Ahora
              </button>
              <div className="meca-datetime-foot-right">
                {!required && (
                  <button
                    type="button"
                    className="meca-date-foot-btn"
                    onClick={() => {
                      onChange('');
                      setAnnouncement('Fecha y hora limpiada');
                      closePopover(true);
                    }}
                  >
                    Limpiar
                  </button>
                )}
                <button
                  type="button"
                  className="meca-date-foot-btn meca-datetime-done-btn"
                  onClick={() => closePopover(true)}
                >
                  Listo
                </button>
              </div>
            </div>
          </div>,
          document.body,
        )}
    </div>
  );
};
