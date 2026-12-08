import React, { useState } from 'react';
import { ArrowRight, Factory, LockKeyhole, UserRound } from 'lucide-react';
import { useAuth } from '../context/useAuth';

export const LoginForm: React.FC = () => {
  const { login, error } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!username.trim() || !password) {
      return;
    }

    setSubmitting(true);
    const submittedPassword = password;
    // Clear password from local state immediately
    setPassword('');

    try {
      await login({ username: username.trim(), password: submittedPassword });
    } catch {
      // Error is set in AuthContext and rendered below
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="meca-login-wrapper">
      <div className="meca-login-brand">
        <span className="meca-login-brand-icon" aria-hidden="true">
          <Factory size={21} />
        </span>
        <div>
          <h1 className="meca-login-brand-title">
            Meca-PRO <span>MES V2</span>
          </h1>
          <p className="meca-login-brand-subtitle">
            SISTEMA DE EJECUCIÓN DE MANUFACTURA
          </p>
        </div>
      </div>

      <div data-testid="login-container" className="meca-login-card">
        <p className="meca-login-eyebrow">
          <span /> ACCESO A LA PLATAFORMA
        </p>
        <h2 className="meca-login-title">
          Iniciar sesión <span className="sr-only">— MES</span>
        </h2>
        <p className="meca-login-intro">
          Ingresa tus credenciales para acceder a tu espacio de trabajo.
        </p>

        {error && (
          <div
            role="alert"
            data-testid="login-error"
            className="meca-login-error"
          >
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} data-testid="login-form">
          <div className="meca-login-field">
            <label htmlFor="username" className="meca-login-label">
              Usuario
            </label>
            <div className="meca-login-input-wrap">
              <UserRound size={17} aria-hidden="true" />
              <input
                id="username"
                name="username"
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                disabled={submitting}
                required
                autoComplete="username"
                className="meca-login-input"
              />
            </div>
          </div>

          <div className="meca-login-field">
            <label htmlFor="password" className="meca-login-label">
              Contraseña
            </label>
            <div className="meca-login-input-wrap">
              <LockKeyhole size={17} aria-hidden="true" />
              <input
                id="password"
                name="password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                disabled={submitting}
                required
                autoComplete="current-password"
                className="meca-login-input"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting || !username.trim()}
            data-testid="login-submit"
            className="meca-login-submit"
          >
            <span>{submitting ? 'Iniciando sesión...' : 'Entrar'}</span>
            <ArrowRight size={17} aria-hidden="true" />
          </button>
        </form>
        <div className="meca-login-footer">
          <LockKeyhole size={13} aria-hidden="true" /> Acceso seguro · Meca-PRO
          MES
        </div>
      </div>
    </div>
  );
};
