import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { DeviceModeView } from './DeviceModeView';
import { deviceContextApi } from '../../api/deviceContext';
import { ApiError, type DeviceContextResponse } from '../../api/types';

const mockContextWithMachine: DeviceContextResponse = {
  configured: true,
  device: {
    id: 'd-17',
    code: 'TAB-017',
    name: 'Tablet Taller Torneado',
    deviceType: 'TABLET',
    status: 'PROVISIONED',
  },
  workstation: {
    id: 'ws-14',
    code: 'EST-CNC-014',
    name: 'Estación Torno CNC 5 Ejes',
  },
  area: {
    id: 'ar-1',
    code: 'ARE-MEC-01',
    name: 'Mecanizado Pesado',
    areaType: 'MECANIZADO',
  },
  plant: {
    id: 'pl-2',
    code: 'PL-02',
    name: 'Planta 2',
  },
  currentMachine: {
    id: 'm-1',
    code: 'VF2YT-01',
    name: 'Centro Haas VF-2YT',
    status: 'EN_PRODUCCION',
  },
};

const mockContextWithoutMachine: DeviceContextResponse = {
  configured: true,
  device: {
    id: 'd-18',
    code: 'TAB-018',
    name: 'Tablet Banco Ensamble',
    deviceType: 'TABLET',
    status: 'PROVISIONED',
  },
  workstation: {
    id: 'ws-99',
    code: 'EST-ENS-001',
    name: 'Puesto Ensamble Manual',
  },
  area: {
    id: 'ar-2',
    code: 'ARE-ENS-01',
    name: 'Ensamble',
    areaType: 'ENSAMBLE',
  },
  plant: {
    id: 'pl-4',
    code: 'PL-04',
    name: 'Planta 4',
  },
  currentMachine: null, // No machine assigned to workstation
};

const mockUnconfiguredContext: DeviceContextResponse = {
  configured: false,
  device: {
    id: 'd-44',
    code: 'TAB-044',
    name: 'Tablet Reserva',
    deviceType: 'TABLET',
    status: 'UNPROVISIONED',
  },
  message:
    'Dispositivo no asignado a ninguna estación de trabajo. Solicite configuración a un administrador.',
};

describe('DeviceModeView Component', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('renders resolved context with complete hierarchy and current machine when machine is assigned', async () => {
    vi.spyOn(deviceContextApi, 'getDeviceContext').mockResolvedValue(
      mockContextWithMachine,
    );

    render(<DeviceModeView />);

    const input = screen.getByTestId('device-token-input');
    const submitBtn = screen.getByTestId('query-device-context-button');

    fireEvent.change(input, { target: { value: 'demo_token_tab017' } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByTestId('device-hierarchy-card')).toBeInTheDocument();
    });

    // Check complete hierarchy
    expect(screen.getByTestId('resolved-device-code')).toHaveTextContent(
      'TAB-017',
    );
    expect(screen.getByTestId('resolved-workstation-code')).toHaveTextContent(
      'EST-CNC-014',
    );
    expect(screen.getByTestId('resolved-area-code')).toHaveTextContent(
      'ARE-MEC-01',
    );
    expect(screen.getByTestId('resolved-plant-code')).toHaveTextContent(
      'PL-02',
    );

    // Check machine
    expect(screen.getByTestId('resolved-machine-code')).toHaveTextContent(
      'VF2YT-01',
    );
    expect(screen.getByText('Centro Haas VF-2YT')).toBeInTheDocument();
  });

  it('renders configured station clearly indicating NO machine is currently assigned', async () => {
    vi.spyOn(deviceContextApi, 'getDeviceContext').mockResolvedValue(
      mockContextWithoutMachine,
    );

    render(<DeviceModeView />);

    const input = screen.getByTestId('device-token-input');
    const submitBtn = screen.getByTestId('query-device-context-button');

    fireEvent.change(input, { target: { value: 'demo_token_tab018' } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByTestId('device-hierarchy-card')).toBeInTheDocument();
    });

    expect(screen.getByTestId('resolved-workstation-code')).toHaveTextContent(
      'EST-ENS-001',
    );
    expect(
      screen.getByTestId('no-machine-assigned-banner'),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        'Estación configurada — sin máquina asignada actualmente',
      ),
    ).toBeInTheDocument();
  });

  it('displays specific unconfigured banner when device is not assigned to a workstation', async () => {
    vi.spyOn(deviceContextApi, 'getDeviceContext').mockResolvedValue(
      mockUnconfiguredContext,
    );

    render(<DeviceModeView />);

    const input = screen.getByTestId('device-token-input');
    const submitBtn = screen.getByTestId('query-device-context-button');

    fireEvent.change(input, { target: { value: 'demo_token_tab044' } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(
        screen.getByTestId('device-unconfigured-banner'),
      ).toBeInTheDocument();
    });
    expect(screen.getByText('Dispositivo No Configurado')).toBeInTheDocument();
    expect(
      screen.getByText(
        /Dispositivo no asignado a ninguna estación de trabajo/i,
      ),
    ).toBeInTheDocument();
  });

  it('displays error state when token is invalid or returns 401 UNAUTHENTICATED', async () => {
    vi.spyOn(deviceContextApi, 'getDeviceContext').mockRejectedValue(
      new ApiError('Unauthenticated', 401, {
        title: 'Unauthorized',
        status: 401,
        detail: 'Token de dispositivo no válido o revocado',
        code: 'UNAUTHENTICATED',
      }),
    );

    render(<DeviceModeView />);

    const input = screen.getByTestId('device-token-input');
    const submitBtn = screen.getByTestId('query-device-context-button');

    fireEvent.change(input, { target: { value: 'invalid_token_123' } });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByTestId('error-state')).toBeInTheDocument();
    });
    expect(
      screen.getByText('Token de dispositivo no válido o revocado'),
    ).toBeInTheDocument();
  });

  it('CRITICAL SECURITY INVARIANT: UI does NOT contain free selectors for device, workstation, or machine in device mode', () => {
    render(<DeviceModeView />);

    // Query all select elements in this view
    const selects = screen.queryAllByRole('combobox');
    expect(selects).toHaveLength(0); // Absolutely zero dropdown selects in device mode
  });

  it('masks device token by default, allows toggling visibility, and clarifies token vs device code', () => {
    render(<DeviceModeView />);

    const input = screen.getByTestId('device-token-input');
    expect(input).toHaveAttribute('type', 'password');
    expect(input).toHaveAttribute('autocomplete', 'off');
    expect(
      screen.getByText(/no el código de dispositivo como TAB-017/i),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Mostrar token' }));
    expect(input).toHaveAttribute('type', 'text');

    fireEvent.click(screen.getByRole('button', { name: 'Ocultar token' }));
    expect(input).toHaveAttribute('type', 'password');
  });
});
