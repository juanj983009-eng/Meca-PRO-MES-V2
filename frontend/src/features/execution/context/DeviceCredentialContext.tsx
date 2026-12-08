import React, { useMemo } from 'react';
import {
  DeviceCredentialContext,
  type DeviceCredentialContextType,
} from './deviceCredentialContextDef';

export type { DeviceCredentialContextType };

export interface DeviceCredentialProviderProps {
  initialToken?: string | null;
  children: React.ReactNode;
}

export const DeviceCredentialProvider: React.FC<
  DeviceCredentialProviderProps
> = ({ initialToken, children }) => {
  const token = useMemo(() => {
    if (initialToken !== undefined) {
      return initialToken && initialToken.trim().length > 0
        ? initialToken.trim()
        : null;
    }
    if (
      typeof window !== 'undefined' &&
      window.__DEVICE_TOKEN__ &&
      window.__DEVICE_TOKEN__.trim().length > 0
    ) {
      return window.__DEVICE_TOKEN__.trim();
    }
    const isDev =
      typeof import.meta !== 'undefined' &&
      import.meta.env &&
      Boolean(import.meta.env.DEV);
    const envToken = isDev ? import.meta.env.VITE_DEVICE_TOKEN : undefined;
    if (
      envToken &&
      typeof envToken === 'string' &&
      envToken.trim().length > 0
    ) {
      return envToken.trim();
    }
    return null;
  }, [initialToken]);

  const value = useMemo<DeviceCredentialContextType>(
    () => ({
      deviceToken: token,
      isConfigured: Boolean(token && token.length > 0),
    }),
    [token],
  );

  return (
    <DeviceCredentialContext.Provider value={value}>
      {children}
    </DeviceCredentialContext.Provider>
  );
};
