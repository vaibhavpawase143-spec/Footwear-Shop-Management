import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { CustomerUdhariView } from '@/components/reports/CustomerUdhariView';
import * as reportsApi from '@/api/reports';

vi.mock('@/api/reports', () => ({
  getCustomerUdhariSummary: vi.fn()
}));

vi.mock('@/components/customer/CustomerLedgerModal', () => ({
  CustomerLedgerModal: ({ isOpen, tenantId }: { isOpen: boolean; tenantId: string }) =>
    isOpen ? <div data-testid="udhari-khata-modal">Khata Modal ({tenantId})</div> : null
}));

describe('CustomerUdhariView Khata Modal Wiring', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.setItem('tenant_id', 'tenant-1');
    vi.mocked(reportsApi.getCustomerUdhariSummary).mockResolvedValue({
      totalCustomersWithDebt: 1,
      totalOutstandingBalance: 1200,
      totalCreditLimitAssigned: 10000,
      creditUtilizationPercentage: 12.0,
      agingCurrent0To30Days: 1200,
      aging31To60Days: 0,
      aging61To90Days: 0,
      agingOver90Days: 0,
      agingUnallocatedBalance: 0,
      totalCustomerAdvance: 0,
      totalReconciliationDiscrepancy: 0,
      netPortfolioBalance: 1200,
      topDebtors: []
    } as any);
  });

  it('opens CustomerLedgerModal when clicking Manage Khata button', async () => {
    render(<CustomerUdhariView isOwnerOrAdmin={true} lang="en" />);

    const manageBtn = await screen.findByRole('button', { name: /Manage Khata/i });
    fireEvent.click(manageBtn);

    await waitFor(() => {
      expect(screen.getByTestId('udhari-khata-modal')).toHaveTextContent('Khata Modal (tenant-1)');
    });
  });
});
