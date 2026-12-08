import React, { useCallback, useEffect, useId, useRef, useState } from 'react';
import { Check, Copy, ShieldAlert, X } from 'lucide-react';

export interface DeviceTokenModalProps {
  isOpen: boolean;
  deviceCode: string;
  token: string | null;
  onClose: () => void;
}

export const DeviceTokenModal: React.FC<DeviceTokenModalProps> = ({
  isOpen,
  deviceCode,
  token,
  onClose,
}) => {
  const titleId = useId();
  const closeIconRef = useRef<HTMLButtonElement | null>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);
  const [copied, setCopied] = useState(false);

  const handleClose = useCallback(() => {
    setCopied(false);
    const opener = previousFocusRef.current;
    previousFocusRef.current = null;
    onClose();
    if (opener && typeof opener.focus === 'function') {
      window.setTimeout(() => {
        opener.focus();
      }, 0);
    }
  }, [onClose]);

  useEffect(() => {
    if (!isOpen || !token) return;

    previousFocusRef.current = document.activeElement as HTMLElement | null;
    closeIconRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        handleClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, token, handleClose]);

  const handleCopy = async () => {
    if (!token || !navigator.clipboard?.writeText) return;
    try {
      await navigator.clipboard.writeText(token);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  };

  if (!isOpen || !token) return null;

  return (
    <div
      className="meca-tmm-backdrop"
      data-testid="modal-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        className="meca-dtm-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        data-testid="modal-content"
      >
        <div
          data-testid="device-token-display"
          style={{
            display: 'flex',
            flexDirection: 'column',
            flex: '1 1 auto',
            minHeight: 0,
          }}
        >
          <header className="meca-tmm-header">
            <div className="meca-tmm-header-main">
              <div className="meca-tmm-title-row">
                <span className="meca-tmm-title-dot" aria-hidden="true" />
                <h2 id={titleId} className="meca-tmm-title">
                  Token aprovisionado
                </h2>
              </div>
              <div className="meca-tmm-machine-bar">
                <span className="meca-tmm-machine-code">{deviceCode}</span>
                <span className="meca-tmm-machine-name">
                  Credencial de acceso único para la terminal
                </span>
              </div>
            </div>

            <button
              ref={closeIconRef}
              type="button"
              className="meca-tmm-close-icon"
              onClick={handleClose}
              aria-label="Cerrar token aprovisionado"
              data-testid="modal-close-button"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </header>

          <div className="meca-tmm-body">
            <div className="meca-dtm-warning" role="alert">
              <ShieldAlert
                size={18}
                className="meca-dtm-warning-icon"
                aria-hidden="true"
              />
              <div>
                <strong>Atención de seguridad:</strong> este token se muestra
                únicamente una vez y no se volverá a exhibir ni se almacena en
                claro. Cópialo y guárdalo en un medio seguro antes de cerrar
                esta ventana.
              </div>
            </div>

            <div className="meca-dtm-token-section">
              <div className="meca-dtm-token-head">
                <label
                  htmlFor="raw-device-token-field"
                  className="meca-dtm-token-label"
                >
                  Token secreto de dispositivo (X-Device-Token)
                </label>

                {typeof navigator !== 'undefined' &&
                  Boolean(navigator.clipboard?.writeText) && (
                    <button
                      type="button"
                      className={`meca-dtm-copy-btn${copied ? ' meca-dtm-copy-btn--copied' : ''}`}
                      onClick={() => void handleCopy()}
                      data-testid="copy-token-button"
                    >
                      {copied ? (
                        <>
                          <Check size={14} aria-hidden="true" />
                          <span>Copiado al portapapeles</span>
                        </>
                      ) : (
                        <>
                          <Copy size={14} aria-hidden="true" />
                          <span>Copiar token</span>
                        </>
                      )}
                    </button>
                  )}
              </div>

              <div
                id="raw-device-token-field"
                className="meca-dtm-token-box"
                data-testid="raw-device-token-value"
              >
                {token}
              </div>
            </div>
          </div>

          <footer className="meca-tmm-footer">
            <span className="meca-tmm-footer-hint">
              Al cerrar, el token se elimina de la vista actual.
            </span>
            <div className="meca-tmm-footer-actions">
              <button
                type="button"
                onClick={handleClose}
                data-testid="close-token-modal-button"
                className="meca-tmm-btn-confirm"
              >
                Entendido, he guardado el token
              </button>
            </div>
          </footer>
        </div>
      </div>
    </div>
  );
};
