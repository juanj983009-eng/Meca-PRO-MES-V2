import { createContext } from 'react';
import type { LoginCredentials, User, UserScope } from '../api/types';

export interface AuthContextType {
  loading: boolean;
  authenticated: boolean;
  user: User | null;
  roles: string[];
  permissions: string[];
  scopes: UserScope[];
  activeScope: UserScope | null;
  error: string | null;
  login: (credentials: LoginCredentials) => Promise<void>;
  logout: () => Promise<void>;
  refreshSession: () => Promise<void>;
  setActiveScope: (scope: UserScope | null) => void;
  hasPermission: (permissionCode: string) => boolean;
  hasAnyPermission: (permissionCodes: string[]) => boolean;
  hasAllPermissions: (permissionCodes: string[]) => boolean;
  hasRole: (roleCode: string) => boolean;
}

export const AuthContext = createContext<AuthContextType | undefined>(
  undefined,
);
