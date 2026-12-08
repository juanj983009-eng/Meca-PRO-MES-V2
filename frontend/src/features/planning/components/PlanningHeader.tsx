import React from 'react';
import type { Plant, ShiftDto } from '../../../api/types';
import { Button } from '../../../components/common/Button';
import { MecaDatePicker } from '../../../components/common/MecaDatePicker';
import { MecaSelect } from '../../../components/common/MecaSelect';
import { RefreshCw } from 'lucide-react';

export interface PlanningHeaderProps {
  plants: Plant[];
  selectedPlantId: string;
  onPlantChange: (plantId: string) => void;
  selectedDate: string;
  onDateChange: (date: string) => void;
  shifts: ShiftDto[];
  selectedShiftId: string;
  onShiftChange: (shiftId: string) => void;
  onRefresh: () => void;
  loading?: boolean;
}

export const PlanningHeader: React.FC<PlanningHeaderProps> = ({
  plants,
  selectedPlantId,
  onPlantChange,
  selectedDate,
  onDateChange,
  shifts,
  selectedShiftId,
  onShiftChange,
  onRefresh,
  loading = false,
}) => {
  return (
    <header data-testid="planning-header" className="meca-planning-header">
      <div className="meca-planning-header-top">
        <p className="meca-planning-eyebrow">
          <span className="meca-planning-eyebrow-dot" aria-hidden="true" />
          PROGRAMACIÓN EN PLANTA
        </p>
        <h1 data-testid="planning-title" className="meca-planning-title">
          Planificación
        </h1>
        <p className="meca-planning-subtitle">
          Supervisión de cola de operaciones y programación
        </p>
      </div>

      <div className="meca-planning-toolbar">
        {/* Plant Selector */}
        <div className="meca-planning-filter-group">
          <label
            htmlFor="planning-plant-select"
            className="meca-planning-filter-label"
          >
            Planta:
          </label>
          <div style={{ minWidth: '180px' }}>
            <MecaSelect
              id="planning-plant-select"
              testId="planning-plant-select"
              size="sm"
              value={selectedPlantId}
              onChange={onPlantChange}
              disabled={loading || plants.length <= 1}
              options={
                plants.length === 0
                  ? [{ value: '', label: 'Sin plantas' }]
                  : plants.map((p) => ({
                      value: p.id,
                      label: `${p.code} - ${p.name}`,
                    }))
              }
            />
          </div>
        </div>

        {/* Date Selector */}
        <div className="meca-planning-filter-group">
          <label
            htmlFor="planning-date-input"
            className="meca-planning-filter-label"
          >
            Fecha de Programación:
          </label>
          <MecaDatePicker
            id="planning-date-input"
            testId="planning-date-input"
            size="sm"
            value={selectedDate}
            onChange={onDateChange}
            disabled={loading}
            required
          />
        </div>

        {/* Shift Selector */}
        <div className="meca-planning-filter-group">
          <label
            htmlFor="planning-shift-select"
            className="meca-planning-filter-label"
          >
            Turno:
          </label>
          <div style={{ minWidth: '180px' }}>
            <MecaSelect
              id="planning-shift-select"
              testId="planning-shift-select"
              size="sm"
              value={selectedShiftId}
              onChange={onShiftChange}
              disabled={loading || shifts.length === 0}
              options={
                shifts.length === 0
                  ? [{ value: '', label: 'Sin turnos' }]
                  : shifts.map((s) => ({
                      value: s.id,
                      label: `${s.name} (${s.startTime.slice(0, 5)} - ${s.endTime.slice(0, 5)})`,
                    }))
              }
            />
          </div>
        </div>

        {/* Refresh Button */}
        <div className="meca-planning-refresh-wrap">
          <Button
            type="button"
            variant="secondary"
            size="md"
            data-testid="planning-refresh-button"
            onClick={onRefresh}
            disabled={loading}
            icon={
              <RefreshCw
                size={14}
                strokeWidth={1.75}
                style={{
                  animation: loading ? 'spin 1s linear infinite' : 'none',
                }}
                aria-hidden="true"
              />
            }
          >
            {loading ? 'Cargando...' : 'Actualizar'}
          </Button>
        </div>
      </div>
    </header>
  );
};
