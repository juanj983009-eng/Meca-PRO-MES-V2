import { test, expect, type Page } from '@playwright/test';

const MNT_LEAD_USER = 'marcos.mantenimiento';
const ADMIN_USER = 'admin.demo';
const OPERARIO_USER = 'operario.carlos';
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

async function navigateToMaintenance(page: Page) {
  await page.click('button[data-testid="nav-maintenance"]');
  await page.waitForSelector('div[data-testid="maintenance-workspace-page"]', {
    timeout: 15000,
  });
}

test.describe('Meca-PRO MES — Phase 10 Maintenance Real Browser E2E', () => {
  test('01. Full Maintenance Lifecycle: Report -> Assign -> Intervene -> Finish -> Release -> Close & Persistence', async ({
    page,
  }) => {
    await loginUser(page, MNT_LEAD_USER);
    await navigateToMaintenance(page);

    await expect(
      page.locator('h1[data-testid="maintenance-title"]'),
    ).toContainText('Mantenimiento Industrial');
    await expect(
      page.locator('button[data-testid="tab-maintenance-queue"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid="tab-maintenance-interventions"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid="tab-maintenance-history"]'),
    ).toBeVisible();

    // 1. Report Failure
    await page.click('button[data-testid="btn-open-report-failure"]');
    await page.waitForSelector('form[data-testid="report-failure-form"]');

    const machineSelect = page.locator(
      'select[data-testid="report-failure-machine-select"]',
    );
    const machineOptions = await machineSelect.locator('option').all();
    expect(machineOptions.length).toBeGreaterThan(1);
    const selectedMachineValue = await machineOptions[1].getAttribute('value');
    expect(selectedMachineValue).toBeTruthy();
    await machineSelect.selectOption(selectedMachineValue!);

    const uniqueSuffix = Date.now().toString().slice(-5);
    const symptom = `E2E Vibración anormal husillo-${uniqueSuffix}`;
    await page.selectOption(
      'select[data-testid="report-failure-category-select"]',
      'MECANICA',
    );
    await page.selectOption(
      'select[data-testid="report-failure-severity-select"]',
      'HIGH',
    );
    await page.fill(
      'textarea[data-testid="report-failure-symptom-input"]',
      symptom,
    );
    await page.click('button[data-testid="submit-report-failure"]');
    await page.waitForSelector('form[data-testid="report-failure-form"]', {
      state: 'detached',
      timeout: 10000,
    });

    const reportRow = page.locator(`tr:has-text("${symptom}")`);
    await expect(reportRow).toBeVisible({ timeout: 10000 });
    await expect(reportRow).toContainText('Reportada');

    const rowTestId = await reportRow.getAttribute('data-testid');
    const reportId = rowTestId!.replace('failure-report-row-', '');

    // Verify persistence after full browser reload
    await page.reload();
    await page.waitForSelector('nav[data-testid="main-navigation"]', {
      timeout: 15000,
    });
    await navigateToMaintenance(page);
    const persistedRow = page.locator(
      `tr[data-testid="failure-report-row-${reportId}"]`,
    );
    await expect(persistedRow).toBeVisible({ timeout: 10000 });
    await expect(persistedRow).toContainText(symptom);

    // 2. Assign Technician
    await page.click(`button[data-testid="btn-assign-${reportId}"]`);
    await page.waitForSelector('form#assign-technician-form');
    await page.click('button[data-testid="submit-assign-technician"]');
    await page.waitForSelector('form#assign-technician-form', {
      state: 'detached',
      timeout: 10000,
    });
    await expect(persistedRow).toContainText('Asignada');

    // 3. Start Intervention
    await page.click(`button[data-testid="btn-start-int-${reportId}"]`);
    await page.waitForSelector('form[data-testid="start-intervention-form"]');
    await page.fill(
      'textarea[data-testid="start-intervention-observations-input"]',
      'Bloqueo LOTO verificado E2E',
    );
    await page.click('button[data-testid="submit-start-intervention"]');
    await page.waitForSelector('form[data-testid="start-intervention-form"]', {
      state: 'detached',
      timeout: 10000,
    });
    await expect(persistedRow).toContainText('En intervención');

    // Verify it appears in Active Interventions tab
    await page.click('button[data-testid="tab-maintenance-interventions"]');
    await expect(
      page.locator(`tr[data-testid="active-intervention-row-${reportId}"]`),
    ).toBeVisible({ timeout: 10000 });

    // Return to Queue tab and Finish Intervention
    await page.click('button[data-testid="tab-maintenance-queue"]');
    await page.click(`button[data-testid="btn-finish-int-${reportId}"]`);
    await page.waitForSelector('form[data-testid="finish-intervention-form"]');
    await page.selectOption(
      'select[data-testid="finish-intervention-result-select"]',
      'SUCCESSFUL',
    );
    await page.fill(
      'textarea[data-testid="finish-intervention-diagnosis-input"]',
      'Desgaste en rodamiento frontal',
    );
    await page.fill(
      'textarea[data-testid="finish-intervention-actions-input"]',
      'Reemplazo de rodamiento y alineación',
    );
    await page.click('button[data-testid="submit-finish-intervention"]');
    await page.waitForSelector('form[data-testid="finish-intervention-form"]', {
      state: 'detached',
      timeout: 10000,
    });
    await expect(persistedRow).toContainText('Resuelta');

    // 4. Release Machine (MNT-INV-006)
    await page.click(`button[data-testid="btn-release-${reportId}"]`);
    await page.waitForSelector('form[data-testid="release-machine-form"]');
    await page.fill(
      'textarea[data-testid="release-machine-notes-input"]',
      'Pruebas en vacío conformes, guardas instaladas y LOTO retirado',
    );
    await page.click('button[data-testid="submit-release-machine"]');
    await page.waitForSelector('form[data-testid="release-machine-form"]', {
      state: 'detached',
      timeout: 10000,
    });
    await expect(
      page.locator('div[data-testid="maintenance-feedback-banner"]'),
    ).toContainText('Máquina liberada');

    // 5. Close Report
    await page.click(`button[data-testid="btn-close-${reportId}"]`);
    await expect(persistedRow).toContainText('Cerrada', { timeout: 10000 });

    // 6. Verify Machine History Tab
    await page.click('button[data-testid="tab-maintenance-history"]');
    await page.selectOption(
      'select[data-testid="history-machine-select"]',
      selectedMachineValue!,
    );
    const timeline = page.locator(
      'div[data-testid="machine-history-timeline"]',
    );
    await expect(timeline).toBeVisible({ timeout: 10000 });
    await expect(timeline).toContainText(symptom);
    await expect(timeline).toContainText('Cerrada');
  });

  test('02. Negative RBAC Controls: Admin cannot assign, intervene, release, or close', async ({
    page,
  }) => {
    await loginUser(page, ADMIN_USER);
    await navigateToMaintenance(page);

    await expect(
      page.locator('button[data-testid="btn-open-report-failure"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid^="btn-assign-"]'),
    ).toHaveCount(0);
    await expect(
      page.locator('button[data-testid^="btn-start-int-"]'),
    ).toHaveCount(0);
    await expect(
      page.locator('button[data-testid^="btn-release-"]'),
    ).toHaveCount(0);
    await expect(page.locator('button[data-testid^="btn-close-"]')).toHaveCount(
      0,
    );
  });

  test('03. Operator Station Integration: Reportar Falla from /operator & machine lock', async ({
    page,
    browser,
  }) => {
    // Provision TAB-017 as admin to get a real device token for /operator
    await loginUser(page, ADMIN_USER);

    const provisionRes = await page.evaluate(async () => {
      const devicesResp = await fetch('/api/v1/devices', {
        credentials: 'include',
      });
      const devices = (await devicesResp.json()) as Array<{
        id: string;
        code: string;
      }>;
      const tab017 = devices.find((d) => d.code === 'TAB-017') || devices[0];
      const xsrf =
        document.cookie
          .split('; ')
          .find((c) => c.startsWith('XSRF-TOKEN='))
          ?.split('=')[1] || '';
      let provResp = await fetch(`/api/v1/devices/${tab017.id}/provision`, {
        method: 'POST',
        credentials: 'include',
        headers: { 'X-XSRF-TOKEN': xsrf },
      });
      if (!provResp.ok) {
        provResp = await fetch(`/api/v1/devices/${tab017.id}/rotate-token`, {
          method: 'POST',
          credentials: 'include',
          headers: { 'X-XSRF-TOKEN': xsrf },
        });
      }
      return (await provResp.json()) as { deviceToken?: string };
    });

    const deviceToken = provisionRes.deviceToken;
    expect(deviceToken).toBeTruthy();

    await page.addInitScript((tok) => {
      (window as unknown as { __DEVICE_TOKEN__?: string }).__DEVICE_TOKEN__ =
        tok;
    }, deviceToken!);

    await loginUser(page, OPERARIO_USER);

    await page.click('button[data-testid="nav-operator"]');
    await page.waitForSelector('div[data-testid="operator-station-page"]', {
      timeout: 15000,
    });

    const reportBtn = page.locator(
      'button[data-testid="operator-report-failure-button"]',
    );
    await expect(reportBtn).toBeVisible({ timeout: 10000 });
    await reportBtn.click();

    await page.waitForSelector(
      'div[data-testid="report-failure-locked-context"]',
    );
    const opSymptom = `E2E Falla desde Operario-${Date.now().toString().slice(-5)}`;
    await page.fill(
      'textarea[data-testid="report-failure-symptom-input"]',
      opSymptom,
    );
    await page.click('button[data-testid="submit-report-failure"]');

    await page.waitForSelector('form[data-testid="report-failure-form"]', {
      state: 'detached',
      timeout: 10000,
    });
    await expect(
      page.locator('div[data-testid="station-feedback-banner"]'),
    ).toContainText('reportada a Mantenimiento');
    await expect(
      page.locator('span[data-testid="station-machine-assigned"]'),
    ).toContainText('MANTENIMIENTO');

    // Clean up: resolve, release, and close the created failure report so ST20-01 returns to OPERATIVA
    const cleanupCtx = await browser.newContext();
    try {
      const req = cleanupCtx.request;
      const csrfInit = await req.get('/api/v1/auth/csrf');
      const csrfData = (await csrfInit.json()) as {
        token: string;
        headerName: string;
      };
      const loginRes = await req.post('/api/v1/auth/login', {
        headers: { [csrfData.headerName]: csrfData.token },
        data: { username: MNT_LEAD_USER, password: PASSWORD },
      });
      expect(loginRes.ok()).toBeTruthy();

      const csrf2 = (await (await req.get('/api/v1/auth/csrf')).json()) as {
        token: string;
        headerName: string;
      };
      const hdrs = { [csrf2.headerName]: csrf2.token };

      const reportsRes = await req.get('/api/v1/maintenance/failure-reports');
      const reports = (await reportsRes.json()) as Array<{
        id: string;
        symptomDescription: string;
      }>;
      const createdReport = reports.find(
        (r) => r.symptomDescription === opSymptom,
      );
      expect(createdReport).toBeTruthy();

      const techsRes = await req.get('/api/v1/maintenance/technicians');
      const techs = (await techsRes.json()) as Array<{ id: string }>;
      expect(techs.length).toBeGreaterThan(0);

      const assignRes = await req.post(
        `/api/v1/maintenance/failure-reports/${createdReport!.id}/assign`,
        {
          headers: hdrs,
          data: { technicianWorkerId: techs[0].id },
        },
      );
      expect(assignRes.ok()).toBeTruthy();

      const intRes = await req.post(
        `/api/v1/maintenance/failure-reports/${createdReport!.id}/interventions`,
        {
          headers: hdrs,
          data: {
            technicianWorkerId: techs[0].id,
            observations: 'Limpieza E2E',
          },
        },
      );
      expect(intRes.ok()).toBeTruthy();
      const iv = (await intRes.json()) as { id: string };

      const finRes = await req.post(
        `/api/v1/maintenance/interventions/${iv.id}/finish`,
        {
          headers: hdrs,
          data: {
            result: 'SUCCESSFUL',
            diagnosis: 'Limpieza E2E',
            actionsPerformed: 'Restaurada máquina operativa',
          },
        },
      );
      expect(finRes.ok()).toBeTruthy();

      const relRes = await req.post(
        `/api/v1/maintenance/failure-reports/${createdReport!.id}/release`,
        {
          headers: hdrs,
          data: {
            verificationNotes: 'Liberación E2E para dejar máquina limpia',
          },
        },
      );
      expect(relRes.ok()).toBeTruthy();

      const closeRes = await req.post(
        `/api/v1/maintenance/failure-reports/${createdReport!.id}/close`,
        { headers: hdrs },
      );
      expect(closeRes.ok()).toBeTruthy();
    } finally {
      await cleanupCtx.close();
    }
  });

  test('04. Responsive Design Verification at 1440px, 768px, and 375px', async ({
    page,
  }) => {
    await loginUser(page, MNT_LEAD_USER);
    await navigateToMaintenance(page);

    for (const vp of [
      { width: 1440, height: 900 },
      { width: 768, height: 1024 },
      { width: 375, height: 812 },
    ]) {
      await page.setViewportSize(vp);
      await expect(
        page.locator('div[data-testid="maintenance-workspace-page"]'),
      ).toBeVisible();
      await expect(
        page.locator('button[data-testid="btn-open-report-failure"]'),
      ).toBeVisible();

      const hasHorizontalOverflow = await page.evaluate(() => {
        return (
          document.documentElement.scrollWidth >
          document.documentElement.clientWidth + 2
        );
      });
      expect(hasHorizontalOverflow).toBe(false);
    }
  });
});
