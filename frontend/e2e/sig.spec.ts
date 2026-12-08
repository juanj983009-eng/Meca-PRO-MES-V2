import { test, expect, Page } from '@playwright/test';

const SIG_USER = 'sig.demo';
const ADMIN_USER = 'admin.demo';
const SUPERVISOR_USER = 'supervisor.planta2';
const ALMACEN_USER = 'almacen.demo';
const PASSWORD = 'DemoTestSecret123!';
const CARLOS_WORKER_ID = '74f17154-f9b2-31ab-a21c-ed6b4deee2f7';

async function loginUser(page: Page, username: string) {
  await page.context().clearCookies();
  await page.goto('/');
  await page.waitForSelector('form[data-testid="login-form"]', {
    timeout: 10000,
  });
  await page.fill('input#username', username);
  await page.fill('input#password', PASSWORD);
  await page.click('button[data-testid="login-submit"]');
  // Wait until main layout is loaded
  await page.waitForSelector('nav[data-testid="main-navigation"]', {
    timeout: 10000,
  });
}

async function navigateToSig(page: Page) {
  const sigNavBtn = page.locator('button[data-testid="nav-sig"]');
  await sigNavBtn.click();
  await page.waitForSelector('div[data-testid="sig-header"]', {
    timeout: 10000,
  });
}

test.describe('Meca-PRO MES — Phase 9 SIG Real Browser E2E', () => {
  test('01. Authentication & Navigation to SIG Workspace', async ({ page }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // Verify Title and Subtitle
    await expect(
      page.locator('h1[data-testid="sig-header-title"]'),
    ).toContainText('Sistema Integrado de Gestión (SIG)');

    // Verify 5 Subnav Tabs are present
    await expect(
      page.locator('button[data-testid="sig-tab-events"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid="sig-tab-actions"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid="sig-tab-iperc"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid="sig-tab-ppe"]'),
    ).toBeVisible();
    await expect(
      page.locator('button[data-testid="sig-tab-waste"]'),
    ).toBeVisible();
  });

  test('02. Safety Events & Corrective Actions Lifecycle (Negative 409 & Resolution)', async ({
    page,
  }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // 1. Register Event
    await page.click('button[data-testid="btn-open-create-event"]');
    await page.waitForSelector('form#create-sig-event-form');

    // Select Planta Mecanizado (PL-02) which has active areas
    const plantSelect = page.locator('select#event-plant');
    await plantSelect.selectOption({ label: 'Planta Mecanizado (PL-02)' });
    await page.waitForTimeout(300);

    const areaSelect = page.locator('select#event-area');
    await areaSelect.selectOption({ label: 'Torno y Fresa CNC (ARE-MEC-01)' });

    // Select incident type and severity
    await page.selectOption('select#event-type', 'INCIDENT');
    await page.selectOption('select#event-severity', 'HIGH');

    const eventTitle = `Derrame Refrigerante CNC-${Date.now().toString().slice(-4)}`;
    await page.fill('input#event-title', eventTitle);
    await page.fill(
      'textarea#event-description',
      'Fuga menor de refrigerante por acople defectuoso en torno.',
    );

    const nowLocal = new Date().toISOString().slice(0, 16);
    await page.fill('input#event-occurred-at', nowLocal);

    await page.click('button[data-testid="submit-create-event"]');
    await page.waitForSelector('form#create-sig-event-form', {
      state: 'detached',
      timeout: 5000,
    });

    // Verify event in table
    const eventRow = page.locator(`tr:has-text("${eventTitle}")`);
    await expect(eventRow).toBeVisible();
    await expect(
      eventRow.locator('span[data-raw-status="REPORTED"]'),
    ).toBeVisible();

    // Extract event ID from row
    const eventCodeCell = eventRow.locator('td[data-testid="cell-event-code"]');
    const eventCode = await eventCodeCell.getAttribute('title');
    expect(eventCode).toBeTruthy();

    // 2. View Detail Modal
    await page.click(`button[data-testid="btn-view-event-${eventCode}"]`);
    await page.waitForSelector('div[data-testid="modal-backdrop"]');
    await expect(
      page.locator('div[data-testid="modal-backdrop"]'),
    ).toContainText(eventTitle);
    await page.click('button[aria-label="Cerrar modal"]');
    await page.waitForSelector('div[data-testid="modal-backdrop"]', {
      state: 'detached',
    });

    // 3. Start Investigation
    await page.click(
      `button[data-testid="btn-start-investigation-${eventCode}"]`,
    );
    await expect(
      eventRow.locator('span[data-raw-status="UNDER_INVESTIGATION"]'),
    ).toBeVisible();

    // 4. Require Actions
    await page.click(`button[data-testid="btn-require-actions-${eventCode}"]`);
    await page.waitForSelector('form#require-actions-sig-event-form');
    await page.fill(
      'textarea#investigation-notes',
      'Causa raíz: Fatiga térmica en sello de nitrilo. Se requiere reemplazo.',
    );
    await page.click('button[data-testid="submit-require-actions"]');
    await page.waitForSelector('form#require-actions-sig-event-form', {
      state: 'detached',
    });
    await expect(
      eventRow.locator('span[data-raw-status="ACTIONS_PENDING"]'),
    ).toBeVisible();

    // 5. Create Corrective Action
    await page.click(`button[data-testid="btn-add-action-${eventCode}"]`);
    await page.waitForSelector('form#create-sig-action-form');
    const actionDesc = `Reemplazar manguera y sello-${Date.now().toString().slice(-4)}`;
    await page.fill('textarea#action-description', actionDesc);
    await page.fill('input#action-due-date', '2026-11-15');
    await page.click('button[data-testid="submit-create-action"]');
    await page.waitForSelector('form#create-sig-action-form', {
      state: 'detached',
    });

    // 6. Test Negative Conflict (409): Attempt to close event while action is pending!
    await page.click(`button[data-testid="btn-close-event-${eventCode}"]`);
    await page.waitForSelector('form#close-sig-event-form');
    await page.fill('textarea#closure-notes', 'Intento de cierre prematuro.');
    await page.click('button[data-testid="submit-close-event"]');

    // Expect error banner displaying 409 Conflict rejection!
    const closeErrorBanner = page.locator(
      'div[data-testid="close-event-error"]',
    );
    await expect(closeErrorBanner).toBeVisible({ timeout: 5000 });
    await expect(closeErrorBanner).toContainText(
      'unresolved or unverified actions',
    );
    // Dismiss close modal
    await page.click('button:has-text("Cancelar")');
    await page.waitForSelector('form#close-sig-event-form', {
      state: 'detached',
    });

    // 7. Progress Action in Actions Tab
    await page.click('button[data-testid="sig-tab-actions"]');
    await page.waitForSelector('table[data-testid="actions-table"]');

    const actionRow = page.locator(`tr:has-text("${actionDesc}")`);
    await expect(actionRow).toBeVisible();
    await expect(
      actionRow.locator('span[data-raw-status="PENDING"]'),
    ).toBeVisible();

    const actionCodeCell = actionRow.locator(
      'td[data-testid="cell-action-code"]',
    );
    const actionCode = await actionCodeCell.getAttribute('title');
    expect(actionCode).toBeTruthy();

    // Start Action
    await page.click(`button[data-testid="btn-start-action-${actionCode}"]`);
    await expect(
      actionRow.locator('span[data-raw-status="IN_PROGRESS"]'),
    ).toBeVisible();

    // Complete Action
    await page.click(`button[data-testid="btn-complete-action-${actionCode}"]`);
    await page.waitForSelector('form#complete-sig-action-form');
    await page.click('button[data-testid="submit-complete-action"]');
    await page.waitForSelector('form#complete-sig-action-form', {
      state: 'detached',
    });
    await expect(
      actionRow.locator('span[data-raw-status="COMPLETED"]'),
    ).toBeVisible();

    // Verify Action (SIG_CERRAR)
    await page.click(`button[data-testid="btn-verify-action-${actionCode}"]`);
    await page.waitForSelector('form#verify-sig-action-form');
    await page.fill(
      'textarea#verification-notes',
      'Eficacia verificada por Oficial SIG.',
    );
    await page.click('button[data-testid="submit-verify-action"]');
    await page.waitForSelector('form#verify-sig-action-form', {
      state: 'detached',
    });
    await expect(
      actionRow.locator('span[data-raw-status="VERIFIED"]'),
    ).toBeVisible();

    // 8. Close Event Now That Actions Are Verified
    await page.click('button[data-testid="sig-tab-events"]');
    await page.waitForSelector('table[data-testid="events-table"]');

    await page.click(`button[data-testid="btn-close-event-${eventCode}"]`);
    await page.waitForSelector('form#close-sig-event-form');
    await page.fill(
      'textarea#closure-notes',
      'Evento cerrado con todas las acciones verificadas.',
    );
    await page.click('button[data-testid="submit-close-event"]');
    await page.waitForSelector('form#close-sig-event-form', {
      state: 'detached',
    });

    // Confirm status CLOSED
    await expect(
      eventRow.locator('span[data-raw-status="CLOSED"]'),
    ).toBeVisible();
  });

  test('03. Safety Events Dismissal in Independent Scenario', async ({
    page,
  }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // Register second event for dismissal
    await page.click('button[data-testid="btn-open-create-event"]');
    await page.waitForSelector('form#create-sig-event-form');

    const plantSelect = page.locator('select#event-plant');
    await plantSelect.selectOption({ label: 'Planta Mecanizado (PL-02)' });
    await page.waitForTimeout(300);

    const areaSelect = page.locator('select#event-area');
    await areaSelect.selectOption({ label: 'Torno y Fresa CNC (ARE-MEC-01)' });

    await page.selectOption('select#event-type', 'UNSAFE_ACT');
    await page.selectOption('select#event-severity', 'LOW');

    const eventTitle = `Falsa Alarma Sensor-${Date.now().toString().slice(-4)}`;
    await page.fill('input#event-title', eventTitle);
    await page.fill(
      'textarea#event-description',
      'Alarma disparada por vapor de agua.',
    );
    const nowLocal = new Date().toISOString().slice(0, 16);
    await page.fill('input#event-occurred-at', nowLocal);

    await page.click('button[data-testid="submit-create-event"]');
    await page.waitForSelector('form#create-sig-event-form', {
      state: 'detached',
    });

    const eventRow = page.locator(`tr:has-text("${eventTitle}")`);
    await expect(eventRow).toBeVisible();

    const eventCodeCell = eventRow.locator('td[data-testid="cell-event-code"]');
    const eventCode = await eventCodeCell.getAttribute('title');

    // Dismiss Event
    await page.click(`button[data-testid="btn-dismiss-event-${eventCode}"]`);
    await page.waitForSelector('form#dismiss-sig-event-form');
    await page.fill(
      'textarea#dismiss-reason',
      'Desestimado por comprobación técnica de falsa alarma.',
    );
    await page.click('button[data-testid="submit-dismiss-event"]');
    await page.waitForSelector('form#dismiss-sig-event-form', {
      state: 'detached',
    });

    await expect(
      eventRow.locator('span[data-raw-status="DISMISSED"]'),
    ).toBeVisible();
  });

  test('04. IPERC Matrix: Draft, 4-Level Authoritative Scoring, Activation & Supersedence', async ({
    page,
  }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // Switch to IPERC tab
    await page.click('button[data-testid="sig-tab-iperc"]');
    await page.waitForSelector('table[data-testid="iperc-assessments-table"]');

    // 1. Create Draft Matrix
    await page.click('button[data-testid="btn-create-iperc-tab"]');
    await page.waitForSelector('form#create-sig-iperc-form');

    const ipercCode = `IPERC-${Date.now().toString().slice(-4)}`;
    await page.fill('input#iperc-code', ipercCode);
    await page.fill('input#iperc-name', 'Matriz de Riesgos Mecanizado CNC');

    // Select Planta Mecanizado (PL-02) and Torno CNC
    const plantSelect = page.locator('select#iperc-plant');
    await plantSelect.selectOption({ label: 'Planta Mecanizado (PL-02)' });
    await page.waitForTimeout(300);

    const areaSelect = page.locator('select#iperc-area');
    await areaSelect.selectOption({ label: 'Torno y Fresa CNC (ARE-MEC-01)' });

    await page.click('button[data-testid="submit-create-iperc"]');
    await page.waitForSelector('form#create-sig-iperc-form', {
      state: 'detached',
    });

    // Verify matrix in table
    const matrixRow = page.locator(`tr:has-text("${ipercCode}")`);
    await expect(matrixRow).toBeVisible();
    await expect(
      matrixRow.locator('span[data-raw-status="DRAFT"]'),
    ).toBeVisible();
    await expect(matrixRow).toContainText('Rev 1');

    // Extract assessment ID
    const selectBtn = matrixRow.locator(
      'button:has-text("Ver Matriz"), button:has-text("Viendo Matriz")',
    );
    await selectBtn.click();
    await page.waitForSelector('div[data-testid="iperc-matrix-details"]');

    // 2. Add Hazard Item with Probability=3, Severity=4 -> Score=12 (HIGH)
    await page.click(
      'button[data-testid="btn-add-iperc-item"], button[data-testid="btn-add-first-iperc-item"]',
    );
    await page.waitForSelector('form#add-iperc-item-form');

    await page.fill('input#item-process', 'Torneado de ejes');
    await page.fill('input#item-activity', 'Mecanizado de desbaste pesado');
    await page.fill(
      'textarea#item-hazard',
      'Proyección de virutas incandescentes',
    );
    await page.fill(
      'textarea#item-risk',
      'Quemaduras cutáneas y trauma ocular',
    );
    await page.fill(
      'textarea#item-controls',
      'Guardas de policarbonato y careta facial',
    );

    await page.selectOption('select#item-prob', '3');
    await page.selectOption('select#item-sev', '4');

    // Confirm that frontend shows the 4-level Meca-PRO scoring band (Score 12 = HIGH -> Alto)
    const previewBox = page.locator('div[data-testid="iperc-preview-box"]');
    await expect(previewBox).toContainText('12');
    await expect(
      page.locator('[data-testid="iperc-score-preview"]'),
    ).toContainText('Alto');

    await page.click('button[data-testid="submit-add-iperc-item"]');
    await page.waitForSelector('form#add-iperc-item-form', {
      state: 'detached',
    });

    // Verify hazard item appears in table
    await expect(
      page.locator('table[data-testid="iperc-items-table"]'),
    ).toContainText('Proyección de virutas incandescentes');
    await expect(
      page
        .locator('table[data-testid="iperc-items-table"]')
        .locator('[data-testid="cell-risk-level"]'),
    ).toContainText('Alto');

    // 3. Activate Matrix (SIG_CERRAR)
    const activateBtn = matrixRow.locator(
      'button[data-testid^="btn-activate-iperc-"]',
    );
    await activateBtn.click();
    await page.waitForSelector('form#activate-sig-iperc-form');
    await page.click('button[data-testid="submit-activate-iperc"]');
    await page.waitForSelector('form#activate-sig-iperc-form', {
      state: 'detached',
    });

    await expect(
      matrixRow.locator('span[data-raw-status="ACTIVE"]'),
    ).toBeVisible();

    // 4. Create Revision
    const revisionBtn = matrixRow.locator(
      'button[data-testid^="btn-revision-iperc-"]',
    );
    await revisionBtn.click();
    await page.waitForTimeout(1000);

    // Verify new Rev 2 matrix appears in DRAFT
    const rev2Row = page
      .locator(`tr:has-text("${ipercCode}")`)
      .filter({ hasText: 'Rev 2' });
    await expect(rev2Row).toBeVisible();
    await expect(
      rev2Row.locator('span[data-raw-status="DRAFT"]'),
    ).toBeVisible();

    // 5. Activate Rev 2 -> Rev 1 becomes SUPERSEDED
    const activateRev2Btn = rev2Row.locator(
      'button[data-testid^="btn-activate-iperc-"]',
    );
    await activateRev2Btn.click();
    await page.waitForSelector('form#activate-sig-iperc-form');
    await page.click('button[data-testid="submit-activate-iperc"]');
    await page.waitForSelector('form#activate-sig-iperc-form', {
      state: 'detached',
    });

    await expect(
      rev2Row.locator('span[data-raw-status="ACTIVE"]'),
    ).toBeVisible();

    // Rev 1 should now be SUPERSEDED
    const rev1Row = page
      .locator(`tr:has-text("${ipercCode}")`)
      .filter({ hasText: 'Rev 1' });
    await expect(
      rev1Row.locator('span[data-raw-status="SUPERSEDED"]'),
    ).toBeVisible();
  });

  test('05. PPE & Warehouse Orchestration: Stock Check, Delivery, Return & Replacement', async ({
    page,
  }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // Switch to PPE tab
    await page.click('button[data-testid="sig-tab-ppe"]');
    await page.waitForSelector('div[data-testid="ppe-tab"]');

    // Switch to definitions subview to check catalog
    await page.click('button[data-testid="subview-ppe-definitions"]');
    await page.waitForSelector('table[data-testid="ppe-definitions-table"]');
    await expect(
      page.locator('table[data-testid="ppe-definitions-table"]'),
    ).not.toContainText('Cargando');

    // 1. Create PPE Definition in Catalog for Casco (ITEM-EPP-001) if not already existing
    const existingDef = page.locator(
      'table[data-testid="ppe-definitions-table"] tr:has-text("ITEM-EPP-001")',
    );
    if ((await existingDef.count()) === 0) {
      await page.click('button[data-testid="btn-create-ppe-def-subview"]');
      await page.waitForSelector('form#create-sig-ppe-def-form');

      const ppeItemSelect = page.locator('select#ppe-item');
      await ppeItemSelect.selectOption({
        label: 'ITEM-EPP-001 — Casco de Seguridad Industrial (UND)',
      });
      await page.fill('input#ppe-lifespan', '180');
      await page.check('input[data-testid="checkbox-ppe-return"]');

      await page.click('button[data-testid="submit-create-ppe-def"]');
      await page.waitForSelector('form#create-sig-ppe-def-form', {
        state: 'detached',
      });
    }

    // Verify definition in catalog table
    await expect(
      page.locator('table[data-testid="ppe-definitions-table"]'),
    ).toContainText('ITEM-EPP-001');

    // 2. Deliver PPE to Worker (Carlos Mendoza)
    await page.click('button[data-testid="subview-ppe-assignments"]');
    await page.waitForSelector('table[data-testid="ppe-assignments-table"]');

    await page.click('button[data-testid="btn-deliver-ppe-subview"]');
    await page.waitForSelector('form#deliver-sig-ppe-form');

    await page.selectOption('select#deliver-def', {
      label: 'ITEM-EPP-001 - Casco de Seguridad Industrial',
    });
    await page.fill('input#deliver-worker', CARLOS_WORKER_ID);
    await page.selectOption('select#deliver-loc', {
      label: 'LOC-EPP-01 (Estantería EPP Principal)',
    });
    await page.fill('input#deliver-qty', '2');
    await page.fill(
      'textarea#deliver-notes',
      'Entrega para inicio de operaciones en torno.',
    );

    await page.click('button[data-testid="submit-deliver-ppe"]');
    await page.waitForSelector('form#deliver-sig-ppe-form', {
      state: 'detached',
    });

    // Verify assignment in custody table
    const assignmentRow = page
      .locator('table[data-testid="ppe-assignments-table"] tbody tr')
      .filter({ has: page.locator('span[data-raw-status="ACTIVE"]') })
      .first();
    await expect(assignmentRow).toBeVisible();
    await expect(
      assignmentRow.locator('span[data-raw-status="ACTIVE"]'),
    ).toBeVisible();
    await expect(assignmentRow).toContainText('2');

    const assignCodeCell = assignmentRow.locator(
      'td[data-testid="cell-ppe-assignment-code"]',
    );
    const assignCode = await assignCodeCell.getAttribute('title');

    // 3. Return PPE (Devolución without auto-restock per ADR-012)
    await page.click(`button[data-testid="btn-return-ppe-${assignCode}"]`);
    await page.waitForTimeout(1000);

    const returnedRow = page.locator(
      `tr[data-testid="ppe-assignment-row-${assignCode}"]`,
    );
    await expect(
      returnedRow.locator('span[data-raw-status="RETURNED"]'),
    ).toBeVisible();

    // 4. Deliver a new PPE and test Replacement
    await page.click('button[data-testid="btn-deliver-ppe-subview"]');
    await page.waitForSelector('form#deliver-sig-ppe-form');
    await page.selectOption('select#deliver-def', {
      label: 'ITEM-EPP-001 - Casco de Seguridad Industrial',
    });
    await page.fill('input#deliver-worker', CARLOS_WORKER_ID);
    await page.selectOption('select#deliver-loc', {
      label: 'LOC-EPP-01 (Estantería EPP Principal)',
    });
    await page.fill('input#deliver-qty', '1');
    await page.click('button[data-testid="submit-deliver-ppe"]');
    await page.waitForSelector('form#deliver-sig-ppe-form', {
      state: 'detached',
    });

    const activeAssignRow = page
      .locator('table[data-testid="ppe-assignments-table"] tbody tr')
      .filter({ has: page.locator('span[data-raw-status="ACTIVE"]') })
      .first();
    await expect(activeAssignRow).toBeVisible();
    const activeCode = await activeAssignRow
      .locator('td[data-testid="cell-ppe-assignment-code"]')
      .getAttribute('title');

    // Replace PPE
    await page.click(`button[data-testid="btn-replace-ppe-${activeCode}"]`);
    await page.waitForSelector('form#replace-sig-ppe-form');
    await page.fill(
      'input#replace-reason',
      'Barbiquejo roto durante desmontaje de pieza.',
    );
    await page.selectOption('select#replace-loc', {
      label: 'LOC-EPP-01 (Estantería EPP Principal)',
    });
    await page.click('button[data-testid="submit-replace-ppe"]');
    await page.waitForSelector('form#replace-sig-ppe-form', {
      state: 'detached',
    });

    // The replaced assignment is now REPLACED
    await expect(
      page
        .locator(`tr[data-testid="ppe-assignment-row-${activeCode}"]`)
        .locator('span[data-raw-status="REPLACED"]'),
    ).toBeVisible();
  });

  test('06. Waste Management: Type Creation, Record, Disposal & Cancellation', async ({
    page,
  }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // Switch to Waste tab
    await page.click('button[data-testid="sig-tab-waste"]');
    await page.waitForSelector('div[data-testid="waste-tab"]');

    // Switch to types subview to create waste type
    await page.click('button[data-testid="subview-waste-types"]');
    await page.waitForSelector('table[data-testid="waste-types-table"]');

    // 1. Create Waste Type
    await page.click('button[data-testid="btn-create-waste-type-subview"]');
    await page.waitForSelector('form#create-sig-waste-type-form');

    const wasteCode = `RES-${Date.now().toString().slice(-4)}`;
    await page.fill('input#waste-type-code', wasteCode);
    await page.fill('input#waste-type-name', 'Refrigerante Soluble Usado');
    await page.fill('input#waste-type-uom', 'LT');
    await page.check('input[data-testid="checkbox-waste-hazardous"]');

    await page.click('button[data-testid="submit-create-waste-type"]');
    await page.waitForSelector('form#create-sig-waste-type-form', {
      state: 'detached',
    });

    // Verify in catalog table
    await expect(
      page.locator('table[data-testid="waste-types-table"]'),
    ).toContainText(wasteCode);
    await expect(
      page.locator('table[data-testid="waste-types-table"]'),
    ).toContainText('PELIGROSO');

    // Switch to records subview
    await page.click('button[data-testid="subview-waste-records"]');
    await page.waitForSelector('table[data-testid="waste-records-table"]');

    // 2. Record Waste Generation
    await page.click('button[data-testid="btn-record-waste-subview"]');
    await page.waitForSelector('form#record-sig-waste-form');

    const wasteOptionVal = await page
      .locator(`select#waste-type-select option:has-text("${wasteCode}")`)
      .getAttribute('value');
    await page
      .locator('select#waste-type-select')
      .selectOption(wasteOptionVal!);

    const plantSelect = page.locator('select#waste-plant');
    await plantSelect.selectOption({ label: 'Planta Mecanizado (PL-02)' });
    await page.waitForTimeout(300);

    const areaSelect = page.locator('select#waste-area');
    await areaSelect.selectOption({ label: 'Torno y Fresa CNC (ARE-MEC-01)' });

    const uniqueQty = `${Math.floor(Math.random() * 800 + 100)}`;
    await page.fill('input#waste-qty', uniqueQty);
    await page.fill(
      'textarea#waste-notes',
      'Purgado de tanque de torno CNC 01',
    );

    await page.click('button[data-testid="submit-record-waste"]');
    await page.waitForSelector('form#record-sig-waste-form', {
      state: 'detached',
    });

    // Verify in records table
    const wasteRecordRow = page
      .locator(
        `table[data-testid="waste-records-table"] tr:has-text("${uniqueQty}")`,
      )
      .first();
    await expect(wasteRecordRow).toBeVisible();
    await expect(
      wasteRecordRow.locator('span[data-raw-status="GENERATED"]'),
    ).toBeVisible();

    const recordCode = await wasteRecordRow
      .locator('td[data-testid="cell-waste-record-code"]')
      .getAttribute('title');

    // 3. Dispose Waste Record (Terminal State: DISPOSED)
    await page.click(`button[data-testid="btn-dispose-waste-${recordCode}"]`);
    await page.waitForSelector('form#dispose-sig-waste-form');
    await page.click('button[data-testid="submit-dispose-waste"]');
    await page.waitForSelector('form#dispose-sig-waste-form', {
      state: 'detached',
    });

    await expect(
      wasteRecordRow.locator('span[data-raw-status="DISPOSED"]'),
    ).toBeVisible();

    // 4. Record a second waste and Cancel it with reason (Terminal State: CANCELLED)
    await page.click('button[data-testid="btn-record-waste-subview"]');
    await page.waitForSelector('form#record-sig-waste-form');
    await page
      .locator('select#waste-type-select')
      .selectOption(wasteOptionVal!);
    await page.selectOption('select#waste-plant', {
      label: 'Planta Mecanizado (PL-02)',
    });
    await page.waitForTimeout(300);
    await page.selectOption('select#waste-area', {
      label: 'Torno y Fresa CNC (ARE-MEC-01)',
    });
    const cancelQty = `${Math.floor(Math.random() * 80 + 10)}`;
    await page.fill('input#waste-qty', cancelQty);
    await page.click('button[data-testid="submit-record-waste"]');
    await page.waitForSelector('form#record-sig-waste-form', {
      state: 'detached',
    });

    const cancelRecordRow = page
      .locator(
        `table[data-testid="waste-records-table"] tr:has-text("${cancelQty}")`,
      )
      .first();
    await expect(cancelRecordRow).toBeVisible();
    const cancelCode = await cancelRecordRow
      .locator('td[data-testid="cell-waste-record-code"]')
      .getAttribute('title');

    await page.click(`button[data-testid="btn-cancel-waste-${cancelCode}"]`);
    await page.waitForSelector('form#cancel-sig-waste-form');
    await page.fill(
      'textarea#cancel-waste-reason',
      'Pesaje erróneo registrado por duplicado.',
    );
    await page.click('button[data-testid="submit-cancel-waste"]');
    await page.waitForSelector('form#cancel-sig-waste-form', {
      state: 'detached',
    });

    await expect(
      cancelRecordRow.locator('span[data-raw-status="CANCELLED"]'),
    ).toBeVisible();
  });

  test('07. Browser Security, RBAC Matrix & Operational Bypass Audit', async ({
    page,
  }) => {
    // 1. Audit ADMINISTRADOR: Must NOT have operational bypass in SIG
    await loginUser(page, ADMIN_USER);
    await navigateToSig(page);

    // Can register events (SIG_EVENTO_REGISTRAR)
    await expect(
      page.locator('button[data-testid="btn-open-create-event"]'),
    ).toBeVisible();

    // CANNOT see or trigger investigation / close / actions management
    await expect(
      page.locator('button[data-testid^="btn-start-investigation-"]'),
    ).toHaveCount(0);
    await expect(
      page.locator('button[data-testid^="btn-close-event-"]'),
    ).toHaveCount(0);

    // Switch to IPERC tab: CANNOT create draft matrices or activate
    await page.click('button[data-testid="sig-tab-iperc"]');
    await expect(
      page.locator('button[data-testid="btn-create-iperc-tab"]'),
    ).toHaveCount(0);
    await expect(
      page.locator('button[data-testid^="btn-activate-iperc-"]'),
    ).toHaveCount(0);

    // Switch to PPE tab: CANNOT deliver PPE
    await page.click('button[data-testid="sig-tab-ppe"]');
    await expect(
      page.locator('button[data-testid="btn-open-deliver-ppe"]'),
    ).toHaveCount(0);

    // Switch to Waste tab: CANNOT record or dispose waste
    await page.click('button[data-testid="sig-tab-waste"]');
    await expect(
      page.locator('button[data-testid="btn-open-record-waste"]'),
    ).toHaveCount(0);

    // 2. Audit SUPERVISOR: Has SIG_EVENTO_GESTIONAR, but lacks SIG_CERRAR & SIG_IPERC_GESTIONAR
    await loginUser(page, SUPERVISOR_USER);
    await navigateToSig(page);

    // In events: CANNOT close events (lacks SIG_CERRAR)
    await expect(
      page.locator('button[data-testid^="btn-close-event-"]'),
    ).toHaveCount(0);

    // In IPERC: CANNOT activate matrices (lacks SIG_CERRAR)
    await page.click('button[data-testid="sig-tab-iperc"]');
    await expect(
      page.locator('button[data-testid^="btn-activate-iperc-"]'),
    ).toHaveCount(0);

    // 3. Audit ALMACEN: Has SIG_VER only, CANNOT deliver PPE in SIG
    await loginUser(page, ALMACEN_USER);
    await navigateToSig(page);
    await page.click('button[data-testid="sig-tab-ppe"]');
    await expect(
      page.locator('button[data-testid="btn-open-deliver-ppe"]'),
    ).toHaveCount(0);
  });

  test('08. Responsive Layout & Visual Polish (1440px, 768px, 375px)', async ({
    page,
  }) => {
    await loginUser(page, SIG_USER);
    await navigateToSig(page);

    // 1. Desktop 1440px
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.waitForTimeout(500);
    await page.screenshot({
      path: '../docs-meca/screenshots/sig-desktop-1440.png',
      fullPage: true,
    });

    // 2. Tablet 768px
    await page.setViewportSize({ width: 768, height: 1024 });
    await page.waitForTimeout(500);
    // Check horizontal overflow
    const hasHorizontalScroll768 = await page.evaluate(
      () =>
        document.documentElement.scrollWidth >
        document.documentElement.clientWidth,
    );
    expect(hasHorizontalScroll768).toBeFalsy();
    await page.screenshot({
      path: '../docs-meca/screenshots/sig-tablet-768.png',
      fullPage: true,
    });

    // 3. Mobile 375px
    await page.setViewportSize({ width: 375, height: 667 });
    await page.waitForTimeout(500);
    const hasHorizontalScroll375 = await page.evaluate(
      () =>
        document.documentElement.scrollWidth >
        document.documentElement.clientWidth,
    );
    expect(hasHorizontalScroll375).toBeFalsy();
    await page.screenshot({
      path: '../docs-meca/screenshots/sig-mobile-375.png',
      fullPage: true,
    });
  });
});
