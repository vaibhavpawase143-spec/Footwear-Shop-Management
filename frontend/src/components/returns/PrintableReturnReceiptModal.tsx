import React from 'react';
import type { ReturnReceipt } from '../../types/returns';
import { Printer, X, RotateCcw, ArrowLeftRight, CheckCircle2 } from 'lucide-react';

interface PrintableReturnReceiptModalProps {
  receipt: ReturnReceipt | null;
  isOpen: boolean;
  onClose: () => void;
}

export const PrintableReturnReceiptModal: React.FC<PrintableReturnReceiptModalProps> = ({
  receipt,
  isOpen,
  onClose
}) => {
  if (!isOpen || !receipt) return null;

  const handlePrint = () => {
    window.print();
  };

  const currencySymbol = receipt.currency === 'INR' ? '₹' : (receipt.currency === 'EUR' ? '€' : '$');
  const isExchange = receipt.returnType === 'EXCHANGE';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm p-4 overflow-y-auto">
      <div className="relative w-full max-w-xl bg-white rounded-3xl shadow-2xl flex flex-col max-h-[92vh] overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between p-4 px-6 border-b border-gray-100 bg-gray-50/80 rounded-t-3xl">
          <div className="flex items-center gap-2 text-gray-900 font-semibold">
            {isExchange ? (
              <ArrowLeftRight className="w-5 h-5 text-indigo-600" />
            ) : (
              <RotateCcw className="w-5 h-5 text-rose-600" />
            )}
            <span className="text-base font-bold">
              {isExchange ? 'Shoe Size Exchange Receipt' : 'Product Return Receipt'}
            </span>
            <span className="text-xs px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-bold flex items-center gap-1">
              <CheckCircle2 className="w-3.5 h-3.5" /> Completed
            </span>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-gray-400 hover:text-gray-700 hover:bg-gray-200/60 rounded-xl transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Receipt Content Area */}
        <div className="flex-1 overflow-y-auto p-6 bg-slate-100/70 flex justify-center">
          <div
            id="printable-return-receipt"
            className="bg-white shadow-lg border border-gray-200 p-6 font-mono text-xs text-gray-800 transition-all rounded-lg w-[380px]"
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
              <div className="mt-2 inline-block px-2 py-0.5 border border-dashed border-gray-400 font-bold uppercase tracking-wide text-xs">
                {isExchange ? 'SIZE EXCHANGE VOUCHER' : 'PRODUCT RETURN VOUCHER'}
              </div>
            </div>

            {/* Transaction Meta */}
            <div className="py-2.5 border-b border-dashed border-gray-300 space-y-0.5 text-[11px]">
              <div className="flex justify-between">
                <span className="text-gray-500">Return Ref:</span>
                <span className="font-bold text-black">{receipt.returnNumber}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-500">Original Invoice:</span>
                <span className="font-bold text-indigo-700">{receipt.originalSaleNumber}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-500">Date &amp; Time:</span>
                <span>{new Date(receipt.createdAt).toLocaleString()}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-gray-500">Processed By:</span>
                <span>{receipt.processedByName}</span>
              </div>
              {receipt.customerName && (
                <div className="flex justify-between">
                  <span className="text-gray-500">Customer:</span>
                  <span>{receipt.customerName} {receipt.customerPhone ? `(${receipt.customerPhone})` : ''}</span>
                </div>
              )}
              <div className="flex justify-between pt-1">
                <span className="text-gray-500">Reason:</span>
                <span className="italic">{receipt.reason}</span>
              </div>
            </div>

            {/* Returned Items */}
            <div className="py-2.5 border-b border-dashed border-gray-300">
              <div className="font-bold text-rose-700 uppercase pb-1 mb-1 text-[10px] border-b border-gray-200">
                Returned Footwear:
              </div>
              <div className="space-y-1.5 text-[11px]">
                {receipt.returnedItems.map((item, idx) => (
                  <div key={idx} className="border-b border-gray-100 pb-1">
                    <div className="flex justify-between font-medium text-black">
                      <span className="truncate pr-1">{item.productName}</span>
                      <span className="font-bold">Qty: {item.quantity}</span>
                    </div>
                    <div className="flex justify-between text-[10px] text-gray-500">
                      <span>Size: {item.sizeValue} ({item.sizeSystem}) &bull; {item.color}</span>
                      <span>Credit: {currencySymbol}{item.totalRefundAmount.toFixed(2)}</span>
                    </div>
                    <div className="text-[9px] text-gray-400">
                      Condition: <strong className="text-gray-700">{item.itemCondition}</strong>
                      {item.restocked ? ' &bull; Restocked to Inventory' : ' &bull; Non-restocked (Damaged/Defective)'}
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* Exchange Replacement Items */}
            {isExchange && receipt.exchangeItems && receipt.exchangeItems.length > 0 && (
              <div className="py-2.5 border-b border-dashed border-gray-300">
                <div className="font-bold text-indigo-700 uppercase pb-1 mb-1 text-[10px] border-b border-gray-200">
                  New Replacement Footwear:
                </div>
                <div className="space-y-1.5 text-[11px]">
                  {receipt.exchangeItems.map((item, idx) => (
                    <div key={idx} className="border-b border-gray-100 pb-1">
                      <div className="flex justify-between font-medium text-black">
                        <span className="truncate pr-1">{item.productName}</span>
                        <span className="font-bold">Qty: {item.quantity}</span>
                      </div>
                      <div className="flex justify-between text-[10px] text-gray-500">
                        <span>New Size: {item.sizeValue} ({item.sizeSystem}) &bull; {item.color}</span>
                        <span>Price: {currencySymbol}{item.totalPrice.toFixed(2)}</span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* Financial Settlement */}
            <div className="py-2.5 border-b border-dashed border-gray-300 space-y-1 text-[11px]">
              <div className="flex justify-between">
                <span>Total Return Credit:</span>
                <span className="font-semibold">{currencySymbol}{receipt.totalReturnAmount.toFixed(2)}</span>
              </div>
              {isExchange && (
                <div className="flex justify-between">
                  <span>Replacement Total:</span>
                  <span className="font-semibold">{currencySymbol}{receipt.replacementTotalAmount.toFixed(2)}</span>
                </div>
              )}

              {receipt.netRefundAmount > 0 && (
                <div className="flex justify-between text-sm font-bold text-rose-700 border-t border-gray-200 pt-1.5 mt-1">
                  <span>NET REFUND ISSUED:</span>
                  <span>{currencySymbol}{receipt.netRefundAmount.toFixed(2)} ({receipt.refundPaymentMethod})</span>
                </div>
              )}

              {receipt.additionalPaymentAmount > 0 && (
                <div className="flex justify-between text-sm font-bold text-emerald-700 border-t border-gray-200 pt-1.5 mt-1">
                  <span>ADDITIONAL AMOUNT PAID:</span>
                  <span>{currencySymbol}{receipt.additionalPaymentAmount.toFixed(2)} ({receipt.additionalPaymentMethod})</span>
                </div>
              )}

              {receipt.netRefundAmount === 0 && receipt.additionalPaymentAmount === 0 && (
                <div className="flex justify-between text-sm font-bold text-indigo-700 border-t border-gray-200 pt-1.5 mt-1">
                  <span>EVEN EXCHANGE:</span>
                  <span>{currencySymbol}0.00</span>
                </div>
              )}
            </div>

            {/* Footer */}
            <div className="text-center pt-3 text-[10px] text-gray-500 space-y-1">
              <p className="font-medium text-gray-700">{receipt.receiptFooterMessage}</p>
              <p className="text-[9px]">Please retain this voucher as proof of return/exchange.</p>
              <p className="text-[9px] pt-1">*** Footwear Shop SaaS &bull; Returns Engine ***</p>
            </div>
          </div>
        </div>

        {/* Modal Footer */}
        <div className="flex items-center justify-between p-4 px-6 border-t border-gray-100 bg-gray-50/80 rounded-b-3xl">
          <p className="text-xs text-gray-500">
            Immutable transaction record logged for audit compliance.
          </p>
          <div className="flex items-center gap-2">
            <button
              onClick={onClose}
              className="px-4 py-2 border border-gray-200 hover:bg-gray-100 rounded-xl text-xs font-medium text-gray-700 transition-colors"
            >
              Close
            </button>
            <button
              onClick={handlePrint}
              className="flex items-center gap-1.5 px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white rounded-xl text-xs font-semibold transition-colors shadow-sm"
            >
              <Printer className="w-4 h-4" />
              <span>Print Voucher</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

