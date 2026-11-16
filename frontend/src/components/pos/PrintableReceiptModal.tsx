import React, { useState } from 'react';
import type { DigitalReceipt } from '../../types/pos';
import { Printer, X, FileText, CheckCircle2 } from 'lucide-react';

interface PrintableReceiptModalProps {
  receipt: DigitalReceipt | null;
  isOpen: boolean;
  onClose: () => void;
}

export const PrintableReceiptModal: React.FC<PrintableReceiptModalProps> = ({ receipt, isOpen, onClose }) => {
  const [paperSize, setPaperSize] = useState<'58mm' | '80mm'>('80mm');

  if (!isOpen || !receipt) return null;

  const handlePrint = () => {
    window.print();
  };

  const currencySymbol = receipt.currency === 'INR' ? '₹' : (receipt.currency === 'EUR' ? '€' : '$');

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm p-4 overflow-y-auto">
      <div className="relative w-full max-w-2xl bg-white rounded-2xl shadow-2xl flex flex-col max-h-[90vh]">
        {/* Modal Header */}
        <div className="flex items-center justify-between p-4 border-b border-gray-100 bg-gray-50/70 rounded-t-2xl">
          <div className="flex items-center gap-2 text-gray-900 font-semibold">
            <FileText className="w-5 h-5 text-indigo-600" />
            <span>Digital Sale Receipt</span>
            <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-medium flex items-center gap-1">
              <CheckCircle2 className="w-3 h-3" /> Paid
            </span>
          </div>
          <div className="flex items-center gap-2">
            {/* Paper Size Selector */}
            <div className="flex bg-gray-200 p-0.5 rounded-lg text-xs font-medium">
              <button
                type="button"
                onClick={() => setPaperSize('58mm')}
                className={`px-2.5 py-1 rounded-md transition-all ${
                  paperSize === '58mm' ? 'bg-white shadow text-indigo-700' : 'text-gray-600 hover:text-gray-900'
                }`}
              >
                58mm Roll
              </button>
              <button
                type="button"
                onClick={() => setPaperSize('80mm')}
                className={`px-2.5 py-1 rounded-md transition-all ${
                  paperSize === '80mm' ? 'bg-white shadow text-indigo-700' : 'text-gray-600 hover:text-gray-900'
                }`}
              >
                80mm Roll
              </button>
            </div>

            <button
              onClick={handlePrint}
              className="flex items-center gap-1.5 px-3 py-1.5 bg-indigo-600 hover:bg-indigo-700 text-white rounded-lg text-xs font-medium transition-colors shadow-sm"
            >
              <Printer className="w-3.5 h-3.5" />
              <span>Print</span>
            </button>
            <button
              onClick={onClose}
              className="p-1.5 text-gray-400 hover:text-gray-700 hover:bg-gray-100 rounded-lg transition-colors"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Receipt Content Area */}
        <div className="flex-1 overflow-y-auto p-6 bg-gray-100/60 flex justify-center">
          <div
            id="printable-receipt"
            className={`bg-white shadow-md border border-gray-200 p-6 font-mono text-xs text-gray-800 transition-all ${
              paperSize === '58mm' ? 'w-[320px]' : 'w-[420px]'
            }`}
            style={{ fontFamily: "'Courier New', Courier, monospace" }}
          >
            {/* Store Header */}
            <div className="text-center pb-3 border-b border-dashed border-gray-300">
              <h2 className="text-base font-bold uppercase tracking-wider text-black">{receipt.storeName}</h2>
              {receipt.storeAddress && (
                <p className="text-[11px] text-gray-600 mt-0.5 whitespace-pre-line">{receipt.storeAddress}</p>
              )}
              {receipt.storePhone && (
                <p className="text-[11px] text-gray-600">Tel: {receipt.storePhone}</p>
              )}
              {receipt.taxNumber && (
                <p className="text-[11px] text-gray-700 font-semibold mt-0.5">GST/Tax: {receipt.taxNumber}</p>
              )}
              {receipt.receiptHeaderMessage && (
                <p className="text-[10px] text-gray-500 italic mt-1">{receipt.receiptHeaderMessage}</p>
              )}
            </div>

            {/* Sale Meta */}
            <div className="py-2.5 border-b border-dashed border-gray-300 space-y-0.5 text-[11px]">
              <div className="flex justify-between">
                <span className="text-gray-500">Invoice:</span>
                <span className="font-bold text-black">{receipt.saleNumber}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-500">Date:</span>
                <span>{new Date(receipt.createdAt).toLocaleString()}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-500">Cashier:</span>
                <span>{receipt.salespersonName}</span>
              </div>
              {receipt.customerName && (
                <div className="flex justify-between">
                  <span className="text-gray-500">Customer:</span>
                  <span>{receipt.customerName} {receipt.customerPhone ? `(${receipt.customerPhone})` : ''}</span>
                </div>
              )}
            </div>

            {/* Line Items Table */}
            <div className="py-2.5 border-b border-dashed border-gray-300">
              <div className="flex justify-between font-bold border-b border-gray-200 pb-1 mb-1.5 text-[10px] uppercase">
                <span className="w-1/2">Item / Size</span>
                <span className="w-1/6 text-center">Qty</span>
                <span className="w-1/6 text-right">Price</span>
                <span className="w-1/6 text-right">Total</span>
              </div>
              <div className="space-y-1.5 text-[11px]">
                {receipt.items.map((item, idx) => (
                  <div key={idx}>
                    <div className="flex justify-between font-medium text-black">
                      <span className="w-1/2 truncate pr-1" title={item.productName}>
                        {item.productName}
                      </span>
                      <span className="w-1/6 text-center">{item.quantity}</span>
                      <span className="w-1/6 text-right">{item.unitPrice.toFixed(2)}</span>
                      <span className="w-1/6 text-right font-semibold">{item.totalPrice.toFixed(2)}</span>
                    </div>
                    <div className="text-[9px] text-gray-500 pl-1">
                      {item.brandName ? `${item.brandName} • ` : ''}
                      Size: {item.sizeValue} • {item.color} • SKU: {item.sku}
                      {item.discountAmount > 0 && ` • Disc: -${currencySymbol}${item.discountAmount.toFixed(2)}`}
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* Financial Totals */}
            <div className="py-2.5 border-b border-dashed border-gray-300 space-y-1 text-[11px]">
              <div className="flex justify-between">
                <span>Subtotal:</span>
                <span>{currencySymbol}{receipt.subtotal.toFixed(2)}</span>
              </div>
              {receipt.discountAmount > 0 && (
                <div className="flex justify-between text-emerald-700">
                  <span>Discount:</span>
                  <span>-{currencySymbol}{receipt.discountAmount.toFixed(2)}</span>
                </div>
              )}
              {receipt.taxAmount > 0 && (
                <div className="flex justify-between text-gray-600">
                  <span>Tax Amount:</span>
                  <span>+{currencySymbol}{receipt.taxAmount.toFixed(2)}</span>
                </div>
              )}
              <div className="flex justify-between text-sm font-bold text-black border-t border-gray-200 pt-1.5 mt-1">
                <span>GRAND TOTAL:</span>
                <span>{currencySymbol}{receipt.grandTotal.toFixed(2)}</span>
              </div>
            </div>

            {/* Payment Section */}
            <div className="py-2.5 border-b border-dashed border-gray-300 space-y-1 text-[11px]">
              <div className="font-semibold text-gray-700">Payment Breakdown:</div>
              {receipt.payments.map((p, idx) => (
                <div key={idx} className="flex justify-between items-center text-[10px]">
                  <span className="flex items-center gap-1 font-medium">
                    {p.paymentMethod === 'UPI' ? 'UPI / QR' : 'Cash Tender'}
                    {p.upiReference && <span className="text-gray-400">({p.upiReference})</span>}
                  </span>
                  <span className="font-semibold">{currencySymbol}{p.amount.toFixed(2)}</span>
                </div>
              ))}
            </div>

            {/* Footer Thank You Message */}
            <div className="text-center pt-3 text-[10px] text-gray-500 space-y-1">
              <p className="font-medium text-gray-700">{receipt.receiptFooterMessage}</p>
              <p className="text-[9px]">Goods once sold can be exchanged within 7 days in original condition.</p>
              <p className="text-[9px] pt-1">*** Powered by Footwear Shop SaaS ***</p>
            </div>
          </div>
        </div>

        {/* Modal Footer */}
        <div className="flex items-center justify-between p-4 border-t border-gray-100 bg-gray-50/70 rounded-b-2xl">
          <p className="text-xs text-gray-500">
            Thermal print styling will apply automatically when clicking Print.
          </p>
          <div className="flex gap-2">
            <button
              onClick={onClose}
              className="px-4 py-2 border border-gray-200 hover:bg-gray-100 rounded-lg text-xs font-medium text-gray-700 transition-colors"
            >
              Close
            </button>
            <button
              onClick={handlePrint}
              className="flex items-center gap-1.5 px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white rounded-lg text-xs font-medium transition-colors shadow-sm"
            >
              <Printer className="w-4 h-4" />
              <span>Print Receipt</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
