import React from 'react';
import { useAuth } from '../context/useAuth';
import { formatScopeLabel } from '../utils/scope';
import { MecaSelect } from './common/MecaSelect';

export const ScopeSelector: React.FC = () => {
  const { scopes, activeScope, setActiveScope } = useAuth();

  if (!scopes || scopes.length === 0) {
    return (
      <div data-testid="scope-selector-empty" className="scope-selector-empty">
        <span>Sin scopes asignados</span>
      </div>
    );
  }

  if (scopes.length === 1) {
    const singleScope = scopes[0];
    return (
      <div
        data-testid="scope-selector-single"
        className="scope-selector-single"
      >
        <span>Scope Activo: {formatScopeLabel(singleScope)}</span>
      </div>
    );
  }

  const handleChange = (selectedId: string) => {
    if (!selectedId) {
      setActiveScope(null);
      return;
    }
    const found = scopes.find((s) => s.id === selectedId);
    if (found) {
      setActiveScope(found);
    }
  };

  return (
    <div data-testid="scope-selector" className="scope-selector">
      <label htmlFor="active-scope-select">Scope Activo:</label>
      <MecaSelect
        id="active-scope-select"
        testId="active-scope-select"
        size="sm"
        value={activeScope?.id || ''}
        onChange={handleChange}
        options={[
          { value: '', label: '-- Seleccionar Scope --' },
          ...scopes.map((s) => ({
            value: s.id,
            label: formatScopeLabel(s),
          })),
        ]}
      />
    </div>
  );
};
