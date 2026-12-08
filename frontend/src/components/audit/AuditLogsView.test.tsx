import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { AuditLogsView } from './AuditLogsView';
import { adminApi, type AuditLogEntry } from '../../api/adminApi';
import * as useAuthModule from '../../context/useAuth';
import { ApiError } from '../../api/types';

const mockAuditLogs: AuditLogEntry[] = [
  {
    id: 'log-1',
    companyId: 'cmp-1',
    plantId: 'pl-02',
    actorUserId: 'u-1',
    actorUsername: 'admin.demo',
    action: 'MACHINE_TRANSFERRED',
    entityType: 'MACHINE',
    entityId: 'm-vf2',
    summary: 'Traslado de máquina VF2YT-01 de EST-CNC-015 a EST-HID-001',
    metadata: {
      assignmentId: 'asg-1',
      machineCode: 'VF2YT-01',
      sourceWorkstationCode: 'EST-CNC-015',
      targetWorkstationCode: 'EST-HID-001',
    },
    occurredAt: '2026-12-02T10:00:00Z',
  },
];

describe('AuditLogsView Component', () => {
  const setupAuthMock = (permissions: string[] = ['AUDITORIA_VER']) => {
    vi.spyOn(useAuthModule, 'useAuth').mockReturnValue({
      loading: false,
      authenticated: true,
      user: {
        id: 'u-1',
        username: 'admin.demo',
        workerName: 'Admin Demo',
        roles: ['ADMINISTRADOR'],
        permissions,
        scopes: [],
      },
      roles: ['ADMINISTRADOR'],
      permissions,
      scopes: [],
      activeScope: null,
      error: null,
      login: vi.fn(),
      logout: vi.fn(),
      refreshSession: vi.fn(),
      setActiveScope: vi.fn(),
      hasPermission: (perm) => permissions.includes(perm),
      hasAnyPermission: vi.fn(),
      hasAllPermissions: vi.fn(),
      hasRole: vi.fn(),
    });
  };

  beforeEach(() => {
    vi.restoreAllMocks();
    setupAuthMock(['AUDITORIA_VER']);
  });

  it('denies access without calling API when user lacks AUDITORIA_VER', () => {
    setupAuthMock(['MAQUINA_VER']);
    const spy = vi.spyOn(adminApi, 'getAuditLogs').mockResolvedValue([]);

    render(<AuditLogsView />);

    expect(screen.getByTestId('audit-access-denied')).toBeInTheDocument();
    expect(spy).not.toHaveBeenCalled();
  });

  it('renders recent audit events with bounded-limit disclaimer and no credentials/free-text reason', async () => {
    const spy = vi
      .spyOn(adminApi, 'getAuditLogs')
      .mockResolvedValueOnce(mockAuditLogs);

    const { container } = render(<AuditLogsView />);

    await waitFor(() => {
      expect(spy).toHaveBeenCalledWith({ limit: 100 });
      expect(screen.getByTestId('audit-logs-table')).toBeInTheDocument();
    });

    expect(screen.getByTestId('audit-limit-notice')).toHaveTextContent(
      /máximo.*recientes.*no.*historial completo/i,
    );
    expect(screen.getByText('MACHINE_TRANSFERRED')).toBeInTheDocument();
    expect(screen.getByText('admin.demo')).toBeInTheDocument();
    expect(
      screen.getByText(
        'Traslado de máquina VF2YT-01 de EST-CNC-015 a EST-HID-001',
      ),
    ).toBeInTheDocument();

    const html = container.innerHTML.toLowerCase();
    expect(html).not.toContain('password');
    expect(html).not.toContain('devicetoken');
  });

  it('applies filters and bounded limit when refreshing', async () => {
    const spy = vi
      .spyOn(adminApi, 'getAuditLogs')
      .mockResolvedValue(mockAuditLogs);

    render(<AuditLogsView />);

    await waitFor(() => {
      expect(spy).toHaveBeenCalledTimes(1);
    });

    fireEvent.change(screen.getByTestId('audit-filter-action'), {
      target: { value: 'USER_ROLES_UPDATED' },
    });
    fireEvent.change(screen.getByTestId('audit-filter-limit'), {
      target: { value: '50' },
    });
    fireEvent.click(screen.getByTestId('audit-apply-filters'));

    await waitFor(() => {
      expect(spy).toHaveBeenLastCalledWith({
        action: 'USER_ROLES_UPDATED',
        limit: 50,
      });
    });
  });

  it('renders safe ProblemDetail error on 403/401 from backend', async () => {
    vi.spyOn(adminApi, 'getAuditLogs').mockRejectedValueOnce(
      new ApiError('Forbidden', 403, {
        title: 'Forbidden',
        status: 403,
        detail: 'Access denied: missing permission AUDITORIA_VER',
        code: 'ACCESS_DENIED',
      }),
    );

    render(<AuditLogsView />);

    await waitFor(() => {
      expect(screen.getByTestId('error-state')).toHaveTextContent(
        'Access denied: missing permission AUDITORIA_VER',
      );
    });
  });

  it('clamps limit to MAX_LIMIT (200), shows empty state, and paginates locally within bounded set', async () => {
    const manyLogs: AuditLogEntry[] = Array.from({ length: 18 }, (_, idx) => ({
      ...mockAuditLogs[0],
      id: `log-${idx + 1}`,
      summary: `Evento de auditoría ${idx + 1}`,
    }));

    const spy = vi
      .spyOn(adminApi, 'getAuditLogs')
      .mockResolvedValueOnce(manyLogs)
      .mockResolvedValueOnce([]);

    render(<AuditLogsView />);

    await waitFor(() => {
      expect(screen.getByTestId('audit-summary')).toHaveTextContent(
        'Mostrando 1–15 de 18 eventos cargados',
      );
    });
    expect(screen.getByTestId('audit-pagination-info')).toHaveTextContent(
      /Navegación local sobre el conjunto acotado/i,
    );

    fireEvent.click(screen.getByTestId('audit-next-page'));
    expect(screen.getByTestId('audit-summary')).toHaveTextContent(
      'Mostrando 16–18 de 18 eventos cargados',
    );

    fireEvent.change(screen.getByTestId('audit-filter-limit'), {
      target: { value: '500' },
    });
    fireEvent.click(screen.getByTestId('audit-apply-filters'));

    await waitFor(() => {
      expect(spy).toHaveBeenLastCalledWith({ limit: 200 });
      expect(screen.getByTestId('audit-empty-state')).toHaveTextContent(
        'Sin eventos coincidentes',
      );
    });
  });

  it('displays translated and untranslated actions consistently and expands abbreviated entity IDs and metadata', async () => {
    const longEntityId = '12345678-abcd-efgh-ijkl-999988887777';
    const longMetaValue = 'ESTACION-MECANIZADO-PRINCIPAL-001';
    const logs: AuditLogEntry[] = [
      {
        ...mockAuditLogs[0],
        id: 'log-known',
        action: 'MACHINE_TRANSFERRED',
        entityId: longEntityId,
        metadata: {
          targetWorkstationCode: longMetaValue,
        },
      },
      {
        ...mockAuditLogs[0],
        id: 'log-unknown',
        action: 'CUSTOM_POLICY_EVENT',
        entityType: 'POLICY',
        entityId: 'pol-01',
        summary: 'Evento sin traducción predefinida',
        metadata: {},
      },
    ];

    vi.spyOn(adminApi, 'getAuditLogs').mockResolvedValueOnce(logs);

    render(<AuditLogsView />);

    await waitFor(() => {
      expect(screen.getByTestId('audit-row-log-known')).toBeInTheDocument();
    });

    // Translated action keeps Spanish label + technical code
    expect(screen.getByText('Traslado de máquina')).toBeInTheDocument();
    expect(screen.getByText('MACHINE_TRANSFERRED')).toBeInTheDocument();

    // Untranslated action keeps raw code without inventing translation
    expect(screen.getByText('CUSTOM_POLICY_EVENT')).toBeInTheDocument();
    expect(screen.getByText('Código de evento')).toBeInTheDocument();

    // Abbreviated entity ID expands to full value
    const entityToggle = screen.getByTestId('audit-entity-toggle-log-known');
    expect(entityToggle).toHaveTextContent('12345678…');
    fireEvent.click(entityToggle);
    expect(entityToggle).toHaveTextContent(longEntityId);

    // Long metadata value expands to full value
    expect(screen.queryByText(longMetaValue)).not.toBeInTheDocument();
    const metaToggle = screen.getByTestId(
      'audit-meta-toggle-log-known-targetWorkstationCode',
    );
    fireEvent.click(metaToggle);
    expect(screen.getByText(longMetaValue)).toBeInTheDocument();
  });

  it('sorts across full loaded dataset by real date, actor, action, summary, and entity with aria-sort and pagination', async () => {
    // 16 items so pagination (PAGE_SIZE = 15) is active
    const logs: AuditLogEntry[] = [
      {
        ...mockAuditLogs[0],
        id: 'log-mid',
        actorUsername: 'carlos.m',
        action: 'USER_STATUS_UPDATED',
        entityType: 'USER',
        summary: 'Beta resumen',
        occurredAt: '2026-12-05T12:00:00Z',
      },
      {
        ...mockAuditLogs[0],
        id: 'log-old',
        actorUsername: 'ana.b',
        action: 'MACHINE_TRANSFERRED',
        entityType: 'MACHINE',
        summary: 'Alfa resumen',
        occurredAt: '2026-12-02T09:00:00Z',
      },
      {
        ...mockAuditLogs[0],
        id: 'log-new',
        actorUsername: 'zoe.z',
        action: 'DEVICE_ASSIGNED',
        entityType: 'DEVICE',
        summary: 'Zeta resumen',
        occurredAt: '2026-12-10T08:00:00Z',
      },
      {
        ...mockAuditLogs[0],
        id: 'log-missing',
        actorUsername: '',
        action: 'DEVICE_REVOKED',
        entityType: '',
        summary: '',
        occurredAt: '',
      },
      ...Array.from({ length: 12 }, (_, idx) => ({
        ...mockAuditLogs[0],
        id: `log-filler-${idx + 1}`,
        actorUsername: `m.user${String(idx + 1).padStart(2, '0')}`,
        action: 'DEVICE_PROVISIONED',
        entityType: 'DEVICE',
        summary: `Resumen relleno ${idx + 1}`,
        occurredAt: `2026-12-04T0${idx % 9}:00:00Z`,
      })),
    ];

    vi.spyOn(adminApi, 'getAuditLogs').mockResolvedValueOnce(logs);

    render(<AuditLogsView />);

    await waitFor(() => {
      expect(screen.getByTestId('audit-logs-table')).toBeInTheDocument();
    });

    // Notice explicitly states sorting applies only to loaded events
    expect(screen.getByTestId('audit-limit-notice')).toHaveTextContent(
      /ordenación.*solo sobre los eventos cargados/i,
    );

    // Default sort: occurredAt desc -> log-new first, log-missing (invalid date) on page 2
    const dateBtn = screen.getByTestId('audit-sort-occurredAt');
    expect(dateBtn.closest('th')).toHaveAttribute('aria-sort', 'descending');
    expect(screen.getByText('Metadatos').closest('th')).not.toHaveAttribute(
      'aria-sort',
    );

    let rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-new');
    expect(
      screen.queryByTestId('audit-row-log-missing'),
    ).not.toBeInTheDocument();

    // Toggle occurredAt -> ascending -> log-old comes to page 1 (across full dataset)
    fireEvent.click(dateBtn);
    expect(dateBtn.closest('th')).toHaveAttribute('aria-sort', 'ascending');
    rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-old');

    // Page 2 preserves ascending sort and holds log-missing at the end
    fireEvent.click(screen.getByTestId('audit-next-page'));
    rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows).toHaveLength(1);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-missing');

    // Sort by Actor -> resets to page 1, ascending puts ana.b first; toggle desc puts zoe.z first
    const actorBtn = screen.getByTestId('audit-sort-actorUsername');
    fireEvent.click(actorBtn);
    expect(actorBtn.closest('th')).toHaveAttribute('aria-sort', 'ascending');
    rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-old');

    fireEvent.click(actorBtn);
    expect(actorBtn.closest('th')).toHaveAttribute('aria-sort', 'descending');
    rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-new');

    // Sort by Action (by presentation label) -> ascending puts 'Aprovisionamiento...' / 'Asignación...' before 'Traslado...'
    const actionBtn = screen.getByTestId('audit-sort-action');
    fireEvent.click(actionBtn);
    expect(actionBtn.closest('th')).toHaveAttribute('aria-sort', 'ascending');
    fireEvent.click(actionBtn);
    expect(actionBtn.closest('th')).toHaveAttribute('aria-sort', 'descending');
    rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-old'); // Traslado de máquina

    // Sort by Entity
    const entityBtn = screen.getByTestId('audit-sort-entityType');
    fireEvent.click(entityBtn);
    expect(entityBtn.closest('th')).toHaveAttribute('aria-sort', 'ascending');
    fireEvent.click(entityBtn);
    expect(entityBtn.closest('th')).toHaveAttribute('aria-sort', 'descending');
    rows = screen.getAllByTestId(/^audit-row-/);
    expect(rows[0]).toHaveAttribute('data-testid', 'audit-row-log-mid'); // USER
  });

  it('sanitiza Failed to fetch, oculta 0 eventos en error y reintenta con filtros vigentes', async () => {
    setupAuthMock(['AUDITORIA_VER']);
    const sampleLogs = [
      {
        id: 'log-1',
        companyId: 'cmp-1',
        plantId: 'pl-1',
        actorUserId: 'u-1',
        occurredAt: '2026-12-02T10:00:00Z',
        actorUsername: 'admin.demo',
        action: 'MACHINE_TRANSFERRED',
        entityType: 'MACHINE',
        entityId: 'm-1',
        summary: 'Traslado de máquina VF2YT-01',
        metadata: { machineCode: 'VF2YT-01' },
      },
    ];
    const getLogsSpy = vi
      .spyOn(adminApi, 'getAuditLogs')
      .mockResolvedValueOnce(sampleLogs)
      .mockRejectedValueOnce(new TypeError('Failed to fetch'))
      .mockResolvedValueOnce([]);

    render(<AuditLogsView />);

    await waitFor(() => {
      expect(screen.getByTestId('audit-logs-table')).toBeInTheDocument();
    });

    // Aplicar filtro que falla con error de red
    fireEvent.change(screen.getByTestId('audit-filter-action'), {
      target: { value: 'MACHINE_TRANSFERRED' },
    });
    fireEvent.change(screen.getByTestId('audit-filter-entity-type'), {
      target: { value: 'MACHINE' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Aplicar Filtros/i }));

    const errorBanner = await screen.findByTestId('error-state');
    expect(errorBanner).toHaveTextContent(
      'No se pudieron cargar los eventos de auditoría',
    );
    expect(errorBanner).toHaveTextContent(
      'No se pudo conectar con el servidor',
    );
    expect(screen.queryByText(/Failed to fetch/i)).not.toBeInTheDocument();
    expect(screen.getByTestId('audit-summary')).toHaveTextContent(
      'sin actualizar',
    );

    // Reintentar debe conservar los filtros vigentes y resolver a 0 resultados reales
    fireEvent.click(screen.getByTestId('audit-retry-btn'));

    await waitFor(() => {
      expect(getLogsSpy).toHaveBeenLastCalledWith({
        limit: 100,
        action: 'MACHINE_TRANSFERRED',
        entityType: 'MACHINE',
      });
      expect(screen.getByTestId('audit-empty-state')).toBeInTheDocument();
    });
    expect(screen.getByTestId('audit-summary')).toHaveTextContent('0 eventos');
    expect(screen.queryByTestId('error-state')).not.toBeInTheDocument();
  });

  it('muestra Consulta no disponible en lugar de 0 eventos cuando falla la carga inicial', async () => {
    setupAuthMock(['AUDITORIA_VER']);
    vi.spyOn(adminApi, 'getAuditLogs').mockRejectedValueOnce(
      new TypeError('Failed to fetch'),
    );

    render(<AuditLogsView />);

    expect(await screen.findByTestId('error-state')).toBeInTheDocument();
    expect(screen.getByTestId('audit-summary')).toHaveTextContent(
      'Consulta no disponible',
    );
    expect(screen.queryByText('0 eventos')).not.toBeInTheDocument();
    expect(screen.queryByTestId('audit-empty-state')).not.toBeInTheDocument();
  });
});
