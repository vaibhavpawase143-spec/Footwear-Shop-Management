import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { PublicInvoiceView } from '@/components/pos/PublicInvoiceView';
import { posApi } from '@/api/pos';
import type { PublicInvoice } from '@/types/pos';

vi.mock('@/api/pos', () => ({
  posApi: {
    getPublicInvoice: vi.fn(),
    downloadPublicPdf: vi.fn()
  }
}));

describe('PublicInvoiceView Component Test Suite', () => {
  const sampleInvoice: PublicInvoice = {
    storeName: 'Elite Shoes Hub',
    storeAddress: 'Main High Street, Mumbai',
    storePhone: '+91 9988776655',
    taxNumber: 'GSTIN27AABBCC1122D1Z0',
    currency: 'INR',
    saleNumber: 'INV-2026-00999',
    publicAccessToken: 'token-public-999',
    createdAt: '2026-11-21T12:00:00Z',
    customerName: 'Anjali Sharma',
    customerPhone: '+91 9876543210',
    items: [
      {
        productName: 'Comfort Running Sneaker',
        articleNumber: 'CRS-09',
        sizeValue: '38',
        color: 'Navy Blue',
        sku: 'SKU-CRS-38',
        quantity: 1,
        unitPrice: 1500,
        mrp: 1800,
        discountAmount: 0,
        itemTotal: 1500
      }
    ],
    subtotal: 1500,
    discountAmount: 0,
    taxAmount: 75,
    grandTotal: 1575,
    paidAmount: 1575,
    changeAmount: 25,
    payments: [
      {
        paymentMethod: 'CASH',
        amount: 1575,
        createdAt: '2026-11-21T12:00:00Z'
      }
    ]
  };

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders verified digital invoice with payment and change details', async () => {
    vi.mocked(posApi.getPublicInvoice).mockResolvedValue(sampleInvoice);

    render(<PublicInvoiceView token="token-public-999" />);

    expect(screen.getByText(/Retrieving Digital Invoice.../i)).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('Elite Shoes Hub')).toBeInTheDocument();
      expect(screen.getByText('INV-2026-00999')).toBeInTheDocument();
      expect(screen.getByText('Comfort Running Sneaker')).toBeInTheDocument();
      expect(screen.getByText(/PAID FULLY/i)).toBeInTheDocument();
      expect(screen.getByText(/Change Returned \(परत\):/i)).toBeInTheDocument();
      expect(screen.getByText('₹25.00')).toBeInTheDocument();
    });
  });

  it('displays error state on invalid or expired token', async () => {
    vi.mocked(posApi.getPublicInvoice).mockRejectedValue({
      response: { status: 404 }
    });

    render(<PublicInvoiceView token="invalid-token" />);

    await waitFor(() => {
      expect(screen.getByText(/Invoice Unavailable/i)).toBeInTheDocument();
      expect(screen.getByText(/Invoice not found or invalid access token/i)).toBeInTheDocument();
    });
  });

  it('displays rate limit error state with Retry-After when HTTP 429 is received', async () => {
    vi.mocked(posApi.getPublicInvoice).mockRejectedValue({
      response: {
        status: 429,
        headers: { 'retry-after': '45' }
      }
    });

    render(<PublicInvoiceView token="limited-token" />);

    await waitFor(() => {
      expect(screen.getByText(/Invoice Unavailable/i)).toBeInTheDocument();
      expect(screen.getByText(/Request limit reached\. Please wait 45 seconds before retrying\./i)).toBeInTheDocument();
    });
  });
});

