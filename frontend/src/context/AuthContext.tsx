import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { authApi } from '../api/auth';
import {
  ApiError,
  type LoginCredentials,
  type User,
  type UserScope,
} from '../api/types';
import { AuthContext, type AuthContextType } from './authContextDef';

export interface AuthProviderProps {
  children: React.ReactNode;
}

export const AuthProvider: React.FC<AuthProviderProps> = ({ children }) => {
  const [loading, setLoading] = useState<boolean>(true);
  const [authenticated, setAuthenticated] = useState<boolean>(false);
  const [user, setUser] = useState<User | null>(null);
  const [activeScope, setActiveScopeState] = useState<UserScope | null>(null);
  const [error, setError] = useState<string | null>(null);

  const applyUserSession = useCallback((userData: User | null) => {
    if (userData) {
      setUser(userData);
      setAuthenticated(true);
      setError(null);
      if (userData.scopes && userData.scopes.length === 1) {
        setActiveScopeState(userData.scopes[0]);
      } else if (!userData.scopes || userData.scopes.length === 0) {
        setActiveScopeState(null);
      } else {
        setActiveScopeState((prev) => {
          if (prev && userData.scopes.some((s) => s.id === prev.id)) {
            return prev;
          }
          return null;
        });
      }
    } else {
      setUser(null);
      setAuthenticated(false);
      setActiveScopeState(null);
    }
  }, []);

  const refreshSession = useCallback(async () => {
    try {
      try {
        await authApi.getCsrf();
      } catch {
        // Continue even if CSRF bootstrap fails
      }

      const response = await authApi.getMe();
      if (response && response.user) {
        applyUserSession(response.user);
      } else {
        applyUserSession(null);
      }
    } catch {
      applyUserSession(null);
    }
  }, [applyUserSession]);

  useEffect(() => {
    let isMounted = true;
    const init = async () => {
      try {
        try {
          await authApi.getCsrf();
        } catch {
          // Continue
        }

        const response = await authApi.getMe();
        if (isMounted && response && response.user) {
          applyUserSession(response.user);
        } else if (isMounted) {
          applyUserSession(null);
        }
      } catch {
        if (isMounted) {
          applyUserSession(null);
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };

    init();
    return () => {
      isMounted = false;
    };
  }, [applyUserSession]);

  const login = useCallback(
    async (credentials: LoginCredentials) => {
      setError(null);
      try {
        try {
          await authApi.getCsrf();
        } catch {
          // ignore
        }

        const response = await authApi.login(credentials);
        applyUserSession(response.user);
      } catch (err: unknown) {
        applyUserSession(null);
        const message =
          err instanceof ApiError
            ? err.detail || err.message
            : 'Error de autenticación';
        setError(message);
        throw err;
      }
    },
    [applyUserSession],
  );

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      applyUserSession(null);
      setError(null);
    }
  }, [applyUserSession]);

  const setActiveScope = useCallback(
    (scope: UserScope | null) => {
      if (scope === null) {
        setActiveScopeState(null);
        return;
      }
      // Guarantee that frontend only allows scopes authorized in user.scopes
      if (user?.scopes && user.scopes.some((s) => s.id === scope.id)) {
        setActiveScopeState(scope);
      }
    },
    [user],
  );

  const roles = useMemo(() => user?.roles ?? [], [user]);
  const permissions = useMemo(() => user?.permissions ?? [], [user]);
  const scopes = useMemo(() => user?.scopes ?? [], [user]);

  const hasPermission = useCallback(
    (permissionCode: string) => permissions.includes(permissionCode),
    [permissions],
  );

  const hasAnyPermission = useCallback(
    (permissionCodes: string[]) =>
      permissionCodes.some((code) => permissions.includes(code)),
    [permissions],
  );

  const hasAllPermissions = useCallback(
    (permissionCodes: string[]) =>
      permissionCodes.every((code) => permissions.includes(code)),
    [permissions],
  );

  const hasRole = useCallback(
    (roleCode: string) => roles.includes(roleCode),
    [roles],
  );

  const value = useMemo<AuthContextType>(
    () => ({
      loading,
      authenticated,
      user,
      roles,
      permissions,
      scopes,
      activeScope,
      error,
      login,
      logout,
      refreshSession,
      setActiveScope,
      hasPermission,
      hasAnyPermission,
      hasAllPermissions,
      hasRole,
    }),
    [
      loading,
      authenticated,
      user,
      roles,
      permissions,
      scopes,
      activeScope,
      error,
      login,
      logout,
      refreshSession,
      setActiveScope,
      hasPermission,
      hasAnyPermission,
      hasAllPermissions,
      hasRole,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};
