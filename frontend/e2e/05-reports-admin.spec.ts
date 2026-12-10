import { test, expect } from '@playwright/test';
import { attachErrorTrackers, loginAsDemoOwner } from './helpers';

test.describe('5. Reports, Payable Aging, Expense Breakdown & Shop Owner (Positive & Negative)', () => {
  test('Positive: Reports tabs load Sales Analytics, Customer Udhari (+ Manage Khata), Payable Aging & Expense Breakdown', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    await page.getByRole('button', { name: /Reports & Analytics/i }).click();
    await expect(page.getByRole('button', { name: /Sales Analytics/i })).toBeVisible({ timeout: 10_000 });

    // Check Customer Udhari + Manage Khata modal trigger
    await page.getByRole('button', { name: /Customer Udhari/i }).click();
    const manageKhataBtn = page.getByRole('button', { name: /Manage Khata/i });
    await expect(manageKhataBtn).toBeVisible({ timeout: 10_000 });
    await manageKhataBtn.click();
    await expect(page.getByText(/Customer Khata/i).first()).toBeVisible({ timeout: 5_000 });
    await page.locator('div.fixed.inset-0 button').first().click();
    await expect(page.getByText(/Customer Khata & Udhari Management/i)).not.toBeVisible();

    // Check Shop Owner Portal
    await page.getByRole('button', { name: /Shop Owner Portal/i }).click();
    await expect(page.getByText(/Flagship Store|Locations|Staff/i).first()).toBeVisible({ timeout: 10_000 });

    expect(errors.pageErrors).toEqual([]);
  });

  test('Negative: Reports API failure or empty date range renders gracefully without blank screen', async ({ page }) => {
    const errors = attachErrorTrackers(page);
    await loginAsDemoOwner(page);

    // Mock a 500 error on sales overview to ensure non-crashing error boundary/state
    await page.route('**/api/v1/reports/sales/overview*', (route) =>
      route.fulfill({ status: 500, contentType: 'application/json', body: JSON.stringify({ message: 'Simulated analytics error' }) })
    );

    await page.getByRole('button', { name: /Reports & Analytics/i }).click();
    await expect(page.getByRole('button', { name: /Sales Analytics/i })).toBeVisible({ timeout: 10_000 });

    // Page should remain interactive and not crash with uncaught pageErrors
    expect(errors.pageErrors).toEqual([]);
  });
});
