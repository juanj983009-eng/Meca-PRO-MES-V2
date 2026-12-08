import { useContext } from 'react';
import {
  DeviceCredentialContext,
  type DeviceCredentialContextType,
} from './deviceCredentialContextDef';

export function useDeviceCredential(): DeviceCredentialContextType {
  const context = useContext(DeviceCredentialContext);
  if (!context) {
    const windowToken =
      typeof window !== 'undefined' ? window.__DEVICE_TOKEN__ : undefined;
    const isDev =
      typeof import.meta !== 'undefined' &&
      import.meta.env &&
      Boolean(import.meta.env.DEV);
    const envToken = isDev ? import.meta.env.VITE_DEVICE_TOKEN : undefined;
    const resolved =
      (windowToken && windowToken.trim().length > 0
        ? windowToken.trim()
        : null) ||
      (envToken && typeof envToken === 'string' && envToken.trim().length > 0
        ? envToken.trim()
        : null);

    return {
      deviceToken: resolved,
      isConfigured: Boolean(resolved && resolved.length > 0),
    };
  }
  return context;
}
