import React from 'react';
import { Tablet, ShieldAlert } from 'lucide-react';

export const UnconfiguredTerminalState: React.FC<{ message?: string }> = ({
  message,
}) => (
  <div
    data-testid="terminal-unconfigured-state"
    className="meca-terminal-state meca-terminal-state--warning"
  >
    <div className="meca-terminal-icon-wrap meca-terminal-icon-wrap--warning">
      <Tablet size={24} aria-hidden="true" />
    </div>
    <h2 className="meca-terminal-title">Terminal no configurada</h2>
    <p className="meca-terminal-message">
      {message ||
        'Este dispositivo no tiene una credencial de terminal válida o no está asignado a un puesto de trabajo.'}
    </p>
    <div className="meca-terminal-notice">
      <strong>Aviso Administrativo:</strong> Solicite a un administrador o
      supervisor la vinculación de esta tablet a una estación física desde el
      módulo de Recursos.
    </div>
  </div>
);

export const OperatorAccessDeniedState: React.FC = () => (
  <div
    data-testid="operator-access-denied-state"
    role="alert"
    className="meca-terminal-state meca-terminal-state--danger"
  >
    <div className="meca-terminal-icon-wrap meca-terminal-icon-wrap--danger">
      <ShieldAlert size={24} aria-hidden="true" />
    </div>
    <h2 className="meca-terminal-title">Acceso Denegado</h2>
    <p className="meca-terminal-message" style={{ margin: 0 }}>
      No cuentas con el permiso <code>EJECUCION_VER</code> requerido para
      acceder al puesto de trabajo del operario.
    </p>
  </div>
);
