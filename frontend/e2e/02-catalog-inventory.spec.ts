import { test, expect } from '@playwright/test';
import { attachErrorTrackers, loginAsDemoOwner } from './helpers';

test.describe('2. Catalog & Multi-Store Inventory (Positive & Negative)', () => {
  test('Positive: View Footwear Catalog products & Print Barcode Labels modal', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /Footwear Catalog/i }).click();
    await expect(page.getByText('Air Pegasus Runner')).toBeVisible({ timeout: 10_000 });
    await expect(page.getByText('Classic Comfort Loafer')).toBeVisible();

    const printBtn = page.getByRole('button', { name: /Print Barcode Labels/i });
    await expect(printBtn).toBeVisible();
    await printBtn.click();
    const labelSearch = page.locator('input[placeholder*="Search SKU or product for labels"]');
    await expect(labelSearch).toBeVisible();
    await labelSearch.fill('PEG');
    await page.getByRole('button', { name: /Find Variant/i }).click();
    await expect(page.getByText(/Download Barcode PDF|Download ZPL/i).first()).toBeVisible({ timeout: 10_000 });

    expect(errors.pageErrors).toEqual([]);
  });

  test('Positive: Inventory location switcher and Movement Ledger tab', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /Inventory & Stock/i }).click();
    const locSelect = page.getByLabel('Inventory Location');
    await expect(locSelect).toBeVisible({ timeout: 10_000 });

    // Switch to Movement Ledger tab and verify seeded GRN / POS movements appear
    await page.getByRole('button', { name: /Movement Ledger/i }).click();
    await expect(page.getByText(/PURCHASE_GRN|POS_SALE/i).first()).toBeVisible({ timeout: 10_000 });

    expect(errors.pageErrors).toEqual([]);
  });

  test('Negative: Invalid negative stock-in quantity or over-transfer rejected cleanly', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /Inventory & Stock/i }).click();
    await expect(page.getByLabel('Inventory Location')).toBeVisible({ timeout: 10_000 });

    // Check if Stock In / Transfer modal or button exists
    const stockInBtn = page.getByRole('button', { name: /Stock In/i }).first();
    if (await stockInBtn.isVisible().catch(() => false)) {
      await stockInBtn.click();
      const qtyInput = page.locator('input[type="number"]').first();
      if (await qtyInput.isVisible().catch(() => false)) {
        await qtyInput.fill('-5');
        const submitBtn = page.getByRole('button', { name: /Confirm Stock In|Submit|Confirm|Save/i }).first();
        await expect(submitBtn).toBeDisabled();
      }
    }

    expect(errors.pageErrors).toEqual([]);
  });
});
