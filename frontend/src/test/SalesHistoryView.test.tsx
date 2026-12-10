import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { SalesHistoryView } from '@/components/pos/SalesHistoryView';
import { posApi } from '@/api/pos';

vi.mock('@/api/pos', () => ({
  posApi: {
    getSales: vi.fn(),
    getTodaySummary: vi.fn(),
    getReceipt: vi.fn(),
    downloadPdf: vi.fn(),
    downloadEscPos: vi.fn(),
    shareWhatsApp: vi.fn(),
    shareSms: vi.fn()
  }
}));

describe('SalesHistoryView Component Test Suite', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(posApi.getTodaySummary).mockResolvedValue({
      totalSalesCount: 12,
      totalRevenue: 24500,
      cashRevenue: 14500,
      upiRevenue: 10000,
      totalDiscountGiven: 1200
    });
    vi.mocked(posApi.getSales).mockResolvedValue({
      content: [
        {
          id: 10,
          saleNumber: 'INV-2026-00010',
          publicAccessToken: 'token-10',
          salespersonId: 1,
          salespersonName: 'Ramesh Staff',
          customerName: 'Pooja Patil',
          customerPhone: '+91-9876540001',
          subtotal: 1000,
          taxRate: 5,
          taxAmount: 50,
          discountPercentage: 0,
          discountAmount: 0,
          grandTotal: 1050,
          paymentStatus: 'COMPLETED',
          items: [
            {
              id: 1,
              variantId: 101,
              productName: 'Sneaker Shoes',
              articleNumber: 'SNK-1',
              brandName: 'Nike',
              sizeSystem: 'EU',
              sizeValue: '42',
              color: 'White',
              sku: 'SKU-SNK-42',
              unitPrice: 1000,
              mrp: 1200,
              quantity: 1,
              discountAmount: 0,
              itemTotal: 1000
            }
          ],
          payments: [
            {
              id: 1,
              paymentMethod: 'CASH',
              amount: 1050,
              status: 'COMPLETED',
              createdAt: '2026-11-21T10:00:00Z'
            }
          ],
          createdAt: '2026-11-21T10:00:00Z'
        }
      ],
      totalElements: 1,
      totalPages: 1,
      size: 15,
      number: 0
    });
  });

  it('renders sales history table and summary metrics', async () => {
    render(<SalesHistoryView />);

    expect(screen.getByText(/Sales History & Invoicing/i)).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('₹24500.00')).toBeInTheDocument(); // Today's revenue
      expect(screen.getByText('INV-2026-00010')).toBeInTheDocument();
      expect(screen.getByText('Pooja Patil')).toBeInTheDocument();
      expect(screen.getByText('₹1050.00')).toBeInTheDocument();
      expect(screen.getByText('Receipt')).toBeInTheDocument();
      expect(screen.getByTitle('Share Invoice via SMS')).toBeInTheDocument();
      expect(screen.getByTitle('Copy Public Invoice Link')).toBeInTheDocument();
    });

    const openSpy = vi.spyOn(window, 'open').mockImplementation(() => null);
    vi.mocked(posApi.shareSms).mockResolvedValueOnce({
      smsUrl: 'sms:+919876540001?body=Hi',
      recipientPhone: '919876540001',
      invoiceUrl: 'http://localhost/?invoice=token-10',
      messageText: 'Hi',
      deliveryStatus: 'LINK_GENERATED'
    });
    fireEvent.click(screen.getByTitle('Share Invoice via SMS'));
    await waitFor(() => {
      expect(posApi.shareSms).toHaveBeenCalledWith(10, '+91-9876540001');
      expect(openSpy).toHaveBeenCalledWith('sms:+919876540001?body=Hi', '_blank', 'noopener,noreferrer');
    });
    openSpy.mockRestore();
  });

  it('displays empty state when no sales exist', async () => {
    vi.mocked(posApi.getSales).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 0,
      size: 15,
      number: 0
    });

    render(<SalesHistoryView />);

    await waitFor(() => {
      expect(screen.getByText(/No sales recorded yet/i)).toBeInTheDocument();
    });
  });
});

