import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { PosDashboard } from '@/components/pos/PosDashboard';
import { posApi } from '@/api/pos';
import * as tenantApi from '@/api/tenant';
import * as authApi from '@/api/auth';
import * as reportsApi from '@/api/reports';

vi.mock('@/api/pos', () => ({
  posApi: {
    lookupVariant: vi.fn(),
    searchVariants: vi.fn(),
    checkout: vi.fn(),
    getReceipt: vi.fn(),
    getTodaySummary: vi.fn()
  }
}));

vi.mock('@/api/tenant', () => ({
  getShopSettings: vi.fn()
}));

vi.mock('@/api/auth', () => ({
  getCurrentUser: vi.fn()
}));

vi.mock('@/api/reports', () => ({
  getLocations: vi.fn()
}));

vi.mock('@/components/customer/CustomerLedgerModal', () => ({
  CustomerLedgerModal: ({ isOpen, tenantId }: { isOpen: boolean; tenantId: string }) =>
    isOpen ? <div data-testid="customer-ledger-modal">Khata Open ({tenantId})</div> : null
}));

describe('PosDashboard Component Test Suite', () => {
  const sampleVariants = [
    {
      id: 101,
      productId: 1,
      productName: 'Air Zoom Pegasus 40',
      articleNumber: 'PEG-40',
      brandName: 'Nike',
      categoryName: 'Running',
      sizeSystemCode: 'EU',
      sizeValue: '42',
      color: 'Black',
      sku: 'SKU-PEG-42',
      barcode: '8901234567890',
      sellingPrice: 100,
      mrp: 120,
      availableStock: 10,
      status: 'ACTIVE'
    }
  ];

  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(posApi.searchVariants).mockResolvedValue(sampleVariants);
    vi.mocked(posApi.getTodaySummary).mockResolvedValue({
      totalSalesCount: 5,
      totalRevenue: 1250,
      cashRevenue: 750,
      upiRevenue: 500,
      totalDiscountGiven: 50
    });
    vi.mocked(tenantApi.getShopSettings).mockResolvedValue({
      tenantId: 'test-shop',
      allowStaffDiscount: true,
      maxDiscountPercentage: 20,
      lowStockAlertThreshold: 5,
      enableLoyaltyPoints: true,
      defaultTaxRate: 5
    });
    vi.mocked(authApi.getCurrentUser).mockResolvedValue({
      id: 1,
      username: 'staff_1',
      email: 'staff@test.com',
      tenantId: 'test-shop',
      roles: ['ROLE_STAFF'],
      isActive: true,
      createdAt: '2026-01-01T00:00:00Z'
    });
    vi.mocked(reportsApi.getLocations).mockResolvedValue([
      { id: 1, code: 'MAIN', name: 'Main Store', locationType: 'STORE', isDefault: true, isActive: true },
      { id: 2, code: 'ST02', name: 'Branch Store', locationType: 'STORE', isDefault: false, isActive: true }
    ]);
  });

  it('renders POS dashboard, daily summary and catalog items', async () => {
    render(<PosDashboard />);

    expect(screen.getByText(/Point of Sale \(POS\)/i)).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('₹1250.00')).toBeInTheDocument();
      expect(screen.getByText('Air Zoom Pegasus 40')).toBeInTheDocument();
      expect(screen.getByText(/Art:\s*PEG-40/i)).toBeInTheDocument();
    });
  });

  it('adds items to cart and computes subtotal, tax and grand total', async () => {
    render(<PosDashboard />);

    await waitFor(() => {
      expect(screen.getByText('Air Zoom Pegasus 40')).toBeInTheDocument();
    });

    // Click on the catalog card to add item to cart
    const addCard = screen.getByText('Air Zoom Pegasus 40').closest('.group');
    if (addCard) {
      fireEvent.click(addCard);
    }

    await waitFor(() => {
      expect(screen.getByText(/Current Cart/i)).toBeInTheDocument();
      expect(screen.getAllByText('₹100.00').length).toBeGreaterThanOrEqual(1); // Subtotal / Unit price
      expect(screen.getByText('₹105.00')).toBeInTheDocument(); // Grand total with 5% tax
    });
  });

  it('displays staff discounts disabled policy banner when allowStaffDiscount is false', async () => {
    vi.mocked(tenantApi.getShopSettings).mockResolvedValue({
      tenantId: 'test-shop',
      allowStaffDiscount: false,
      maxDiscountPercentage: 20,
      lowStockAlertThreshold: 5,
      enableLoyaltyPoints: true,
      defaultTaxRate: 5
    });

    render(<PosDashboard />);

    await waitFor(() => {
      expect(screen.getByText('Air Zoom Pegasus 40')).toBeInTheDocument();
    });

    // Add item to cart to display order summary & discount controls
    const card = screen.getByText('Air Zoom Pegasus 40').closest('.group');
    if (card) fireEvent.click(card);

    await waitFor(() => {
      expect(screen.getByText(/Staff discounts are disabled by shop policy/i)).toBeInTheDocument();
    });
  });

  it('calculates change due accurately on cash tender', async () => {
    render(<PosDashboard />);

    await waitFor(() => {
      expect(screen.getByText('Air Zoom Pegasus 40')).toBeInTheDocument();
    });

    // Add to cart
    const card = screen.getByText('Air Zoom Pegasus 40').closest('.group');
    if (card) fireEvent.click(card);

    await waitFor(() => {
      expect(screen.getByText('₹105.00')).toBeInTheDocument();
    });

    // Tender ₹150 cash for a ₹105 bill
    const cashInput = screen.getByPlaceholderText(/Min ₹105\.00/i);
    fireEvent.change(cashInput, { target: { value: '150' } });

    await waitFor(() => {
      expect(screen.getByText(/Change to Return:/i)).toBeInTheDocument();
      expect(screen.getByText('₹45.00')).toBeInTheDocument();
    });
  });

  it('switches active POS location and forwards locationId to searchVariants', async () => {
    render(<PosDashboard />);

    const locSelect = await screen.findByLabelText('POS Location');
    fireEvent.change(locSelect, { target: { value: '2' } });

    await waitFor(() => {
      expect(posApi.searchVariants).toHaveBeenCalledWith('', 2);
    });
  });

  it('opens CustomerLedgerModal when clicking Customer Khata button', async () => {
    render(<PosDashboard />);

    const khataBtn = await screen.findByRole('button', { name: /Customer Khata/i });
    fireEvent.click(khataBtn);

    await waitFor(() => {
      expect(screen.getByTestId('customer-ledger-modal')).toHaveTextContent('Khata Open (test-shop)');
    });
  });

  it('displays CGST/SGST breakdown, IGST toggle, Split and Credit/Udhaar payment modes', async () => {
    render(<PosDashboard />);

    await waitFor(() => {
      expect(screen.getByText('Air Zoom Pegasus 40')).toBeInTheDocument();
    });

    const card = screen.getByText('Air Zoom Pegasus 40').closest('.group');
    if (card) fireEvent.click(card);

    await waitFor(() => {
      expect(screen.getByText(/CGST \(2\.5%\) \/ SGST \(2\.5%\)/i)).toBeInTheDocument();
    });

    expect(screen.getByRole('button', { name: /Split \(Cash \+ UPI\)/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Credit \/ Udhaar/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Credit \/ Udhaar/i }));
    expect(screen.getByText(/Due to Khata:/i)).toBeInTheDocument();
  });

  it('shows quick links to Catalog, Purchases & GRN, and Inventory when no stock exists yet', async () => {
    vi.mocked(posApi.searchVariants).mockResolvedValueOnce([]);
    const onNavigate = vi.fn();
    render(<PosDashboard onNavigate={onNavigate} />);

    await waitFor(() => {
      expect(screen.getByText(/No products or stock available for billing yet/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Go to Footwear Catalog/i }));
    expect(onNavigate).toHaveBeenCalledWith('catalog');

    fireEvent.click(screen.getByRole('button', { name: /Purchases & GRN/i }));
    expect(onNavigate).toHaveBeenCalledWith('purchase');

    fireEvent.click(screen.getByRole('button', { name: /Inventory & Stock/i }));
    expect(onNavigate).toHaveBeenCalledWith('inventory');
  });
});
