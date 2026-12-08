import { createContext } from 'react';

export interface DeviceCredentialContextType {
  deviceToken: string | null;
  isConfigured: boolean;
}

export const DeviceCredentialContext = createContext<
  DeviceCredentialContextType | undefined
>(undefined);

declare global {
  interface Window {
    __DEVICE_TOKEN__?: string;
  }
}
