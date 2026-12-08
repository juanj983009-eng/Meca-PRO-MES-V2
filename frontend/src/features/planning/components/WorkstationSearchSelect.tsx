import React, { useEffect, useId, useMemo, useRef, useState } from 'react';
import { Check, ChevronDown, Search, X } from 'lucide-react';
import type { Workstation } from '../../../api/types';

export interface WorkstationSearchSelectProps {
  workstations: (Workstation & { areaName?: string })[];
  selectedWorkstationId: string;
  onWorkstationChange: (workstationId: string) => void;
  disabled?: boolean;
  labelId?: string;
}

export const WorkstationSearchSelect: React.FC<
  WorkstationSearchSelectProps
> = ({
  workstations,
  selectedWorkstationId,
  onWorkstationChange,
  disabled = false,
  labelId,
}) => {
  const [isOpen, setIsOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [highlightedIndex, setHighlightedIndex] = useState(0);
  const [announcement, setAnnouncement] = useState('');

  const containerRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const listboxId = useId();

  const selectedWorkstation = useMemo(
    () => workstations.find((ws) => ws.id === selectedWorkstationId) ?? null,
    [workstations, selectedWorkstationId],
  );

  // Preserve original order of workstations while filtering by code, name, or area
  const filteredWorkstations = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return workstations;
    return workstations.filter((ws) => {
      const codeMatch = ws.code.toLowerCase().includes(q);
      const nameMatch = ws.name.toLowerCase().includes(q);
      const areaMatch = ws.areaName
        ? ws.areaName.toLowerCase().includes(q)
        : false;
      return codeMatch || nameMatch || areaMatch;
    });
  }, [workstations, searchQuery]);

  // Close on click outside
  useEffect(() => {
    if (!isOpen) return;
    const handlePointerDown = (e: MouseEvent) => {
      if (
        containerRef.current &&
        !containerRef.current.contains(e.target as Node)
      ) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handlePointerDown);
    return () => document.removeEventListener('mousedown', handlePointerDown);
  }, [isOpen]);

  // Focus search input when opening
  useEffect(() => {
    if (isOpen) {
      searchInputRef.current?.focus();
    }
  }, [isOpen]);

  const handleOpenToggle = () => {
    if (disabled) return;
    if (!isOpen) {
      const selectedIdx = workstations.findIndex(
        (ws) => ws.id === selectedWorkstationId,
      );
      setSearchQuery('');
      setHighlightedIndex(selectedIdx >= 0 ? selectedIdx : 0);
      setIsOpen(true);
    } else {
      setIsOpen(false);
    }
  };

  const handleSelect = (ws: Workstation & { areaName?: string }) => {
    onWorkstationChange(ws.id);
    setAnnouncement(`Estación seleccionada: ${ws.code} — ${ws.name}`);
    setIsOpen(false);
    setSearchQuery('');
    triggerRef.current?.focus();
  };

  const handleClose = () => {
    setIsOpen(false);
    triggerRef.current?.focus();
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (!isOpen) {
      if (
        e.key === 'ArrowDown' ||
        e.key === 'ArrowUp' ||
        e.key === 'Enter' ||
        e.key === ' '
      ) {
        e.preventDefault();
        handleOpenToggle();
      }
      return;
    }

    if (e.key === 'Escape') {
      e.preventDefault();
      handleClose();
      return;
    }

    if (e.key === 'ArrowDown') {
      e.preventDefault();
      if (filteredWorkstations.length === 0) return;
      setHighlightedIndex((prev) =>
        prev + 1 >= filteredWorkstations.length ? 0 : prev + 1,
      );
      return;
    }

    if (e.key === 'ArrowUp') {
      e.preventDefault();
      if (filteredWorkstations.length === 0) return;
      setHighlightedIndex((prev) =>
        prev - 1 < 0 ? filteredWorkstations.length - 1 : prev - 1,
      );
      return;
    }

    if (e.key === 'Enter') {
      e.preventDefault();
      const target = filteredWorkstations[highlightedIndex];
      if (target) {
        handleSelect(target);
      }
    }
  };

  const safeHighlight =
    filteredWorkstations.length === 0
      ? -1
      : Math.min(highlightedIndex, filteredWorkstations.length - 1);

  return (
    <div
      ref={containerRef}
      className="meca-ws-select-container"
      onKeyDown={handleKeyDown}
    >
      <button
        ref={triggerRef}
        id="queue-workstation-select"
        type="button"
        data-testid="queue-workstation-select"
        role="combobox"
        aria-haspopup="listbox"
        aria-expanded={isOpen}
        aria-controls={listboxId}
        aria-labelledby={labelId}
        disabled={disabled}
        onClick={handleOpenToggle}
        className="meca-planning-filter-control meca-queue-select meca-ws-trigger"
      >
        <span className="meca-ws-trigger-text">
          {workstations.length === 0 ? (
            'Sin estaciones disponibles'
          ) : selectedWorkstation ? (
            <>
              <strong className="meca-ws-trigger-code">
                {selectedWorkstation.code}
              </strong>
              <span className="meca-ws-trigger-name">
                — {selectedWorkstation.name}
              </span>
            </>
          ) : (
            'Seleccione estación'
          )}
        </span>
        <ChevronDown
          size={15}
          strokeWidth={2}
          className={`meca-ws-trigger-chevron${isOpen ? ' meca-ws-trigger-chevron--open' : ''}`}
          aria-hidden="true"
        />
      </button>

      {/* Screen reader live announcement */}
      <span className="meca-sr-only" aria-live="polite">
        {announcement}
      </span>

      {isOpen && (
        <div
          data-testid="queue-workstation-dropdown"
          className="meca-ws-dropdown"
        >
          <div className="meca-ws-search-wrap">
            <Search
              size={14}
              strokeWidth={1.9}
              className="meca-ws-search-icon"
              aria-hidden="true"
            />
            <input
              ref={searchInputRef}
              type="text"
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                setHighlightedIndex(0);
              }}
              data-testid="queue-workstation-search"
              aria-label="Buscar estación por código o nombre"
              placeholder="Buscar por código o nombre..."
              className="meca-ws-search-input"
            />
            {searchQuery && (
              <button
                type="button"
                aria-label="Limpiar búsqueda de estación"
                onClick={() => {
                  setSearchQuery('');
                  setHighlightedIndex(0);
                  searchInputRef.current?.focus();
                }}
                className="meca-ws-search-clear"
              >
                <X size={13} strokeWidth={2} aria-hidden="true" />
              </button>
            )}
          </div>

          {filteredWorkstations.length === 0 ? (
            <div
              data-testid="queue-workstation-no-results"
              className="meca-ws-empty"
            >
              <p className="meca-ws-empty-text">
                Sin estaciones para «{searchQuery.trim()}»
              </p>
              <button
                type="button"
                onClick={() => {
                  setSearchQuery('');
                  setHighlightedIndex(0);
                  searchInputRef.current?.focus();
                }}
                className="meca-ws-empty-reset"
              >
                Limpiar búsqueda
              </button>
            </div>
          ) : (
            <ul
              id={listboxId}
              role="listbox"
              aria-labelledby={labelId}
              data-testid="queue-workstation-listbox"
              className="meca-ws-listbox"
            >
              {filteredWorkstations.map((ws, idx) => {
                const isSelected = ws.id === selectedWorkstationId;
                const isHighlighted = idx === safeHighlight;
                return (
                  <li
                    key={ws.id}
                    role="option"
                    aria-selected={isSelected}
                    data-testid={`queue-workstation-option-${ws.code}`}
                    onClick={() => handleSelect(ws)}
                    onMouseEnter={() => setHighlightedIndex(idx)}
                    className={`meca-ws-option${isSelected ? ' meca-ws-option--selected' : ''}${isHighlighted && !isSelected ? ' meca-ws-option--highlighted' : ''}`}
                  >
                    <div className="meca-ws-option-main">
                      <span className="meca-ws-option-code">{ws.code}</span>
                      <span className="meca-ws-option-name">{ws.name}</span>
                      {ws.areaName && (
                        <span className="meca-ws-option-area">
                          {ws.areaName}
                        </span>
                      )}
                    </div>
                    {isSelected && (
                      <Check
                        size={14}
                        strokeWidth={2.3}
                        className="meca-ws-option-check"
                        aria-hidden="true"
                      />
                    )}
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      )}
    </div>
  );
};
