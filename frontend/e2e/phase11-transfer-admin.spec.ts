import {
  test,
  expect,
  type Page,
  type APIRequestContext,
} from '@playwright/test';

const ADMIN_USER = 'admin.demo';
const MNT_LEAD_USER = 'marcos.mantenimiento';
const SUPERVISOR_PL2_USER = 'supervisor.planta2';
const PASSWORD = 'DemoTestSecret123!';

async function loginUser(page: Page, username: string) {
  await page.context().clearCookies();
  await page.goto('/');
  await page.waitForSelector('form[data-testid="login-form"]', {
    timeout: 15000,
  });
  await page.fill('input#username', username);
  await page.fill('input#password', PASSWORD);
  await page.click('button[data-testid="login-submit"]');
  await page.waitForSelector('nav[data-testid="main-navigation"]', {
    timeout: 15000,
  });
}

async function getCsrfHeader(request: APIRequestContext): Promise<{
  headerName: string;
  token: string;
}> {
  const res = await request.get('/api/v1/auth/csrf');
  expect(res.ok()).toBeTruthy();
  return (await res.json()) as { headerName: string; token: string };
}

async function apiLogin(
  request: APIRequestContext,
  username: string,
): Promise<{ user: { id: string; username: string } }> {
  const csrf = await getCsrfHeader(request);
  const res = await request.post('/api/v1/auth/login', {
    headers: { [csrf.headerName]: csrf.token },
    data: { username, password: PASSWORD },
  });
  expect(res.ok()).toBeTruthy();
  return (await res.json()) as { user: { id: string; username: string } };
}

async function selectWorkstationByCode(
  page: Page,
  code: string,
): Promise<string> {
  const wsSelect = page.getByTestId('target-workstation-select');
  await expect(wsSelect).toBeEnabled({ timeout: 10000 });
  const targetOption = wsSelect.locator('option', { hasText: code }).first();
  await expect(targetOption).toBeAttached({ timeout: 10000 });
  const matchedVal = (await targetOption.getAttribute('value')) ?? '';
  expect(matchedVal).toBeTruthy();
  await wsSelect.selectOption(matchedVal);
  return matchedVal;
}

test.describe('Meca-PRO MES — Phase 11 Machine Transfer & Admin Real Browser E2E', () => {
  test('01. Machine transfer with impact preview, confirmation, history, and Device/Schedule permanence', async ({
    page,
  }) => {
    await loginUser(page, ADMIN_USER);
    await page.click('button[data-testid="nav-resources"]');
    await page.waitForSelector('table[data-testid="machines-table"]', {
      timeout: 15000,
    });

    // ST20-01 starts in EST-CNC-014 (with TAB-017 and OP-10 schedule)
    await expect(page.getByTestId('machine-station-ST20-01')).toContainText(
      'EST-CNC-014',
    );

    // Open transfer modal for ST20-01
    await page.click('button[data-testid="transfer-machine-ST20-01"]');
    await page.waitForSelector('form[data-testid="transfer-machine-form"]');

    await selectWorkstationByCode(page, 'EST-HID-001');

    // Verify real Impact Analysis preview shows TAB-017, OP-10, and permanence warning
    const preview = page.getByTestId('transfer-impact-panel');
    await expect(preview).toBeVisible({ timeout: 10000 });
    await expect(preview).toContainText('TAB-017');
    await expect(preview).toContainText('OP-10');
    await expect(page.getByTestId('transfer-impact-warning')).toBeVisible();

    await page.fill(
      'textarea[data-testid="transfer-reason-input"]',
      'Traslado E2E a Hidráulica',
    );

    // Confirm transfer
    await page.click('button[data-testid="confirm-transfer-button"]');
    await expect(page.getByTestId('transfer-machine-form')).not.toBeVisible({
      timeout: 10000,
    });

    // Verify updated station & reload to confirm DB persistence
    await expect(page.getByTestId('machine-station-ST20-01')).toContainText(
      'EST-HID-001',
    );
    await page.reload();
    await page.click('button[data-testid="nav-resources"]');
    await page.waitForSelector('table[data-testid="machines-table"]');
    await expect(page.getByTestId('machine-station-ST20-01')).toContainText(
      'EST-HID-001',
    );

    // Verify transfer history modal shows both EST-CNC-014 and EST-HID-001
    await page.click('button[data-testid="history-machine-ST20-01"]');
    const historyModal = page.getByTestId('machine-history-modal');
    await expect(historyModal).toBeVisible();
    await expect(historyModal).toContainText('EST-CNC-014');
    await expect(historyModal).toContainText('EST-HID-001');
    await page.click('button[data-testid="close-history-modal-button"]');

    // Verify Device TAB-017 remained on EST-CNC-014
    await page.click('button[data-testid="tab-devices"]');
    await expect(page.getByTestId('device-workstation-TAB-017')).toContainText(
      'EST-CNC-014',
    );

    // Verify OperationSchedule OP-10 remained on EST-CNC-014 via real backend API
    const plantsRes = await page.request.get('/api/v1/plants');
    const plants = (await plantsRes.json()) as Array<{
      id: string;
      code: string;
    }>;
    const pl02 = plants.find((p) => p.code === 'PL-02')!;
    const areasRes = await page.request.get(`/api/v1/plants/${pl02.id}/areas`);
    const areas = (await areasRes.json()) as Array<{ id: string }>;
    let wsCnc014Id = '';
    for (const area of areas) {
      const wsRes = await page.request.get(
        `/api/v1/areas/${area.id}/workstations`,
      );
      const workstations = (await wsRes.json()) as Array<{
        id: string;
        code: string;
      }>;
      const found = workstations.find((w) => w.code === 'EST-CNC-014');
      if (found) {
        wsCnc014Id = found.id;
        break;
      }
    }
    expect(wsCnc014Id).toBeTruthy();
    const shiftsRes = await page.request.get('/api/v1/shifts');
    expect(shiftsRes.ok()).toBeTruthy();
    const shifts = (await shiftsRes.json()) as Array<{
      id: string;
      code: string;
    }>;
    const turno1 = shifts.find((s) => s.code === 'TURNO-1')!;
    expect(turno1).toBeTruthy();
    const tomorrow = new Date(Date.now() + 86400000).toISOString().slice(0, 10);

    // Confirm OP-10 remained scheduled on EST-CNC-014
    const schedulesRes = await page.request.get(
      `/api/v1/planning/workstations/${wsCnc014Id}/queue?scheduledDate=${tomorrow}&shiftId=${turno1.id}`,
    );
    expect(schedulesRes.ok()).toBeTruthy();
    const schedulesText = await schedulesRes.text();
    expect(schedulesText).toContain('OP-10');

    // Restore ST20-01 back to EST-CNC-014 so repeated/reordered E2E runs stay isolated
    const machinesAfterRes = await page.request.get('/api/v1/machines');
    const machinesAfter = (await machinesAfterRes.json()) as Array<{
      id: string;
      code: string;
    }>;
    const st20 = machinesAfter.find((m) => m.code === 'ST20-01')!;
    const restoreImpactRes = await page.request.get(
      `/api/v1/machines/${st20.id}/transfer-impact?targetWorkstationId=${wsCnc014Id}`,
    );
    expect(restoreImpactRes.ok()).toBeTruthy();
    const restoreImpact = (await restoreImpactRes.json()) as {
      expectUnassigned: boolean;
      expectedAssignmentId: string | null;
      impactDigest: string;
    };
    const csrfRestore = await getCsrfHeader(page.request);
    const restoreRes = await page.request.post(
      `/api/v1/machines/${st20.id}/transfer`,
      {
        headers: { [csrfRestore.headerName]: csrfRestore.token },
        data: {
          targetWorkstationId: wsCnc014Id,
          reason: 'Restauración E2E a EST-CNC-014',
          expectUnassigned: restoreImpact.expectUnassigned,
          expectedAssignmentId: restoreImpact.expectedAssignmentId,
          expectedImpactDigest: restoreImpact.impactDigest,
        },
      },
    );
    expect(restoreRes.ok()).toBeTruthy();
  });

  test('02. 409 IMPACT_CHANGED requires fresh preview & MANTENIMIENTO blocks transfer', async ({
    page,
    browser,
  }) => {
    const sfx = Date.now().toString().slice(-6);
    const wsSrcCode = `WS-E2E-A-${sfx}`;
    const wsDstCode = `WS-E2E-B-${sfx}`;
    const machineCode = `MCH-E2E-${sfx}`;
    const devCode = `DEV-E2E-${sfx}`;

    let machineId = '';
    let wsSrcId = '';
    let devId = '';

    // Provision isolated workstations, machine, and unassigned device via API
    const setupCtx = await browser.newContext();
    try {
      await apiLogin(setupCtx.request, ADMIN_USER);
      const csrf = await getCsrfHeader(setupCtx.request);
      const hdrs = { [csrf.headerName]: csrf.token };

      const plantsRes = await setupCtx.request.get('/api/v1/plants');
      const plants = (await plantsRes.json()) as Array<{
        id: string;
        companyId: string;
        code: string;
      }>;
      const pl02 = plants.find((p) => p.code === 'PL-02')!;
      const areasRes = await setupCtx.request.get(
        `/api/v1/plants/${pl02.id}/areas`,
      );
      const areas = (await areasRes.json()) as Array<{
        id: string;
        code: string;
      }>;
      const areaMec = areas.find((a) => a.code === 'ARE-MEC-01')!;

      const wsSrcRes = await setupCtx.request.post('/api/v1/workstations', {
        headers: hdrs,
        data: {
          areaId: areaMec.id,
          code: wsSrcCode,
          name: `Estación E2E A ${sfx}`,
          workstationType: 'MAQUINA_CNC',
        },
      });
      expect(wsSrcRes.ok()).toBeTruthy();
      wsSrcId = ((await wsSrcRes.json()) as { id: string }).id;

      const wsDstRes = await setupCtx.request.post('/api/v1/workstations', {
        headers: hdrs,
        data: {
          areaId: areaMec.id,
          code: wsDstCode,
          name: `Estación E2E B ${sfx}`,
          workstationType: 'MAQUINA_CNC',
        },
      });
      expect(wsDstRes.ok()).toBeTruthy();

      const machRes = await setupCtx.request.post('/api/v1/machines', {
        headers: hdrs,
        data: {
          companyId: pl02.companyId,
          code: machineCode,
          name: `Máquina E2E ${sfx}`,
          machineType: 'CNC',
        },
      });
      expect(machRes.ok()).toBeTruthy();
      machineId = ((await machRes.json()) as { id: string }).id;

      const devRes = await setupCtx.request.post('/api/v1/devices', {
        headers: hdrs,
        data: {
          companyId: pl02.companyId,
          code: devCode,
          name: `Tablet E2E ${sfx}`,
          deviceType: 'TABLET',
        },
      });
      expect(devRes.ok()).toBeTruthy();
      devId = ((await devRes.json()) as { id: string }).id;

      // Assign isolated machine to wsSrcId
      const initImpactRes = await setupCtx.request.get(
        `/api/v1/machines/${machineId}/transfer-impact?targetWorkstationId=${wsSrcId}`,
      );
      expect(initImpactRes.ok()).toBeTruthy();
      const initImpact = (await initImpactRes.json()) as {
        expectUnassigned: boolean;
        expectedAssignmentId: string | null;
        impactDigest: string;
      };
      const initAssignRes = await setupCtx.request.post(
        `/api/v1/machines/${machineId}/transfer`,
        {
          headers: hdrs,
          data: {
            targetWorkstationId: wsSrcId,
            reason: 'Asignación inicial aislada E2E',
            expectUnassigned: initImpact.expectUnassigned,
            expectedAssignmentId: initImpact.expectedAssignmentId,
            expectedImpactDigest: initImpact.impactDigest,
          },
        },
      );
      expect(initAssignRes.ok()).toBeTruthy();
    } finally {
      await setupCtx.close();
    }

    await loginUser(page, ADMIN_USER);
    await page.click('button[data-testid="nav-resources"]');
    await page.waitForSelector('table[data-testid="machines-table"]', {
      timeout: 15000,
    });

    // Open transfer modal for isolated machine targeting wsDstCode
    await page.click(`button[data-testid="transfer-machine-${machineCode}"]`);
    await page.waitForSelector('form[data-testid="transfer-machine-form"]');

    await selectWorkstationByCode(page, wsDstCode);
    await expect(page.getByTestId('transfer-impact-panel')).toBeVisible({
      timeout: 10000,
    });
    await page.fill(
      'textarea[data-testid="transfer-reason-input"]',
      'Traslado E2E con cambio concurrente',
    );

    // Mutate SOURCE station (wsSrcId) DeviceAssignment concurrently via separate API context
    const secondContext = await browser.newContext();
    try {
      await apiLogin(secondContext.request, ADMIN_USER);
      const csrf = await getCsrfHeader(secondContext.request);
      const assignRes = await secondContext.request.post(
        `/api/v1/devices/${devId}/assign-workstation`,
        {
          headers: { [csrf.headerName]: csrf.token },
          data: {
            workstationId: wsSrcId,
            reason:
              'Asignación E2E concurrente en origen para probar IMPACT_CHANGED',
          },
        },
      );
      expect(assignRes.ok()).toBeTruthy();
    } finally {
      await secondContext.close();
    }

    // Confirm with stale digest -> backend returns 409 IMPACT_CHANGED & modal refreshes preview
    await page.click('button[data-testid="confirm-transfer-button"]');
    await expect(page.getByTestId('error-state')).toBeVisible({
      timeout: 10000,
    });
    // Refreshed preview now includes isolated device
    await expect(page.getByTestId('transfer-impact-panel')).toContainText(
      devCode,
      { timeout: 10000 },
    );
    // Explicit second confirmation now succeeds
    await page.click('button[data-testid="confirm-transfer-button"]');
    await expect(page.getByTestId('transfer-machine-form')).not.toBeVisible({
      timeout: 10000,
    });
    await expect(
      page.getByTestId(`machine-station-${machineCode}`),
    ).toContainText(wsDstCode);

    // Put isolated machine into MANTENIMIENTO via real maintenance failure report
    const mntContext = await browser.newContext();
    try {
      await apiLogin(mntContext.request, MNT_LEAD_USER);
      const csrf = await getCsrfHeader(mntContext.request);
      const failRes = await mntContext.request.post(
        '/api/v1/maintenance/failure-reports',
        {
          headers: { [csrf.headerName]: csrf.token },
          data: {
            machineId,
            category: 'MECANICA',
            severity: 'CRITICAL',
            symptomDescription: `E2E Falla crítica bloqueo traslado ${sfx}`,
          },
        },
      );
      expect(failRes.ok()).toBeTruthy();
    } finally {
      await mntContext.close();
    }

    // Reload resources and verify isolated machine transfer is rejected due to MANTENIMIENTO
    await page.reload();
    await page.click('button[data-testid="nav-resources"]');
    await page.waitForSelector('table[data-testid="machines-table"]');
    await expect(page.getByTestId(`machine-row-${machineCode}`)).toContainText(
      'MANTENIMIENTO',
    );
    await page.click(`button[data-testid="transfer-machine-${machineCode}"]`);
    await page.waitForSelector('form[data-testid="transfer-machine-form"]');

    await selectWorkstationByCode(page, wsSrcCode);
    await expect(page.getByTestId('transfer-impact-panel')).toBeVisible({
      timeout: 10000,
    });
    await page.fill(
      'textarea[data-testid="transfer-reason-input"]',
      'Intento traslado máquina en mantenimiento',
    );
    await page.click('button[data-testid="confirm-transfer-button"]');
    await expect(page.getByTestId('error-state')).toContainText(
      /mantenimiento/i,
      { timeout: 10000 },
    );
  });

  test('03. Shifts, Capabilities, Role Delegation, Self-Edit Lock, No Operational Bypass & Scoped Audit', async ({
    page,
    browser,
  }) => {
    const suffix = Date.now().toString().slice(-4);
    const shiftCode = `T${suffix}`;

    await loginUser(page, ADMIN_USER);

    // 1. Organization: Create Shift and verify global Capabilities catalog is read-only
    await page.click('button[data-testid="nav-organization"]');
    await page.waitForSelector('section[data-testid="shifts-section"]');

    await page.click('button[data-testid="toggle-create-shift-btn"]');
    await page.fill('input[data-testid="shift-code-input"]', shiftCode);
    await page.fill(
      'input[data-testid="shift-name-input"]',
      `Turno Noche ${suffix}`,
    );
    await page.fill('input[data-testid="shift-start-input"]', '22:00');
    await page.fill('input[data-testid="shift-end-input"]', '06:00');
    await page.click('button[data-testid="submit-create-shift-btn"]');
    await expect(page.getByTestId(`shift-row-${shiftCode}`)).toBeVisible({
      timeout: 10000,
    });

    await expect(page.getByTestId('capability-row-TORNEADO_CNC')).toBeVisible({
      timeout: 10000,
    });
    await expect(
      page.getByTestId('toggle-create-capability-btn'),
    ).not.toBeVisible();

    // Reload to confirm Shift persistence and assign seeded capability to workstation
    await page.reload();
    await page.click('button[data-testid="nav-organization"]');
    await page.waitForSelector('section[data-testid="shifts-section"]');
    await expect(page.getByTestId(`shift-row-${shiftCode}`)).toBeVisible();
    await page.click('button[data-testid="select-plant-PL-02"]');
    await page.waitForSelector('div[data-testid="area-card-ARE-MEC-01"]');
    await page.click('div[data-testid="area-card-ARE-MEC-01"]');
    await page.waitForSelector(
      'button[data-testid="ws-capabilities-btn-EST-CNC-014"]',
    );
    await page.click('button[data-testid="ws-capabilities-btn-EST-CNC-014"]');
    await page.click('input[data-testid="ws-cap-checkbox-TORNEADO_CNC"]');
    await page.click('button[data-testid="save-ws-capabilities-btn"]');
    await expect(page.getByTestId('ws-capabilities-success')).toBeVisible({
      timeout: 10000,
    });

    // 2. Identity: Read-only canonical roles, self-edit lock, role delegation to another user
    await page.click('button[data-testid="nav-identity"]');
    await page.waitForSelector(
      'span[data-testid="self-lock-badge-admin.demo"]',
    );
    await expect(page.getByTestId('edit-roles-admin.demo')).not.toBeVisible();

    await page.click('button[data-testid="tab-roles"]');
    await page.waitForSelector('div[data-testid="roles-readonly-banner"]');
    await page.click('button[data-testid="tab-users"]');

    // Verify backend rejects self-role modification with 403
    const usersRes = await page.request.get('/api/v1/users');
    const users = (await usersRes.json()) as Array<{
      id: string;
      username: string;
    }>;
    const adminUserObj = users.find((u) => u.username === ADMIN_USER)!;
    const csrf = await getCsrfHeader(page.request);
    const selfEditRes = await page.request.put(
      `/api/v1/users/${adminUserObj.id}/roles`,
      {
        headers: { [csrf.headerName]: csrf.token },
        data: { roleCodes: ['ADMINISTRADOR'] },
      },
    );
    expect(selfEditRes.status()).toBe(403);

    // Verify admin.demo cannot bypass operational endpoints (e.g., MANTENIMIENTO_LIBERAR)
    const bypassRes = await page.request.post(
      '/api/v1/maintenance/failure-reports/00000000-0000-0000-0000-000000000001/release',
      {
        headers: { [csrf.headerName]: csrf.token },
        data: {
          verificationNotes: 'Intento bypass operativo',
          observations: 'Sin permiso MANTENIMIENTO_LIBERAR',
        },
      },
    );
    expect(bypassRes.status()).toBe(403);

    // Delegate roles to supervisor.planta4 using explicit multi-role checkboxes
    await page.click('button[data-testid="edit-roles-supervisor.planta4"]');
    await expect(
      page.getByTestId('roles-editor-supervisor.planta4'),
    ).toBeVisible();
    const supCheckbox = page.getByTestId(
      'role-checkbox-supervisor.planta4-SUPERVISOR',
    );
    if (!(await supCheckbox.isChecked())) {
      await supCheckbox.check();
    }
    await page.click('button[data-testid="save-roles-supervisor.planta4"]');
    await expect(
      page.getByTestId('roles-editor-supervisor.planta4'),
    ).not.toBeVisible({ timeout: 10000 });

    // 3. AuditLogsView: bounded notice, structured events, no secrets
    await page.click('button[data-testid="nav-audit"]');
    await page.waitForSelector('div[data-testid="audit-logs-view"]');
    await expect(page.getByTestId('audit-limit-notice')).toBeVisible();
    await expect(page.getByTestId('audit-logs-table')).toContainText(
      'SHIFT_CREATED',
    );
    await expect(page.getByTestId('audit-logs-table')).toContainText(
      'WORKSTATION_CAPABILITIES_UPDATED',
    );

    // 4. Negative scope/permission check: supervisor.planta2 cannot access /api/v1/audit-logs
    const supContext = await browser.newContext();
    try {
      await apiLogin(supContext.request, SUPERVISOR_PL2_USER);
      const auditDenied = await supContext.request.get('/api/v1/audit-logs');
      expect(auditDenied.status()).toBe(403);
    } finally {
      await supContext.close();
    }
  });

  test('04. Responsive layouts at 1440px, 768px, and 375px', async ({
    page,
  }) => {
    await loginUser(page, ADMIN_USER);

    const viewports = [
      { width: 1440, height: 900 },
      { width: 768, height: 1024 },
      { width: 375, height: 812 },
    ];

    for (const vp of viewports) {
      await page.setViewportSize(vp);

      for (const navId of [
        'nav-organization',
        'nav-resources',
        'nav-identity',
        'nav-audit',
      ]) {
        await page.click(`button[data-testid="${navId}"]`);
        await page.waitForTimeout(300);
        const overflow = await page.evaluate(
          () => document.documentElement.scrollWidth <= window.innerWidth + 20,
        );
        expect(overflow).toBeTruthy();
      }
    }
  });

  test('05. IdentityView user creation with initial scope, persistence, and out-of-scope denial', async ({
    page,
    browser,
  }) => {
    await loginUser(page, ADMIN_USER);
    await page.click('button[data-testid="nav-identity"]');
    await page.waitForSelector('div[data-testid="identity-view"]');

    const newUsername = `e2e.op.${Date.now().toString().slice(-6)}`;

    await page.click('button[data-testid="open-create-user-btn"]');
    await page.waitForSelector('form[data-testid="create-user-form"]');

    await page.fill('input[data-testid="create-user-username"]', newUsername);
    await page.fill(
      'input[data-testid="create-user-password"]',
      'E2eSecretPass123!',
    );
    await page.selectOption('select[data-testid="create-user-role"]', [
      'OPERARIO',
    ]);
    await page.selectOption('select[data-testid="create-scope-type"]', [
      'PLANT',
    ]);
    await page.click('button[data-testid="create-add-scope"]');
    await expect(page.getByTestId('create-scopes-list')).toContainText(
      'Planta',
    );

    await page.click('button[data-testid="submit-create-user"]');
    await expect(page.getByTestId(`user-row-${newUsername}`)).toBeVisible({
      timeout: 10000,
    });
    await expect(page.getByTestId(`user-row-${newUsername}`)).toContainText(
      'Planta',
    );
    await expect(page.locator('body')).not.toContainText('E2eSecretPass123!');

    // Verify persistence across full page reload
    await page.reload();
    await page.waitForSelector('nav[data-testid="main-navigation"]', {
      timeout: 15000,
    });
    await page.click('button[data-testid="nav-identity"]');
    await expect(page.getByTestId(`user-row-${newUsername}`)).toBeVisible({
      timeout: 10000,
    });
    await expect(page.getByTestId(`user-row-${newUsername}`)).toContainText(
      'Planta',
    );

    // Out-of-scope denial: admin.demo cannot create a user in another company (403)
    const csrf = await getCsrfHeader(page.request);
    const foreignCompanyDeny = await page.request.post('/api/v1/users', {
      headers: { [csrf.headerName]: csrf.token },
      data: {
        companyId: '00000000-0000-0000-0000-000000000099',
        username: `foreign.${Date.now()}`,
        password: 'E2eSecretPass123!',
        roleCodes: ['OPERARIO'],
      },
    });
    expect(foreignCompanyDeny.status()).toBe(403);

    // Out-of-scope / unauthorized actor denial: supervisor.planta2 cannot create a COMPANY-scoped user (403)
    const supContext = await browser.newContext();
    try {
      await apiLogin(supContext.request, SUPERVISOR_PL2_USER);
      const supCsrf = await getCsrfHeader(supContext.request);
      const supDenied = await supContext.request.post('/api/v1/users', {
        headers: { [supCsrf.headerName]: supCsrf.token },
        data: {
          companyId: '00000000-0000-0000-0000-000000000099',
          username: `sup.denied.${Date.now()}`,
          password: 'E2eSecretPass123!',
          roleCodes: ['OPERARIO'],
          scopes: [
            {
              scopeType: 'COMPANY',
              companyId: '00000000-0000-0000-0000-000000000099',
            },
          ],
        },
      });
      expect(supDenied.status()).toBe(403);
    } finally {
      await supContext.close();
    }
  });

  test('06. AREA-only actor uses GET /api/v1/areas in IdentityView to create user with AREA scope and multi-role edit preserves roles', async ({
    page,
    browser,
  }) => {
    const suffix = Date.now().toString().slice(-6);
    const areaActorUsername = `e2e.area.admin.${suffix}`;
    const createdByAreaUsername = `e2e.area.op.${suffix}`;

    // Setup via admin.demo API: find companyId + first areaId, create AREA-only actor with ADMINISTRADOR
    await apiLogin(page.request, ADMIN_USER);
    const csrf = await getCsrfHeader(page.request);
    const plantsRes = await page.request.get('/api/v1/plants');
    expect(plantsRes.status()).toBe(200);
    const plants = (await plantsRes.json()) as Array<{
      id: string;
      companyId: string;
    }>;
    const targetPlant = plants[0];
    const areasRes = await page.request.get('/api/v1/areas');
    expect(areasRes.status()).toBe(200);
    const areas = (await areasRes.json()) as Array<{
      id: string;
      code: string;
      name: string;
    }>;
    const targetArea = areas[0];

    const createActorRes = await page.request.post('/api/v1/users', {
      headers: { [csrf.headerName]: csrf.token },
      data: {
        companyId: targetPlant.companyId,
        username: areaActorUsername,
        password: PASSWORD,
        roleCodes: ['ADMINISTRADOR'],
        scopes: [{ scopeType: 'AREA', areaId: targetArea.id }],
      },
    });
    expect(createActorRes.status()).toBe(201);

    // Log in as AREA-only actor in an isolated browser context
    const areaContext = await browser.newContext();
    const areaPage = await areaContext.newPage();
    try {
      await apiLogin(areaContext.request, areaActorUsername);
      const areaPlantsRes = await areaContext.request.get('/api/v1/plants');
      expect(await areaPlantsRes.json()).toEqual([]);
      const areaAreasRes = await areaContext.request.get('/api/v1/areas');
      const visibleAreas = (await areaAreasRes.json()) as Array<{ id: string }>;
      expect(visibleAreas.map((a) => a.id)).toEqual([targetArea.id]);

      await loginUser(areaPage, areaActorUsername);
      await areaPage.click('button[data-testid="nav-identity"]');
      await areaPage.waitForSelector('div[data-testid="identity-view"]');

      await areaPage.click('button[data-testid="open-create-user-btn"]');
      await areaPage.waitForSelector('form[data-testid="create-user-form"]');

      const scopeTypes = await areaPage
        .locator('select[data-testid="create-scope-type"] option')
        .allTextContents();
      expect(scopeTypes).toEqual(['AREA']);
      const areaOptionLocator = areaPage.locator(
        'select[data-testid="create-scope-area"] option',
      );
      await expect(areaOptionLocator).toHaveCount(1);
      await expect(areaOptionLocator.first()).toHaveAttribute(
        'value',
        targetArea.id,
      );

      await areaPage.fill(
        'input[data-testid="create-user-username"]',
        createdByAreaUsername,
      );
      await areaPage.fill(
        'input[data-testid="create-user-password"]',
        'AreaUserPass123!',
      );
      await areaPage.selectOption('select[data-testid="create-user-role"]', [
        'OPERARIO',
      ]);
      await areaPage.click('button[data-testid="create-add-scope"]');
      await areaPage.click('button[data-testid="submit-create-user"]');

      await expect(
        areaPage.getByTestId(`user-row-${createdByAreaUsername}`),
      ).toBeVisible({ timeout: 10000 });

      await areaPage.reload();
      await areaPage.waitForSelector('nav[data-testid="main-navigation"]', {
        timeout: 15000,
      });
      await areaPage.click('button[data-testid="nav-identity"]');
      await expect(
        areaPage.getByTestId(`user-row-${createdByAreaUsername}`),
      ).toBeVisible({ timeout: 10000 });

      // Multi-role editing preserves existing roles when adding another role
      await areaPage.click(
        `button[data-testid="edit-roles-${createdByAreaUsername}"]`,
      );
      await areaPage
        .getByTestId(`role-checkbox-${createdByAreaUsername}-SUPERVISOR`)
        .check();
      await areaPage.click(
        `button[data-testid="save-roles-${createdByAreaUsername}"]`,
      );
      await expect(
        areaPage.getByTestId(`user-row-${createdByAreaUsername}`),
      ).toContainText('OPERARIO');
      await expect(
        areaPage.getByTestId(`user-row-${createdByAreaUsername}`),
      ).toContainText('SUPERVISOR');
    } finally {
      await areaContext.close();
    }
  });
});
