import { useContext } from 'react';
import { AuthContext, type AuthContextType } from './authContextDef';

export const useAuth = (): AuthContextType => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};

export const usePermissions = () => {
  const { permissions, hasPermission, hasAnyPermission, hasAllPermissions } =
    useAuth();
  return {
    permissions,
    hasPermission,
    hasAnyPermission,
    hasAllPermissions,
  };
};
