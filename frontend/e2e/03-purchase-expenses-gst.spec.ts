import { test, expect } from '@playwright/test';
import { attachErrorTrackers, loginAsDemoOwner } from './helpers';

test.describe('3. Purchases, Returns, Expenses & GST (Positive & Negative)', () => {
  test('Positive: View Purchases, Suppliers, GRNs and open Supplier Ledger modal', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /Purchases & GRN/i }).click();
    await expect(page.getByText(/Purchases, Suppliers & GRN Receiving/i)).toBeVisible({ timeout: 10_000 });

    // Switch to Suppliers tab and open Ledger / Pay modal if available
    await page.getByRole('button', { name: /Suppliers/i }).click();
    const ledgerBtn = page.getByRole('button', { name: /Ledger \/ Pay/i }).first();
    if (await ledgerBtn.isVisible({ timeout: 5_000 }).catch(() => false)) {
      await ledgerBtn.click();
      await expect(page.getByText(/Supplier Ledger|Record Payment/i).first()).toBeVisible();
      const closeBtn = page.getByRole('button', { name: /Close/i }).first();
      if (await closeBtn.isVisible().catch(() => false)) await closeBtn.click();
    }

    expect(errors.pageErrors).toEqual([]);
  });

  test('Negative: Empty Purchase Return or negative Expense submission is blocked/handled cleanly', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    // 1. Purchase Return negative test: empty/exceeding stock return
    await page.getByRole('button', { name: /Purchases & GRN/i }).click();
    await page.getByRole('button', { name: /Purchase Returns/i }).click();
    const variantInput = page.locator('input[placeholder="Variant ID"]');
    if (await variantInput.isVisible().catch(() => false)) {
      await variantInput.fill('1');
    }
    const qtyInput = page.locator('input[placeholder="Return Qty"]');
    await expect(qtyInput).toBeVisible({ timeout: 10_000 });
    await qtyInput.fill('99999');
    await page.getByRole('button', { name: /Submit Purchase Return/i }).click();

    // Expect graceful error banner (insufficient stock / validation) without crash
    await expect(page.getByText(/Validation failed|insufficient|failed/i).first()).toBeVisible({ timeout: 10_000 });

    // 2. Expenses negative test: empty/zero amount
    await page.getByRole('button', { name: /^Expenses$/i }).click();
    const amountInput = page.locator('input[type="number"]').first();
    await expect(amountInput).toBeVisible({ timeout: 10_000 });
    await amountInput.fill('0');
    const addExpBtn = page.getByRole('button', { name: /Record Expense|Add Expense|Save Expense/i }).first();
    await addExpBtn.click();

    expect(errors.pageErrors).toEqual([]);
  });

  test('Positive: Record a Store Expense in Expenses tab', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /^Expenses$/i }).click();
    await expect(page.getByText(/Total Filtered:/i)).toBeVisible({ timeout: 10_000 });

    const descInput = page.locator('input[placeholder*="Rent"], input[placeholder*="Description"], input[type="text"]').first();
    if (await descInput.isVisible().catch(() => false)) {
      await descInput.fill('E2E Playwright Electricity Bill');
    }
    const amountInput = page.locator('input[type="number"]').first();
    await amountInput.fill('250');

    const submitBtn = page.getByRole('button', { name: /Record Expense|Add Expense|Save Expense/i }).first();
    await submitBtn.click();

    await expect(page.getByText('E2E Playwright Electricity Bill').first()).toBeVisible({ timeout: 10_000 });
    expect(errors.pageErrors).toEqual([]);
  });
});
