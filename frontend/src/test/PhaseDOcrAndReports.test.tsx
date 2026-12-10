import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { PurchaseGstManager } from '@/components/gst/PurchaseGstManager';
import { gstApi } from '@/api/gst';

vi.mock('@/api/gst', () => ({
  gstApi: {
    getPurchases: vi.fn(),
    createPurchase: vi.fn(),
    parsePurchaseOcr: vi.fn()
  }
}));

vi.mock('tesseract.js', () => ({
  recognize: vi.fn(async () => ({
    data: { text: 'GSTIN: 27AABCR1234M1Z8\nInvoice No: INV-OCR-77' }
  }))
}));

describe('PurchaseGstManager Client OCR Upload Test Suite (Phase D)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(gstApi.getPurchases).mockResolvedValue([]);
  });

  it('scans uploaded bill image with tesseract.js and populates raw OCR text', async () => {
    vi.mocked(gstApi.parsePurchaseOcr).mockResolvedValueOnce({
      supplierGstin: '27AABCR1234M1Z8',
      supplierInvoiceNumber: 'INV-OCR-77',
      invoiceDate: '2026-12-08',
      supplierName: 'OCR Supplier',
      confidenceScore: 0.92,
      extractedItems: []
    });

    const { container } = render(<PurchaseGstManager />);
    await waitFor(() => {
      expect(gstApi.getPurchases).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByRole('button', { name: /Scan\/Parse OCR/i }));
    const fileInput = container.querySelector('input[type="file"]') as HTMLInputElement;
    expect(fileInput).toBeTruthy();

    const file = new File(['dummy'], 'bill.png', { type: 'image/png' });
    fireEvent.change(fileInput, { target: { files: [file] } });

    await waitFor(() => {
      const textarea = screen.getByPlaceholderText(/Paste raw invoice OCR text/i) as HTMLTextAreaElement;
      expect(textarea.value).toContain('27AABCR1234M1Z8');
    });

    fireEvent.click(screen.getByRole('button', { name: /Parse & Populate/i }));
    await waitFor(() => {
      expect(gstApi.parsePurchaseOcr).toHaveBeenCalledWith(expect.stringContaining('INV-OCR-77'));
    });
  });
});
