import {
  expect,
  test,
  type APIRequestContext,
  type Page,
} from '@playwright/test';

const PASSWORD = 'DemoTestSecret123!';
const ADMIN_USER = 'admin.demo';
const SUPERVISOR_PL2_USER = 'supervisor.planta2';
const OPERARIO_USER = 'operario.carlos';
const CALIDAD_USER = 'inspector.calidad';

async function getCsrfHeader(request: APIRequestContext) {
  const res = await request.get('/api/v1/auth/csrf');
  expect(res.ok()).toBeTruthy();
  const data = (await res.json()) as { token: string; headerName: string };
  return { headerName: data.headerName, token: data.token };
}

async function apiLogin(request: APIRequestContext, username: string) {
  const csrf = await getCsrfHeader(request);
  const res = await request.post('/api/v1/auth/login', {
    headers: { [csrf.headerName]: csrf.token },
    data: { username, password: PASSWORD },
  });
  if (!res.ok()) {
    throw new Error(
      `apiLogin failed for ${username}: ${res.status()} ${await res.text()}`,
    );
  }
}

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

async function logoutUser(page: Page) {
  const logoutBtn = page.locator('button[data-testid="logout-button"]');
  if (await logoutBtn.isVisible()) {
    await logoutBtn.click();
    await page.waitForSelector('form[data-testid="login-form"]', {
      timeout: 10000,
    });
  }
}

test.describe('Meca-PRO MES — Phase 12 Principal Flow E2E (§227)', () => {
  test('01. WorkOrder -> HP -> Operations -> Schedule -> Execution -> Downtime -> Finish -> Next Operation -> Quality -> Release', async ({
    browser,
  }) => {
    test.setTimeout(120000);
    const suffix = Date.now().toString().slice(-6);
    const wsCode = `WS-P12-${suffix}`;
    const wsName = `Estación P12 ${suffix}`;
    const machineCode = `MAQ-P12-${suffix}`;
    const machineName = `Máquina P12 ${suffix}`;
    const deviceCode = `DEV-P12-${suffix}`;
    const deviceName = `Tablet P12 ${suffix}`;
    const woCode = `OT-P12-${suffix}`;
    const hpCode = `HP-P12-${suffix}-01`;
    const op1Code = `OP-P12-${suffix}-10`;
    const op2Code = `OP-P12-${suffix}-20`;
    const today = new Date().toISOString().slice(0, 10);
    const nextWeek = new Date(Date.now() + 7 * 86400000)
      .toISOString()
      .slice(0, 10);

    // 1. Setup aislado vía API (admin.demo): Workstation en ARE-MEC-01 (Plant 2),
    //    Machine asignada, Device asignado y provisionado con deviceToken dedicado.
    let deviceToken = '';
    let workstationId = '';
    let plant2Id = '';

    await test.step('1. API setup isolated resources', async () => {
      const setupCtx = await browser.newContext();
      try {
        const req = setupCtx.request;
        await apiLogin(req, ADMIN_USER);

        const plantsRes = await req.get('/api/v1/plants');
        expect(plantsRes.ok()).toBeTruthy();
        const plants = (await plantsRes.json()) as Array<{
          id: string;
          code: string;
          companyId: string;
        }>;
        const plant2 = plants.find((p) => p.code === 'PL-02');
        expect(plant2).toBeTruthy();
        plant2Id = plant2!.id;

        const areasRes = await req.get('/api/v1/areas');
        expect(areasRes.ok()).toBeTruthy();
        const areas = (await areasRes.json()) as Array<{
          id: string;
          code: string;
          plantId: string;
        }>;
        const areaMec =
          areas.find((a) => a.code === 'ARE-MEC-01') ||
          areas.find((a) => a.plantId === plant2Id);
        expect(areaMec).toBeTruthy();

        const csrf1 = await getCsrfHeader(req);
        const wsRes = await req.post('/api/v1/workstations', {
          headers: { [csrf1.headerName]: csrf1.token },
          data: {
            areaId: areaMec!.id,
            code: wsCode,
            name: wsName,
            workstationType: 'MAQUINA_CNC',
          },
        });
        expect(wsRes.ok()).toBeTruthy();
        const createdWs = (await wsRes.json()) as { id: string };
        workstationId = createdWs.id;

        const csrf2 = await getCsrfHeader(req);
        const maqRes = await req.post('/api/v1/machines', {
          headers: { [csrf2.headerName]: csrf2.token },
          data: {
            companyId: plant2.companyId,
            code: machineCode,
            name: machineName,
            machineType: 'TORNO_CNC',
            manufacturer: 'Haas',
            model: 'ST-20-E2E',
            serialNumber: `SN-P12-${suffix}`,
          },
        });
        expect(maqRes.ok()).toBeTruthy();
        const createdMaq = (await maqRes.json()) as { id: string };

        const impactRes = await req.get(
          `/api/v1/machines/${createdMaq.id}/transfer-impact?targetWorkstationId=${workstationId}`,
        );
        expect(impactRes.ok()).toBeTruthy();
        const impact = (await impactRes.json()) as {
          expectUnassigned: boolean;
          expectedAssignmentId: string | null;
          impactDigest: string;
        };

        const csrf3 = await getCsrfHeader(req);
        const assignMaqRes = await req.post(
          `/api/v1/machines/${createdMaq.id}/transfer`,
          {
            headers: { [csrf3.headerName]: csrf3.token },
            data: {
              targetWorkstationId: workstationId,
              reason: 'Asignación inicial aislada E2E Fase 12',
              expectUnassigned: impact.expectUnassigned,
              expectedAssignmentId: impact.expectedAssignmentId,
              expectedImpactDigest: impact.impactDigest,
            },
          },
        );
        expect(assignMaqRes.ok()).toBeTruthy();

        const csrf4 = await getCsrfHeader(req);
        const devRes = await req.post('/api/v1/devices', {
          headers: { [csrf4.headerName]: csrf4.token },
          data: {
            companyId: plant2.companyId,
            code: deviceCode,
            name: deviceName,
            deviceType: 'TABLET',
          },
        });
        expect(devRes.ok()).toBeTruthy();
        const createdDev = (await devRes.json()) as { id: string };

        const csrf5 = await getCsrfHeader(req);
        const assignDevRes = await req.post(
          `/api/v1/devices/${createdDev.id}/assign-workstation`,
          {
            headers: { [csrf5.headerName]: csrf5.token },
            data: {
              workstationId,
              reason: 'Vinculación terminal dedicada E2E Fase 12',
            },
          },
        );
        expect(assignDevRes.ok()).toBeTruthy();

        const csrf6 = await getCsrfHeader(req);
        const provRes = await req.post(
          `/api/v1/devices/${createdDev.id}/provision`,
          {
            headers: { [csrf6.headerName]: csrf6.token },
          },
        );
        expect(provRes.ok()).toBeTruthy();
        const provData = (await provRes.json()) as { deviceToken?: string };
        expect(provData.deviceToken).toBeTruthy();
        deviceToken = provData.deviceToken!;
      } finally {
        await setupCtx.close();
      }
    });

    // 2. Navegador — Supervisor Planta 2: WorkOrder -> HP -> Operation 1 & 2 -> Confirmar WO -> Schedule Op 1
    await test.step('2. Supervisor creates WO, HP, Ops, confirms, schedules Op 1', async () => {
      const supCtx = await browser.newContext();
      try {
        const supPage = await supCtx.newPage();
        await loginUser(supPage, SUPERVISOR_PL2_USER);

        await supPage.click('button[data-testid="nav-production"]');
        await supPage.waitForSelector(
          'div[data-testid="work-order-list-page"]',
          { timeout: 15000 },
        );

        await supPage.click('button[data-testid="btn-new-work-order"]');
        await supPage.waitForSelector('select[data-testid="select-plant"]');
        await supPage.selectOption(
          'select[data-testid="select-plant"]',
          plant2Id,
        );
        await supPage.selectOption(
          'select[data-testid="select-origin"]',
          'INTERNAL',
        );

        // Seleccionar primer artículo PT/WIP disponible en el catálogo
        await supPage.waitForFunction(() => {
          const sel = document.querySelector(
            'select[data-testid="select-item"]',
          ) as HTMLSelectElement | null;
          return Boolean(sel && sel.options.length > 1);
        });
        const firstItemVal = await supPage.evaluate(() => {
          const sel = document.querySelector(
            'select[data-testid="select-item"]',
          ) as HTMLSelectElement;
          return sel.options[1].value;
        });
        await supPage.selectOption(
          'select[data-testid="select-item"]',
          firstItemVal,
        );

        await supPage.fill('input[data-testid="input-wo-code"]', woCode);
        await supPage.fill(
          'textarea[data-testid="input-wo-description"]',
          `Orden E2E principal Fase 12 (${suffix})`,
        );
        await supPage.fill('input[data-testid="input-wo-requested-qty"]', '10');
        await supPage.fill('input[data-testid="input-wo-uom"]', 'UND');
        await supPage.fill(
          'input[data-testid="input-wo-received-at"]',
          `${today}T08:00`,
        );
        await supPage.fill(
          'input[data-testid="input-wo-required-date"]',
          nextWeek,
        );
        await supPage.click('button[data-testid="submit-create-wo"]');

        await supPage.waitForSelector(
          'div[data-testid="work-order-detail-page"]',
          { timeout: 15000 },
        );

        // Crear HP
        await supPage.click('button[data-testid="btn-add-hp"]');
        await supPage.waitForSelector('input[data-testid="input-hp-code"]');
        await supPage.fill('input[data-testid="input-hp-code"]', hpCode);
        await supPage.fill('input[data-testid="input-hp-planned-qty"]', '10');
        await supPage.fill('input[data-testid="input-hp-uom"]', 'UND');
        await supPage.fill(
          'textarea[data-testid="input-hp-description"]',
          'Hoja de Proceso E2E Principal',
        );
        await supPage.click('button[data-testid="submit-create-hp"]');

        await supPage.waitForSelector(`div[data-testid="hp-card-${hpCode}"]`, {
          timeout: 15000,
        });

        // Agregar Operación 1 (seq 10)
        await supPage.click(`button[data-testid="btn-add-op-${hpCode}"]`);
        await supPage.waitForSelector('input[data-testid="input-op-code"]');
        await supPage.fill('input[data-testid="input-op-sequence"]', '10');
        await supPage.fill('input[data-testid="input-op-code"]', op1Code);
        await supPage.fill('input[data-testid="input-op-type"]', 'TORNEADO');
        await supPage.fill('input[data-testid="input-op-duration"]', '20');
        await supPage.fill(
          'textarea[data-testid="input-op-description"]',
          'Operación 1 Torneado E2E',
        );
        await supPage.click('button[data-testid="submit-create-op"]');
        await expect(
          supPage.locator(`div[data-testid="hp-card-${hpCode}"]`),
        ).toContainText(op1Code);

        // Agregar Operación 2 (seq 20)
        await supPage.click(`button[data-testid="btn-add-op-${hpCode}"]`);
        await supPage.waitForSelector('input[data-testid="input-op-code"]');
        await supPage.fill('input[data-testid="input-op-sequence"]', '20');
        await supPage.fill('input[data-testid="input-op-code"]', op2Code);
        await supPage.fill('input[data-testid="input-op-type"]', 'ACABADO');
        await supPage.fill('input[data-testid="input-op-duration"]', '15');
        await supPage.fill(
          'textarea[data-testid="input-op-description"]',
          'Operación 2 Acabado E2E',
        );
        await supPage.click('button[data-testid="submit-create-op"]');
        await expect(
          supPage.locator(`div[data-testid="hp-card-${hpCode}"]`),
        ).toContainText(op2Code);

        // Confirmar WorkOrder -> Operación 1 pasa a READY
        await supPage.click('button[data-testid="btn-confirm-wo"]');
        await supPage.waitForSelector(
          'button[data-testid="confirm-wo-button"]',
        );
        await supPage.click('button[data-testid="confirm-wo-button"]');
        await expect(
          supPage.locator('span[data-testid="wo-detail-status"]'),
        ).toContainText('CONFIRMADA');

        // Planificación: programar Operación 1 en WS-P12-<suffix>
        await supPage.click('button[data-testid="nav-planning"]');
        await supPage.waitForSelector(
          'div[data-testid="planning-board-page"]',
          { timeout: 15000 },
        );
        await expect(
          supPage.locator('select[data-testid="planning-plant-select"]'),
        ).toHaveValue(plant2Id, { timeout: 15000 });
        await supPage.fill('input[data-testid="planning-date-input"]', today);

        const scheduleOp1Btn = supPage.locator(
          `button[data-testid="schedule-btn-${op1Code}"]`,
        );
        await expect(scheduleOp1Btn).toBeVisible({ timeout: 15000 });
        await scheduleOp1Btn.click();

        await supPage.waitForSelector(
          'select[data-testid="schedule-workstation-select"]',
        );
        await supPage.selectOption(
          'select[data-testid="schedule-workstation-select"]',
          workstationId,
        );
        await supPage.fill('input[data-testid="schedule-date-input"]', today);
        await supPage.click('button[data-testid="submit-schedule-btn"]');

        await expect(
          supPage.locator('div[data-testid="planning-feedback-banner"]'),
        ).toBeVisible({ timeout: 15000 });

        await supPage.selectOption(
          'select[data-testid="queue-workstation-select"]',
          workstationId,
        );
        await expect(
          supPage.locator(`div[data-testid="queue-item-${op1Code}"]`),
        ).toBeVisible({ timeout: 15000 });

        await logoutUser(supPage);
      } finally {
        await supCtx.close();
      }
    });

    // 3. Navegador — Operario en WS-P12-<suffix>:
    //    Execution Op 1 -> Downtime -> Resume -> Finish Op 1 (desbloquea Op 2 READY)
    const opCtx = await browser.newContext();
    try {
      const opPage = await opCtx.newPage();
      await opPage.addInitScript((tok) => {
        (window as unknown as { __DEVICE_TOKEN__?: string }).__DEVICE_TOKEN__ =
          tok;
      }, deviceToken);

      await loginUser(opPage, OPERARIO_USER);
      await opPage.click('button[data-testid="nav-operator"]');
      await opPage.waitForSelector('div[data-testid="operator-station-page"]', {
        timeout: 15000,
      });

      await expect(
        opPage.locator('h1[data-testid="station-workstation-title"]'),
      ).toContainText(wsCode);
      await expect(
        opPage.locator('span[data-testid="station-machine-assigned"]'),
      ).toContainText(machineCode);

      // Iniciar Operación 1
      const op1Card = opPage
        .locator('[data-testid^="queue-card-"]')
        .filter({ hasText: op1Code });
      await expect(op1Card).toBeVisible({ timeout: 15000 });
      await op1Card.locator('button[data-testid^="start-btn-"]').click();

      await opPage.waitForSelector('div[data-testid="start-execution-modal"]');
      await opPage.click('button[data-testid="confirm-start-button"]');

      await expect(
        opPage.locator('span[data-testid="active-operation-code"]'),
      ).toHaveText(op1Code, { timeout: 15000 });

      // Registrar Parada (Downtime) y reanudar producción
      await opPage.click('button[data-testid="start-downtime-button"]');
      await opPage.waitForSelector('div[data-testid="start-downtime-modal"]');
      await opPage.click('button[data-testid="downtime-reason-select"]');
      const firstReasonOpt = opPage
        .locator('#downtime-reason-listbox button[role="option"]')
        .first();
      await expect(firstReasonOpt).toBeVisible({ timeout: 10000 });
      await firstReasonOpt.click();
      await opPage.fill(
        'textarea[data-testid="downtime-note-input"]',
        'Ajuste de herramienta E2E Fase 12',
      );
      await opPage.click('button[data-testid="confirm-downtime-button"]');

      await expect(
        opPage.locator('div[data-testid="active-downtime-banner"]'),
      ).toBeVisible({ timeout: 15000 });

      await opPage.click('button[data-testid="resume-production-button"]');
      await expect(
        opPage.locator('div[data-testid="active-downtime-banner"]'),
      ).toBeHidden({ timeout: 15000 });

      // Finalizar Operación 1
      await opPage.click('button[data-testid="finish-execution-button"]');
      await opPage.waitForSelector(
        'div[data-testid="complete-execution-modal"]',
      );
      await opPage.fill('input[data-testid="processed-qty-input"]', '10');
      await opPage.click('button[data-testid="confirm-complete-button"]');

      await expect(
        opPage.locator('div[data-testid="active-execution-card"]'),
      ).toBeHidden({ timeout: 15000 });

      await logoutUser(opPage);
    } finally {
      await opCtx.close();
    }

    // 4. Navegador — Supervisor Planta 2: programar next Operation (Operación 2 ahora READY)
    const supCtx2 = await browser.newContext();
    try {
      const supPage2 = await supCtx2.newPage();
      await loginUser(supPage2, SUPERVISOR_PL2_USER);
      await supPage2.click('button[data-testid="nav-planning"]');
      await supPage2.waitForSelector('div[data-testid="planning-board-page"]', {
        timeout: 15000,
      });
      await expect(
        supPage2.locator('select[data-testid="planning-plant-select"]'),
      ).toHaveValue(plant2Id, { timeout: 15000 });
      await supPage2.fill('input[data-testid="planning-date-input"]', today);

      const scheduleOp2Btn = supPage2.locator(
        `button[data-testid="schedule-btn-${op2Code}"]`,
      );
      await expect(scheduleOp2Btn).toBeVisible({ timeout: 15000 });
      await scheduleOp2Btn.click();

      await supPage2.waitForSelector(
        'select[data-testid="schedule-workstation-select"]',
      );
      await supPage2.selectOption(
        'select[data-testid="schedule-workstation-select"]',
        workstationId,
      );
      await supPage2.fill('input[data-testid="schedule-date-input"]', today);
      await supPage2.click('button[data-testid="submit-schedule-btn"]');

      await expect(
        supPage2.locator('div[data-testid="planning-feedback-banner"]'),
      ).toBeVisible({ timeout: 15000 });

      await logoutUser(supPage2);
    } finally {
      await supCtx2.close();
    }

    // 5. Navegador — Operario: ejecutar y finalizar next Operation (Operación 2)
    const opCtx2 = await browser.newContext();
    try {
      const opPage2 = await opCtx2.newPage();
      await opPage2.addInitScript((tok) => {
        (window as unknown as { __DEVICE_TOKEN__?: string }).__DEVICE_TOKEN__ =
          tok;
      }, deviceToken);

      await loginUser(opPage2, OPERARIO_USER);
      await opPage2.click('button[data-testid="nav-operator"]');
      await opPage2.waitForSelector(
        'div[data-testid="operator-station-page"]',
        { timeout: 15000 },
      );

      const op2Card = opPage2
        .locator('[data-testid^="queue-card-"]')
        .filter({ hasText: op2Code });
      await expect(op2Card).toBeVisible({ timeout: 15000 });
      await op2Card.locator('button[data-testid^="start-btn-"]').click();

      await opPage2.waitForSelector('div[data-testid="start-execution-modal"]');
      await opPage2.click('button[data-testid="confirm-start-button"]');

      await expect(
        opPage2.locator('span[data-testid="active-operation-code"]'),
      ).toHaveText(op2Code, { timeout: 15000 });

      await opPage2.click('button[data-testid="finish-execution-button"]');
      await opPage2.waitForSelector(
        'div[data-testid="complete-execution-modal"]',
      );
      await opPage2.fill('input[data-testid="processed-qty-input"]', '10');
      await opPage2.click('button[data-testid="confirm-complete-button"]');

      await expect(
        opPage2.locator('div[data-testid="active-execution-card"]'),
      ).toBeHidden({ timeout: 15000 });

      await logoutUser(opPage2);
    } finally {
      await opCtx2.close();
    }

    // 6. Navegador — Calidad (calidad.demo): Inspección -> Completar (APROBADO) -> Release
    const qualCtx = await browser.newContext();
    try {
      const qualPage = await qualCtx.newPage();
      await loginUser(qualPage, CALIDAD_USER);
      await qualPage.click('button[data-testid="nav-quality"]');
      await qualPage.waitForSelector('div[data-testid="quality-workspace"]', {
        timeout: 15000,
      });

      await qualPage.fill('input[data-testid="input-queue-search"]', hpCode);
      const hpQueueItem = qualPage
        .locator('[data-testid^="queue-item-"]')
        .filter({ hasText: hpCode });
      await expect(hpQueueItem).toBeVisible({ timeout: 15000 });
      const hpTestId = await hpQueueItem.getAttribute('data-testid');
      const hpId = hpTestId?.replace('queue-item-', '') || '';
      expect(hpId).toBeTruthy();
      await hpQueueItem.click();

      // Iniciar inspección y completarla con 10 conformes / 0 no conformes
      await qualPage.click('button[data-testid="btn-start-inspection"]');
      await qualPage.waitForSelector(
        'button[data-testid="btn-open-complete-modal"]',
        { timeout: 15000 },
      );
      await qualPage.click('button[data-testid="btn-open-complete-modal"]');

      await qualPage.fill('input[data-testid="input-inspected-qty"]', '10');
      await qualPage.fill('input[data-testid="input-conforming-qty"]', '10');
      await qualPage.fill('input[data-testid="input-nonconforming-qty"]', '0');
      await qualPage.fill(
        'textarea[data-testid="input-observations"]',
        'Inspección E2E aprobada sin defectos',
      );
      await qualPage.click(
        'button[data-testid="complete-inspection-submit-button"]',
      );

      // Liberar unidades conformes
      await qualPage.waitForSelector(
        'button[data-testid="btn-open-release-modal"]',
        { timeout: 15000 },
      );
      await qualPage.click('button[data-testid="btn-open-release-modal"]');
      await qualPage.fill(
        'textarea[data-testid="input-release-notes"]',
        'Liberación final E2E Fase 12',
      );
      await qualPage.click(
        'button[data-testid="release-inspection-submit-button"]',
      );

      // Al liberarse completamente, la HP sale de la cola pendiente de Calidad
      await expect(hpQueueItem).toBeHidden({ timeout: 15000 });

      const summaryRes = await qualPage.request.get(
        `/api/v1/quality/hps/${hpId}/summary`,
      );
      expect(summaryRes.ok()).toBeTruthy();
      const summary = (await summaryRes.json()) as {
        totalReleasedQty: number;
        qualityState: string;
      };
      expect(summary.totalReleasedQty).toBe(10);
      expect(summary.qualityState).toBe('RELEASED');

      await logoutUser(qualPage);
    } finally {
      await qualCtx.close();
    }
  });
});
