import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { chromium } from 'playwright';

const BASE_URL = process.env.DEMO_URL || 'https://footwear-shop-management.vercel.app';
const OUT_DIR = path.resolve('demo-videos');
const RAW_DIR = path.join(OUT_DIR, 'raw');
const WEBM_OUT = path.join(OUT_DIR, 'footwear-shop-walkthrough.webm');
const MP4_OUT = path.join(OUT_DIR, 'footwear-shop-walkthrough.mp4');

fs.mkdirSync(RAW_DIR, { recursive: true });
for (const f of fs.readdirSync(RAW_DIR)) {
  fs.rmSync(path.join(RAW_DIR, f), { force: true });
}

const ts = new Date().toISOString().replace(/[-:TZ.]/g, '').slice(8, 14);
const ownerEmail = `vaibhav.patil.${ts}@patilfootwear.in`;

const pause = (ms = 1200) => new Promise((r) => setTimeout(r, ms));
const timestamps = [];
const t0 = Date.now();
const mark = (label) => {
  const sec = Math.floor((Date.now() - t0) / 1000);
  const mm = String(Math.floor(sec / 60)).padStart(2, '0');
  const ss = String(sec % 60).padStart(2, '0');
  const entry = `${mm}:${ss} — ${label}`;
  timestamps.push(entry);
  console.log(`[DEMO] ${entry}`);
};

async function run() {
  const browser = await chromium.launch({ headless: true, slowMo: 80 });
  const context = await browser.newContext({
    viewport: { width: 1280, height: 720 },
    recordVideo: { dir: RAW_DIR, size: { width: 1280, height: 720 } },
    acceptDownloads: true,
  });
  const page = await context.newPage();
  page.on('response', async (res) => {
    if (res.url().includes('/api/') && res.status() >= 400) {
      const txt = await res.text().catch(() => '');
      console.warn(`[API ${res.status()}] ${res.url()} -> ${txt.slice(0, 200)}`);
    }
  });

  try {
    // Step 1: Open App & Register Shop
    mark('Open FootwearSaaS Login & Register Patil Footwear & Sports');
    await page.goto(BASE_URL, { waitUntil: 'networkidle', timeout: 60000 });
    await pause(1200);

    await page.getByRole('button', { name: /^Register$/i }).click();
    await pause(600);

    await page.getByPlaceholder(/Shri Ganesh Footwear/i).fill(`Patil Footwear & Sports ${ts.slice(-3)}`);
    await page.getByPlaceholder(/Rajesh Sharma/i).fill('Vaibhav Patil');
    await page.getByPlaceholder(/9822012345/i).fill('9822012345');
    await page.getByPlaceholder(/Pune/i).fill('Pune');
    await page.getByPlaceholder(/Maharashtra/i).fill('Maharashtra');
    await page.getByPlaceholder(/owner@yourshop\.in/i).fill(ownerEmail);
    const gstInput = page.getByPlaceholder(/27AAAPL1234C1ZV/i);
    if (await gstInput.isVisible().catch(() => false)) {
      await gstInput.fill('27AAAPL1234C1ZV');
    }
    const pwdInputs = page.getByPlaceholder('••••••••••••');
    await pwdInputs.nth(0).fill('Patil@1234');
    await pwdInputs.nth(1).fill('Patil@1234');
    await pause(800);

    await page.getByRole('button', { name: /Register Shop & Start 7-Day Trial/i }).click();
    await page.locator('[data-testid="shop-owner-panel"]').waitFor({ state: 'visible', timeout: 150000 });
    await pause(1800);

    // Step 2: Settings (Store Profile, Bill Customization, License)
    mark('Open Settings: Store Profile, Bill Customization & License Key');
    await page.getByRole('button', { name: /^Settings$/i }).first().click();
    await pause(1500);

    const billTab = page.getByRole('button', { name: /Bill Customization/i });
    if (await billTab.isVisible().catch(() => false)) {
      await billTab.click();
      await pause(1800);
    }

    const licenseTab = page.getByRole('button', { name: /Subscription|License/i }).first();
    if (await licenseTab.isVisible().catch(() => false)) {
      await licenseTab.click();
      await pause(1800);
    }

    // Step 3: Footwear Catalog (Brands, Category, Products & Sizes)
    mark('Footwear Catalog: Create Brands, Category & Footwear Products with Sizes');
    await page.getByRole('button', { name: /Footwear Catalog/i }).click();
    await pause(1200);

    // Create Brands
    await page.getByRole('button', { name: /^Brands$/i }).click();
    await pause(800);
    for (const [bName, bCode] of [
      ['Paragon', 'PAR'],
      ['Campus', 'CMP'],
      ['Bata', 'BAT'],
    ]) {
      const addBrandBtn = page.getByRole('button', { name: /Add Brand|New Brand/i }).first();
      if (await addBrandBtn.isVisible().catch(() => false)) {
        await addBrandBtn.click();
        await pause(400);
      }
      const nameInput = page.locator('input[placeholder*="Nike"], input[placeholder*="Brand Name"]').first();
      const codeInput = page.locator('input[placeholder*="NIKE"], input[placeholder*="Code"]').first();
      if (await nameInput.isVisible().catch(() => false)) {
        await nameInput.fill(bName);
        if (await codeInput.isVisible().catch(() => false)) {
          await codeInput.fill(bCode);
        }
        await page.getByRole('button', { name: /Register Brand|Save Brand|Create Brand/i }).last().click();
        await page.locator('div.fixed.inset-0').waitFor({ state: 'detached', timeout: 15000 }).catch(() => {});
        await pause(400);
      }
    }

    // Create Category
    await page.getByRole('button', { name: /^Categories$/i }).click();
    await pause(800);
    const addCatBtn = page.getByRole('button', { name: /Add Category|New Category/i }).first();
    if (await addCatBtn.isVisible().catch(() => false)) {
      await addCatBtn.click();
      await pause(400);
    }
    const catNameInput = page.locator('input[placeholder*="Sneakers"], input[placeholder*="Category Name"]').first();
    if (await catNameInput.isVisible().catch(() => false)) {
      await catNameInput.fill('Footwear');
      await page.getByRole('button', { name: /Save Category|Create Category/i }).last().click();
      await page.locator('div.fixed.inset-0').waitFor({ state: 'detached', timeout: 15000 }).catch(() => {});
      await pause(500);
    }

    // Create Products + Variants
    await page.getByRole('button', { name: /Products/i }).first().click();
    await pause(1000);

    const productsToCreate = [
      { name: "Paragon Men's Formal Shoes", art: `PAR-FRM-${ts.slice(-3)}`, gender: 'MEN', size: '8', mrp: '999', sell: '899' },
      { name: 'Campus Running Shoes', art: `CMP-RUN-${ts.slice(-3)}`, gender: 'MEN', size: '8', mrp: '1699', sell: '1499' },
      { name: 'Bata Ladies Sandals', art: `BAT-SND-${ts.slice(-3)}`, gender: 'WOMEN', size: '6', mrp: '899', sell: '799' },
    ];

    for (const p of productsToCreate) {
      const addProdBtn = page.getByRole('button', { name: /Add Footwear|New Footwear|Create Article|Add Product/i }).first();
      if (!(await addProdBtn.isVisible().catch(() => false))) break;
      await addProdBtn.click();
      await pause(500);

      const modal = page.locator('div.fixed.inset-0');
      await modal.waitFor({ state: 'visible', timeout: 10000 });
      // Wait for async fetchActiveBrands() and fetchCategoryTree() to populate selects
      await page.waitForFunction(() => {
        const m = document.querySelector('div.fixed.inset-0');
        if (!m) return false;
        const selects = m.querySelectorAll('select');
        return selects.length >= 3 && selects[0].value !== '0' && selects[2].value !== '0';
      }, { timeout: 15000 }).catch(() => {});

      await modal.getByPlaceholder(/Air Max 90/i).fill(p.name);
      await modal.getByPlaceholder(/NK-AM90-2026/i).fill(p.art);
      const genderSel = modal.locator('select').nth(1);
      if (await genderSel.isVisible().catch(() => false)) {
        await genderSel.selectOption(p.gender).catch(() => {});
      }
      await modal.getByRole('button', { name: /Create Product|Create Article|Save Article|Save Product/i }).last().click();
      const closed = await modal.waitFor({ state: 'detached', timeout: 15000 }).then(() => true).catch(() => false);
      if (!closed) {
        const errTxt = await modal.locator('.bg-red-50').textContent().catch(() => '');
        console.warn('Product modal did not close:', errTxt);
        await modal.getByRole('button', { name: /^Cancel$/i }).click().catch(() => {});
        await modal.waitFor({ state: 'detached', timeout: 5000 }).catch(() => {});
      }
      await pause(700);

      // Add Variant / Size for newly created product
      const manageVarBtn = page.getByRole('button', { name: /Sizes|Variants/i }).first();
      if (await manageVarBtn.isVisible().catch(() => false)) {
        await manageVarBtn.click();
        await pause(600);
        const sizeInput = page.locator('input[placeholder*="e.g. 42"], input[placeholder*="Size Value"]').first();
        if (await sizeInput.isVisible().catch(() => false)) {
          await sizeInput.fill(p.size);
        }
        const colorInput = page.locator('input[placeholder*="Triple Black"], input[placeholder*="Color"]').first();
        if (await colorInput.isVisible().catch(() => false)) {
          await colorInput.fill('Black');
        }
        const autoSkuBtn = page.getByRole('button', { name: /^Auto$/i }).first();
        if (await autoSkuBtn.isVisible().catch(() => false)) {
          await autoSkuBtn.click();
        }
        const numInputs = page.locator('form input[type="number"]');
        if ((await numInputs.count()) >= 2) {
          await numInputs.nth(0).fill(p.sell);
          await numInputs.nth(1).fill(p.mrp);
        }
        const addVarBtn = page.getByRole('button', { name: /Save Variant|Add Size|Add Variant/i }).first();
        if (await addVarBtn.isVisible().catch(() => false)) {
          await addVarBtn.click();
          await pause(1200);
        }
        const modalCloseBtn = page.locator('div.fixed.inset-0').getByRole('button', { name: /^Close$/i }).last();
        if (await modalCloseBtn.isVisible().catch(() => false)) {
          await modalCloseBtn.click();
        } else {
          await page.locator('div.fixed.inset-0 button').first().click().catch(() => {});
        }
        await page.locator('div.fixed.inset-0').waitFor({ state: 'detached', timeout: 10000 }).catch(() => {});
        await pause(500);
      }
    }

    // Step 4: Purchases & GRN + Inventory check
    mark('Purchases & GRN: Create Supplier & Receive Stock into Inventory');
    await page.getByRole('button', { name: /Purchases & GRN/i }).click();
    await pause(1200);

    await page.getByRole('button', { name: /^Suppliers/i }).first().click();
    await pause(700);
    await page.getByPlaceholder(/SUP-01/i).fill(`SUP-${ts.slice(-3)}`);
    await page.getByPlaceholder(/Supplier Name/i).fill('Pune Footwear Distributors');
    await page.getByPlaceholder(/^Phone$/i).fill('9822098765');
    await page.getByRole('button', { name: /Save Supplier/i }).click();
    await page.getByText('Pune Footwear Distributors').first().waitFor({ state: 'visible', timeout: 15000 }).catch(() => {});
    await pause(800);

    const grnTab = page.getByRole('button', { name: /GRN Receipts|GRN \/ Stock-In|GRN Receiving|GRNs/i }).first();
    if (await grnTab.isVisible().catch(() => false)) {
      await grnTab.click();
      await pause(800);
      await page.waitForFunction(() => {
        const selects = Array.from(document.querySelectorAll('form select'));
        return selects.some((s) => s.options.length > 0 && s.value !== '');
      }, { timeout: 10000 }).catch(() => {});
      const qtyInput = page.locator('input[type="number"]').first();
      if (await qtyInput.isVisible().catch(() => false)) {
        await qtyInput.fill('20');
      }
      await page.getByPlaceholder(/Supplier Invoice/i).fill(`INV-SUP-${ts.slice(-3)}`);
      await page.getByRole('button', { name: /Receive GRN & Update Stock/i }).click();
      await page.getByText(/GRN received/i).first().waitFor({ state: 'visible', timeout: 15000 }).catch(() => {});
      await pause(1200);
    }

    await page.getByRole('button', { name: /Inventory & Stock/i }).click();
    await pause(1500);

    // Step 5: POS Billing (New Customer + Old Customer Live Dropdown)
    mark('POS Billing: First Sale (New Customer UPI) & Second Sale (Old Customer Dropdown)');
    await page.getByRole('button', { name: /POS Billing/i }).click();
    await pause(1500);

    // Bill 1: Add first available item
    const firstCard = page.locator('div.grid div.cursor-pointer').first();
    await firstCard.waitFor({ state: 'visible', timeout: 15000 }).catch(() => {});
    if (await firstCard.isVisible().catch(() => false)) {
      await firstCard.click();
      await pause(800);
      await page.getByPlaceholder('Customer Name').fill('Ramesh Kulkarni');
      await page.getByPlaceholder('Customer Phone').fill('9876543210');

      const upiBtn = page.getByRole('button', { name: /^UPI$/i }).first();
      if (await upiBtn.isVisible().catch(() => false)) {
        await upiBtn.click();
        await pause(400);
        const confirmChk = page.locator('input[type="checkbox"]').last();
        if (await confirmChk.isVisible().catch(() => false)) {
          await confirmChk.check();
        }
      }
      await page.getByRole('button', { name: /Complete Sale|Checkout|Pay/i }).last().click();
      await pause(2000);
      const closeReceiptBtn = page.getByRole('button', { name: /Close/i }).first();
      if (await closeReceiptBtn.isVisible().catch(() => false)) {
        await closeReceiptBtn.click();
        await pause(600);
      }
    }

    // Bill 2: Select existing customer via Old Customer Dropdown
    const secondCard = page.locator('div.grid div.cursor-pointer').first();
    if (await secondCard.isVisible().catch(() => false)) {
      await secondCard.click();
      await pause(800);
      const oldCustInput = page.getByPlaceholder(/Select old customer by Name or Mobile/i);
      if (await oldCustInput.isVisible().catch(() => false)) {
        await oldCustInput.click();
        await oldCustInput.fill('Ramesh');
        await pause(1000);
        const optionBtn = page.getByRole('button', { name: /Ramesh Kulkarni/i }).first();
        if (await optionBtn.isVisible().catch(() => false)) {
          await optionBtn.click();
          await pause(800);
        }
      }
      const cashBtn = page.getByRole('button', { name: /^CASH$/i }).first();
      if (await cashBtn.isVisible().catch(() => false)) {
        await cashBtn.click();
      }
      const cashInput = page.locator('input[placeholder*="Cash"], input[placeholder*="Tendered"]').first();
      if (await cashInput.isVisible().catch(() => false)) {
        await cashInput.fill('5000');
      }
      await page.getByRole('button', { name: /Complete Sale|Checkout|Pay/i }).last().click();
      await pause(2000);
      const closeReceiptBtn = page.getByRole('button', { name: /Close/i }).first();
      if (await closeReceiptBtn.isVisible().catch(() => false)) {
        await closeReceiptBtn.click();
        await pause(600);
      }
    }

    // Step 6: Dashboard, Sales, Reports & Cloud Backup
    mark('Shop Dashboard, Sales History, Reports & Cloud Backup');
    await page.getByRole('button', { name: /Shop Dashboard/i }).click();
    await pause(1800);

    await page.getByRole('button', { name: /Sales & Receipts/i }).click();
    await pause(1500);
    const detailsBtn = page.getByRole('button', { name: /Details/i }).first();
    if (await detailsBtn.isVisible().catch(() => false)) {
      await detailsBtn.click();
      await pause(1500);
      await page.getByRole('button', { name: /^Close$/i }).first().click().catch(() => {});
      await pause(500);
    }

    await page.getByRole('button', { name: /Reports & Analytics/i }).click();
    await pause(1800);

    await page.getByRole('button', { name: /^Settings$/i }).first().click();
    await pause(800);
    const backupTab = page.getByRole('button', { name: /Cloud Backup|Backup/i }).first();
    if (await backupTab.isVisible().catch(() => false)) {
      await backupTab.click();
      await pause(1800);
    }
    mark('Demo Walkthrough Complete');
  } finally {
    const video = page.video();
    await context.close();
    await browser.close();

    if (video) {
      const rawPath = await video.path();
      fs.copyFileSync(rawPath, WEBM_OUT);
      console.log(`Saved WebM video: ${WEBM_OUT} (${fs.statSync(WEBM_OUT).size} bytes)`);
      try {
        execFileSync('ffmpeg', ['-y', '-i', WEBM_OUT, '-c:v', 'libx264', '-pix_fmt', 'yuv420p', MP4_OUT], {
          stdio: 'inherit',
        });
        console.log(`Converted MP4 video: ${MP4_OUT} (${fs.statSync(MP4_OUT).size} bytes)`);
      } catch (e) {
        console.warn('ffmpeg MP4 conversion skipped/failed:', e.message);
      }
    }
    console.log('\nTIMESTAMPS:\n' + timestamps.join('\n'));
  }
}

run().catch((err) => {
  console.error(err);
  process.exit(1);
});
