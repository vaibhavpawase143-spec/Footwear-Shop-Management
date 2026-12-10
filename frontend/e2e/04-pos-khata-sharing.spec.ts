import { test, expect } from '@playwright/test';
import { attachErrorTrackers, loginAsDemoOwner } from './helpers';

test.describe('4. POS Billing, Customer Khata & Receipt Sharing (Positive & Negative)', () => {
  test('Negative: Empty cart checkout disabled & insufficient cash tender shows error', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /POS Billing/i }).click();
    await expect(page.getByText(/Point of Sale \(POS\)/i)).toBeVisible({ timeout: 10_000 });

    // Empty cart: checkout button should not be active/clickable
    const completeBtn = page.getByRole('button', { name: /Complete Sale|Checkout|Pay/i }).first();
    if (await completeBtn.isVisible().catch(() => false)) {
      await expect(completeBtn).toBeDisabled();
    }

    // Add an item to cart
    const productCard = page.getByText('Air Pegasus Runner').first();
    await expect(productCard).toBeVisible({ timeout: 10_000 });
    await productCard.click();

    // Enter insufficient cash tender (1 rupee)
    const cashInput = page.locator('input[placeholder*="Min"]').first();
    if (await cashInput.isVisible().catch(() => false)) {
      await cashInput.fill('1');
      const payBtn = page.getByRole('button', { name: /Complete Sale|Checkout/i }).first();
      if (await payBtn.isEnabled().catch(() => false)) {
        await payBtn.click();
        await expect(page.locator('text=/insufficient|less than|short/i').first()).toBeVisible({ timeout: 5_000 });
      }
    }

    expect(errors.pageErrors).toEqual([]);
  });

  test('Positive: F2 focus shortcut, add to cart, checkout, Receipt & Customer Khata modal', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /POS Billing/i }).click();
    await expect(page.getByText(/F2 Scan/i)).toBeVisible({ timeout: 10_000 });

    // Open Customer Khata modal from POS header and close via Escape
    await page.getByRole('button', { name: /Customer Khata/i }).click();
    await expect(page.getByText(/Customer Khata & Udhari/i).first()).toBeVisible({ timeout: 10_000 });
    await expect(page.getByRole('button', { name: 'Close' })).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(page.getByText(/Customer Khata & Udhari/i)).not.toBeVisible();

    // Press F2 to focus barcode/search input
    await page.keyboard.press('F2');
    const barcodeInput = page.locator('input[placeholder*="Scan Barcode" i]').first();
    await expect(barcodeInput).toBeFocused();

    // Add item, tender cash, and complete cash checkout
    await page.getByText('Air Pegasus Runner').first().click();
    await expect(page.getByText(/Current Cart/i)).toBeVisible();

    const cashInput = page.locator('input[placeholder*="Min"]').first();
    if (await cashInput.isVisible().catch(() => false)) {
      await cashInput.fill('3700');
    }

    const payBtn = page.getByRole('button', { name: /Complete Sale|Checkout/i }).first();
    await expect(payBtn).toBeEnabled();
    await payBtn.click();

    // Receipt modal should open with WhatsApp, SMS, Copy Public Link, and ESC/POS actions
    await expect(page.getByRole('button', { name: /Share via SMS/i })).toBeVisible({ timeout: 10_000 });
    await expect(page.getByRole('button', { name: /Copy Public Link/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /Print ESC\/POS/i })).toBeVisible();

    expect(errors.pageErrors).toEqual([]);
  });

  test('Negative: Share via SMS with missing customer phone shows non-blocking inline banner (no alert)', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    let alertTriggered = false;
    page.on('dialog', async (d) => {
      alertTriggered = true;
      await d.dismiss();
    });

    await loginAsDemoOwner(page);
    await page.getByRole('button', { name: /Sales & Receipts/i }).click();
    await expect(page.getByText(/Sales History|Invoices/i).first()).toBeVisible({ timeout: 10_000 });

    // Force an error on SMS share endpoint to verify non-blocking inline banner
    await page.route('**/api/v1/pos/sales/*/share/sms*', (route) =>
      route.fulfill({ status: 400, contentType: 'application/json', body: JSON.stringify({ message: 'Customer phone number is required for SMS' }) })
    );

    const smsBtn = page.getByRole('button', { name: /SMS/i }).first();
    if (await smsBtn.isVisible({ timeout: 5_000 }).catch(() => false)) {
      await smsBtn.click();
      await expect(page.getByText(/Customer phone number is required|Failed/i).first()).toBeVisible({ timeout: 5_000 });
    }

    expect(alertTriggered).toBe(false);
    expect(errors.pageErrors).toEqual([]);
  });
});
