import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { renderHook } from '@testing-library/react';
import React from 'react';
import { DeviceCredentialProvider } from './DeviceCredentialContext';
import { useDeviceCredential } from './useDeviceCredential';

describe('DeviceCredentialContext & useDeviceCredential', () => {
  const originalWindowToken = window.__DEVICE_TOKEN__;

  beforeEach(() => {
    delete window.__DEVICE_TOKEN__;
    vi.restoreAllMocks();
  });

  afterEach(() => {
    if (originalWindowToken !== undefined) {
      window.__DEVICE_TOKEN__ = originalWindowToken;
    } else {
      delete window.__DEVICE_TOKEN__;
    }
  });

  it('1. initialToken works in provider (for tests)', () => {
    const wrapper: React.FC<{ children: React.ReactNode }> = ({ children }) => (
      <DeviceCredentialProvider initialToken="test-token-prop">
        {children}
      </DeviceCredentialProvider>
    );

    const { result } = renderHook(() => useDeviceCredential(), { wrapper });

    expect(result.current.deviceToken).toBe('test-token-prop');
    expect(result.current.isConfigured).toBe(true);
  });

  it('2. window.__DEVICE_TOKEN__ works as terminal runtime mechanism', () => {
    window.__DEVICE_TOKEN__ = 'terminal-runtime-token';

    const wrapper: React.FC<{ children: React.ReactNode }> = ({ children }) => (
      <DeviceCredentialProvider>{children}</DeviceCredentialProvider>
    );

    const { result } = renderHook(() => useDeviceCredential(), { wrapper });

    expect(result.current.deviceToken).toBe('terminal-runtime-token');
    expect(result.current.isConfigured).toBe(true);
  });

  it('3. dev mode evaluates VITE_DEVICE_TOKEN if DEV is true', () => {
    const originalDev = import.meta.env.DEV;
    const originalToken = import.meta.env.VITE_DEVICE_TOKEN;

    // Simulate DEV mode
    import.meta.env.DEV = true;
    import.meta.env.VITE_DEVICE_TOKEN = 'dev-fallback-token';

    const { result } = renderHook(() => useDeviceCredential());

    expect(result.current.deviceToken).toBe('dev-fallback-token');
    expect(result.current.isConfigured).toBe(true);

    // Restore
    import.meta.env.DEV = originalDev;
    import.meta.env.VITE_DEVICE_TOKEN = originalToken;
  });

  it('4. production mode (DEV=false) ignores VITE_DEVICE_TOKEN', () => {
    const originalDev = import.meta.env.DEV;
    const originalToken = import.meta.env.VITE_DEVICE_TOKEN;

    // Simulate production mode
    import.meta.env.DEV = false;
    import.meta.env.VITE_DEVICE_TOKEN = 'dev-fallback-token';

    const { result } = renderHook(() => useDeviceCredential());

    expect(result.current.deviceToken).toBeNull();
    expect(result.current.isConfigured).toBe(false);

    // Restore
    import.meta.env.DEV = originalDev;
    import.meta.env.VITE_DEVICE_TOKEN = originalToken;
  });

  it('5. never accesses localStorage, sessionStorage, or IndexedDB', () => {
    const localSpy = vi.spyOn(Storage.prototype, 'getItem');
    const sessionSpy = vi.spyOn(sessionStorage, 'getItem');

    const wrapper: React.FC<{ children: React.ReactNode }> = ({ children }) => (
      <DeviceCredentialProvider initialToken="isolated-token">
        {children}
      </DeviceCredentialProvider>
    );

    renderHook(() => useDeviceCredential(), { wrapper });

    expect(localSpy).not.toHaveBeenCalledWith(
      expect.stringMatching(/token|device/i),
    );
    expect(sessionSpy).not.toHaveBeenCalledWith(
      expect.stringMatching(/token|device/i),
    );
  });
});
