import React from 'react';
import { useAuth } from '../context/useAuth';
import { ScopeSelector } from './ScopeSelector';
import { Factory, LogOut } from 'lucide-react';
import '@fontsource/manrope/400.css';
import '@fontsource/manrope/500.css';
import '@fontsource/manrope/600.css';
import '@fontsource/manrope/700.css';

export const Navbar: React.FC<React.PropsWithChildren> = ({ children }) => {
  const { user, authenticated, logout } = useAuth();

  if (!authenticated || !user) {
    return null;
  }

  const displayName = user.workerName || user.username;
  const initials = displayName
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('');

  return (
    <header data-testid="navbar" className="meca-app-header">
      <div className="meca-header-topline">
        <div className="meca-header-brand">
          <span className="meca-header-mark" aria-hidden="true">
            <Factory size={20} strokeWidth={1.8} />
          </span>
          <div>
            <div className="meca-header-title">
              Meca<span>-PRO</span>
            </div>
            <div className="meca-header-subtitle">MES · OPERACIONES</div>
          </div>
        </div>

        <div className="meca-header-context">
          <ScopeSelector />
        </div>

        <div className="meca-header-user">
          <div className="meca-header-avatar" aria-hidden="true">
            {initials}
          </div>
          <div className="meca-header-user-info">
            <div className="meca-header-user-name">{displayName}</div>
            <div className="meca-header-user-role">{user.roles.join(', ')}</div>
          </div>
          <button
            type="button"
            onClick={() => void logout()}
            data-testid="logout-button"
            className="meca-header-logout"
            title="Cerrar sesión"
            aria-label="Cerrar sesión"
          >
            <LogOut size={15} strokeWidth={1.75} aria-hidden="true" />
          </button>
        </div>
      </div>
      {children}
    </header>
  );
};
