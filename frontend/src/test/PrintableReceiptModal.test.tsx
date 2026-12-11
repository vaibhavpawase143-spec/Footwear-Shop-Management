import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { PrintableReceiptModal } from '@/components/pos/PrintableReceiptModal';
import { posApi } from '@/api/pos';
import type { DigitalReceipt } from '@/types/pos';

vi.mock('@/api/pos', () => ({
  posApi: {
    downloadPdf: vi.fn(),
    downloadEscPos: vi.fn(),
    shareWhatsApp: vi.fn(),
    shareSms: vi.fn(),
    getPublicQrUrl: vi.fn((token: string) => `/api/v1/public/invoices/${token}/qr`)
  }
}));

describe('PrintableReceiptModal Component Test Suite', () => {
  const sampleReceipt: DigitalReceipt = {
    storeName: 'Royal Footwear Store',
    storeAddress: '123 Market Road, Pune, Maharashtra',
    storePhone: '+91 9876543210',
    storeEmail: 'contact@royalfootwear.com',
    taxNumber: 'GSTIN27AABCS1234F1Z5',
    currency: 'INR',
    receiptHeaderMessage: 'Welcome to Royal Footwear!',
    receiptFooterMessage: 'Thank you for shopping! Exchange within 7 days.',
    saleId: 42,
    saleNumber: 'INV-2026-00042',
    publicAccessToken: 'token-abc-123',
    createdAt: '2026-11-21T10:00:00Z',
    salespersonName: 'Ramesh Staff',
    customerName: 'John Walkin',
    customerPhone: '+91 9123456789',
    items: [
      {
        productName: 'Leather Derby Formal Shoes',
        articleNumber: 'LDF-001',
        brandName: 'Woodland',
        sizeValue: '8',
        color: 'Tan Brown',
        sku: 'SKU-LDF-8',
        quantity: 1,
        unitPrice: 2000,
        mrp: 2400,
        discountAmount: 200,
        totalPrice: 1800
      }
    ],
    subtotal: 2000,
    discountAmount: 200,
    taxAmount: 90,
    grandTotal: 1890,
    paidAmount: 1890,
    changeAmount: 110,
    dueAmount: 0,
    payments: [
      {
        id: 1,
        paymentMethod: 'CASH',
        amount: 1890,
        status: 'COMPLETED',
        createdAt: '2026-11-21T10:00:00Z'
      }
    ]
  };

  it('renders store details, items, grand total and change returned', () => {
    const handleClose = vi.fn();
    render(<PrintableReceiptModal receipt={sampleReceipt} isOpen={true} onClose={handleClose} />);

    expect(screen.getByText(/Royal Footwear Store/i)).toBeInTheDocument();
    expect(screen.getAllByText(/INV-2026-00042/i).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Leather Derby Formal Shoes')).toBeInTheDocument();
    expect(screen.getByText(/GRAND TOTAL:/i)).toBeInTheDocument();
    expect(screen.getAllByText('₹1890.00').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/Change Returned:/i)).toBeInTheDocument();
    expect(screen.getByText('₹110.00')).toBeInTheDocument();
  });

  it('toggles paper size between 58mm and 80mm roll', () => {
    const handleClose = vi.fn();
    const { container } = render(<PrintableReceiptModal receipt={sampleReceipt} isOpen={true} onClose={handleClose} />);

    const receiptDiv = container.querySelector('#printable-receipt');
    expect(receiptDiv).toHaveClass('w-[400px]'); // default 80mm

    const btn58mm = screen.getByRole('button', { name: /58mm Roll/i });
    fireEvent.click(btn58mm);

    expect(receiptDiv).toHaveClass('w-[320px]'); // 58mm mode

    const btnA4 = screen.getByRole('button', { name: /A4 Invoice/i });
    fireEvent.click(btnA4);
    expect(receiptDiv).toHaveClass('max-w-[580px]'); // A4 mode
  });

  it('triggers window.print when clicking Print Invoice', () => {
    const printSpy = vi.spyOn(window, 'print').mockImplementation(() => {});
    render(<PrintableReceiptModal receipt={sampleReceipt} isOpen={true} onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: /Print Invoice/i }));
    expect(printSpy).toHaveBeenCalledTimes(1);
    printSpy.mockRestore();
  });

  it('triggers Share via SMS with customer phone and opens smsUrl', async () => {
    const openSpy = vi.spyOn(window, 'open').mockImplementation(() => null);
    vi.mocked(posApi.shareSms).mockResolvedValueOnce({
      smsUrl: 'sms:+919123456789?body=Invoice',
      recipientPhone: '919123456789',
      invoiceUrl: 'http://localhost/?invoice=token-abc-123',
      messageText: 'Invoice',
      deliveryStatus: 'LINK_GENERATED'
    });

    render(<PrintableReceiptModal receipt={sampleReceipt} isOpen={true} onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: /Share via SMS/i }));
    await waitFor(() => {
      expect(posApi.shareSms).toHaveBeenCalledWith(42, '+91 9123456789');
      expect(openSpy).toHaveBeenCalledWith('sms:+919123456789?body=Invoice', '_blank', 'noopener,noreferrer');
    });
    openSpy.mockRestore();

    fireEvent.click(screen.getByRole('button', { name: /Print ESC\/POS/i }));
    expect(posApi.downloadEscPos).toHaveBeenCalledWith(42, 80);
  });
});
