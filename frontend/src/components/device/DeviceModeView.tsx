import React, { useState } from 'react';
import { CheckCircle2, Cpu, Eye, EyeOff, KeyRound, Search } from 'lucide-react';
import { deviceContextApi } from '../../api/deviceContext';
import type { DeviceContextResponse } from '../../api/types';
import '../../styles/device.css';

export const DeviceModeView: React.FC = () => {
  const [tokenInput, setTokenInput] = useState<string>('');
  const [showToken, setShowToken] = useState<boolean>(false);
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [context, setContext] = useState<DeviceContextResponse | null>(null);
  const [hasQueried, setHasQueried] = useState<boolean>(false);

  const handleQueryContext = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    if (!tokenInput.trim()) {
      setError(
        'Por favor ingrese un token de dispositivo para resolver el contexto.',
      );
      return;
    }

    setLoading(true);
    setError(null);
    try {
      const res = await deviceContextApi.getDeviceContext(tokenInput.trim());
      setContext(res);
      setHasQueried(true);
    } catch (err: unknown) {
      setContext(null);
      setHasQueried(true);
      setError(
        err instanceof Error
          ? err.message
          : 'Token de dispositivo inválido, revocado o no autorizado.',
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="meca-device-workspace" data-testid="device-mode-view">
      <header className="meca-device-header">
        <span className="meca-device-eyebrow">
          <span className="meca-device-eyebrow-dot" aria-hidden="true" />
          <span>Terminal de Taller y Contexto</span>
        </span>
        <h1 className="meca-device-title">
          Modo Dispositivo / Terminal de Taller
        </h1>
        <p className="meca-device-subtitle">
          Consulta técnica del contexto físico y operacional asignado al
          terminal en el servidor
        </p>
      </header>

      {/* Token resolution bar */}
      <div className="meca-device-token-card">
        <form
          onSubmit={handleQueryContext}
          data-testid="device-token-form"
          className="meca-device-token-form"
        >
          <div className="meca-device-input-group">
            <label htmlFor="device-token-input" className="meca-device-label">
              <KeyRound size={14} aria-hidden="true" />
              <span>Token de Terminal / Tablet (X-Device-Token)</span>
            </label>
            <div className="meca-device-input-wrap">
              <input
                id="device-token-input"
                data-testid="device-token-input"
                type={showToken ? 'text' : 'password'}
                autoComplete="off"
                spellCheck={false}
                value={tokenInput}
                onChange={(e) => setTokenInput(e.target.value)}
                placeholder="Pegue el token secreto emitido al aprovisionar"
                aria-describedby="device-token-hint"
                disabled={loading}
                className="meca-device-input"
              />
              <button
                type="button"
                className="meca-device-toggle-vis"
                onClick={() => setShowToken((prev) => !prev)}
                aria-label={showToken ? 'Ocultar token' : 'Mostrar token'}
                title={showToken ? 'Ocultar token' : 'Mostrar token'}
              >
                {showToken ? (
                  <EyeOff size={16} aria-hidden="true" />
                ) : (
                  <Eye size={16} aria-hidden="true" />
                )}
              </button>
            </div>
          </div>

          <button
            type="submit"
            disabled={loading || !tokenInput.trim()}
            data-testid="query-device-context-button"
            className="meca-device-btn-query"
          >
            <Search size={15} aria-hidden="true" />
            <span>{loading ? 'Resolviendo...' : 'Consultar Contexto'}</span>
          </button>
        </form>

        <p id="device-token-hint" className="meca-device-hint">
          Ingrese la credencial secreta generada al aprovisionar la terminal (no
          el código de dispositivo como TAB-017). Esta consulta únicamente
          verifica el contexto en el servidor.
        </p>
      </div>

      {loading && (
        <div
          className="meca-device-loading-box"
          role="status"
          aria-live="polite"
        >
          Resolviendo contexto operacional del terminal...
        </div>
      )}

      {error && (
        <div
          className="meca-device-error-box"
          data-testid="error-state"
          role="alert"
        >
          <h3 className="meca-device-error-title">
            Fallo de Autenticación de Dispositivo
          </h3>
          <p className="meca-device-error-msg">{error}</p>
        </div>
      )}

      {!loading && !error && hasQueried && context && (
        <div
          data-testid="device-context-result"
          className="meca-device-result-wrap"
        >
          {/* Unconfigured device status */}
          {!context.configured && (
            <div
              data-testid="device-unconfigured-banner"
              className="meca-device-unconfigured-banner"
            >
              <h3 className="meca-device-unconfigured-title">
                Dispositivo No Configurado
              </h3>
              <p className="meca-device-unconfigured-desc">
                {context.message ||
                  'Dispositivo no asignado a ninguna estación de trabajo. Solicite configuración a un administrador.'}
              </p>
              {context.device && (
                <div className="meca-device-unconfigured-meta">
                  Terminal identificada:{' '}
                  <span className="meca-tech-code">{context.device.code}</span>{' '}
                  ({context.device.name}) — Estado: {context.device.status}
                </div>
              )}
            </div>
          )}

          {/* Configured device hierarchy */}
          {context.configured && context.device && context.workstation && (
            <div className="meca-device-result-wrap">
              <div
                data-testid="device-hierarchy-card"
                className="meca-device-hierarchy-card"
              >
                <div className="meca-device-card-header">
                  <h3 className="meca-device-card-title">
                    Contexto Físico Operacional
                  </h3>
                  <span className="meca-device-pill meca-device-pill--ok">
                    <CheckCircle2 size={12} aria-hidden="true" />
                    <span>Configurado</span>
                  </span>
                </div>

                <div className="meca-device-hierarchy-grid">
                  <div className="meca-device-node">
                    <div className="meca-device-node-label">DISPOSITIVO</div>
                    <div
                      className="meca-device-node-code"
                      data-testid="resolved-device-code"
                    >
                      {context.device.code}
                    </div>
                    <div className="meca-device-node-name">
                      {context.device.name}
                    </div>
                  </div>

                  <div className="meca-device-node">
                    <div className="meca-device-node-label">
                      ESTACIÓN DE TRABAJO
                    </div>
                    <div
                      className="meca-device-node-code"
                      data-testid="resolved-workstation-code"
                    >
                      {context.workstation.code}
                    </div>
                    <div className="meca-device-node-name">
                      {context.workstation.name}
                    </div>
                  </div>

                  {context.area && (
                    <div className="meca-device-node">
                      <div className="meca-device-node-label">ÁREA</div>
                      <div
                        className="meca-device-node-code"
                        data-testid="resolved-area-code"
                      >
                        {context.area.code}
                      </div>
                      <div className="meca-device-node-name">
                        {context.area.name}
                      </div>
                    </div>
                  )}

                  {context.plant && (
                    <div className="meca-device-node">
                      <div className="meca-device-node-label">PLANTA</div>
                      <div
                        className="meca-device-node-code"
                        data-testid="resolved-plant-code"
                      >
                        {context.plant.code}
                      </div>
                      <div className="meca-device-node-name">
                        {context.plant.name}
                      </div>
                    </div>
                  )}
                </div>
              </div>

              {/* Machine Assignment Card */}
              <div
                data-testid="device-machine-card"
                className="meca-device-machine-card"
              >
                <div className="meca-device-card-header">
                  <h3 className="meca-device-card-title">
                    Máquina Asignada en Estación
                  </h3>
                </div>

                {context.currentMachine ? (
                  <div
                    data-testid="resolved-machine-details"
                    className="meca-device-machine-details"
                  >
                    <div>
                      <div
                        className="meca-device-machine-code"
                        data-testid="resolved-machine-code"
                      >
                        {context.currentMachine.code}
                      </div>
                      <div className="meca-device-machine-name">
                        {context.currentMachine.name}
                      </div>
                    </div>
                    <span className="meca-device-pill meca-device-pill--info">
                      <Cpu size={12} aria-hidden="true" />
                      <span>{context.currentMachine.status}</span>
                    </span>
                  </div>
                ) : (
                  <div
                    data-testid="no-machine-assigned-banner"
                    className="meca-device-no-machine"
                  >
                    <strong>
                      Estación configurada — sin máquina asignada actualmente
                    </strong>
                    <p>
                      Este puesto operacional físico no tiene ninguna maquinaria
                      asignada en este momento.
                    </p>
                  </div>
                )}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
