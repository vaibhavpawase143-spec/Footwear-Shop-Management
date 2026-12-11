import React, { useState } from 'react';
import type { DigitalReceipt } from '../../types/pos';
import { 
  Printer, 
  X, 
  FileText, 
  CheckCircle2, 
  Download, 
  Share2, 
  QrCode, 
  Copy, 
  Check, 
  MessageSquare
} from 'lucide-react';
import { posApi } from '../../api/pos';

interface PrintableReceiptModalProps {
  receipt: DigitalReceipt | null;
  isOpen: boolean;
  onClose: () => void;
}

export const PrintableReceiptModal: React.FC<PrintableReceiptModalProps> = ({ receipt, isOpen, onClose }) => {
  const cust = receipt?.customization;
  const [paperSize, setPaperSize] = useState<'58mm' | '80mm' | 'a4'>(
    cust?.defaultPaperSize === '58MM' ? '58mm' : '80mm'
  );
  const [pdfLang, setPdfLang] = useState<'bilingual' | 'en'>('bilingual');
  const [pdfDownloading, setPdfDownloading] = useState(false);

  // WhatsApp & SMS Sharing State
  const [phoneInput, setPhoneInput] = useState<string>(receipt?.customerPhone || '');
  const [sharingWhatsApp, setSharingWhatsApp] = useState(false);
  const [sharingSms, setSharingSms] = useState(false);
  const [shareSuccessMessage, setShareSuccessMessage] = useState<string | null>(null);
  const [shareErrorMessage, setShareErrorMessage] = useState<string | null>(null);

  // Copy Link State
  const [copiedLink, setCopiedLink] = useState(false);

  // Update phone input when receipt changes
  React.useEffect(() => {
    if (receipt?.customerPhone) {
      setPhoneInput(receipt.customerPhone);
    } else {
      setPhoneInput('');
    }
    setShareSuccessMessage(null);
    setCopiedLink(false);
  }, [receipt]);

  if (!isOpen || !receipt) return null;

  const handlePrint = () => {
    window.print();
  };

  const handleDownloadPdf = async () => {
    try {
      setPdfDownloading(true);
      await posApi.downloadPdf(receipt.saleId, pdfLang, `Invoice-${receipt.saleNumber}.pdf`);
    } catch (err) {
      console.error('Failed to download invoice PDF:', err);
      setShareErrorMessage('Could not download invoice PDF. Please try again.');
    } finally {
      setPdfDownloading(false);
    }
  };

  const handleShareWhatsApp = async () => {
    try {
      setSharingWhatsApp(true);
      setShareSuccessMessage(null);
      setShareErrorMessage(null);
      const shareData = await posApi.shareWhatsApp(receipt.saleId, phoneInput.trim() || undefined);
      
      // Open WhatsApp link in new tab
      window.open(shareData.whatsappUrl, '_blank', 'noopener,noreferrer');
      setShareSuccessMessage(
        shareData.recipientPhone
          ? `WhatsApp link generated for ${shareData.recipientPhone}. Opening WhatsApp...`
          : 'WhatsApp share link generated. Opening WhatsApp...'
      );
    } catch (err: any) {
      console.error('Failed to share via WhatsApp:', err);
      setShareErrorMessage('Failed to generate WhatsApp share link. Please try again.');
    } finally {
      setSharingWhatsApp(false);
    }
  };

  const handleShareSms = async () => {
    try {
      setSharingSms(true);
      setShareSuccessMessage(null);
      setShareErrorMessage(null);
      const shareData = await posApi.shareSms(receipt.saleId, phoneInput.trim() || undefined);
      window.open(shareData.smsUrl, '_blank', 'noopener,noreferrer');
      setShareSuccessMessage(
        shareData.recipientPhone
          ? `SMS link generated for ${shareData.recipientPhone}. Opening SMS app...`
          : 'SMS share link generated. Opening SMS app...'
      );
    } catch (err: any) {
      console.error('Failed to share via SMS:', err);
      setShareErrorMessage(err?.response?.data?.message || 'Customer phone number is required to generate an SMS invoice link.');
    } finally {
      setSharingSms(false);
    }
  };

  const handleCopyLink = () => {
    const publicUrl = `${window.location.origin}/?invoice=${receipt.publicAccessToken}`;
    navigator.clipboard.writeText(publicUrl);
    setCopiedLink(true);
    setTimeout(() => setCopiedLink(false), 2500);
  };

  const currencySymbol = receipt.currency === 'INR' ? '₹' : (receipt.currency === 'EUR' ? '€' : '$');
  const publicQrUrl = posApi.getPublicQrUrl(receipt.publicAccessToken);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm p-4 overflow-y-auto">
      <div className="relative w-full max-w-4xl bg-white rounded-3xl shadow-2xl flex flex-col max-h-[92vh] overflow-hidden">
        {/* Modal Header */}
        <div className="flex items-center justify-between p-4 px-6 border-b border-gray-100 bg-gray-50/80 rounded-t-3xl">
          <div className="flex items-center gap-2 text-gray-900 font-semibold">
            <FileText className="w-5 h-5 text-indigo-600" />
            <span className="text-base font-bold">Billing &amp; Digital Invoice Delivery</span>
            <span className="text-xs px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-bold flex items-center gap-1">
              <CheckCircle2 className="w-3.5 h-3.5" /> Paid &bull; {receipt.saleNumber}
            </span>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-gray-400 hover:text-gray-700 hover:bg-gray-200/60 rounded-xl transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Modal Body: Left column thermal receipt, Right column Digital Delivery Actions */}
        <div className="flex-1 overflow-y-auto p-6 bg-slate-100/70 grid grid-cols-1 md:grid-cols-12 gap-6">
          {/* Thermal Receipt Preview (Cols 1-7) */}
          <div className="md:col-span-7 flex flex-col items-center">
            {/* Top Paper Format Switcher */}
            <div className="w-full flex items-center justify-between mb-3 px-2 print:hidden">
              <span className="text-xs font-semibold text-gray-600 uppercase tracking-wide">
                Invoice Print Preview
              </span>
              <div className="flex bg-gray-200 p-0.5 rounded-lg text-xs font-medium">
                <button
                  type="button"
                  onClick={() => setPaperSize('58mm')}
                  className={`px-2.5 py-1 rounded-md transition-all ${
                    paperSize === '58mm' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-gray-600'
                  }`}
                >
                  58mm Roll
                </button>
                <button
                  type="button"
                  onClick={() => setPaperSize('80mm')}
                  className={`px-2.5 py-1 rounded-md transition-all ${
                    paperSize === '80mm' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-gray-600'
                  }`}
                >
                  80mm Roll
                </button>
                <button
                  type="button"
                  onClick={() => setPaperSize('a4')}
                  className={`px-2.5 py-1 rounded-md transition-all ${
                    paperSize === 'a4' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-gray-600'
                  }`}
                >
                  A4 Invoice
                </button>
              </div>
            </div>

            {/* Printable Receipt / Invoice Paper */}
            <div
              id="printable-receipt"
              className={`bg-white shadow-lg border border-gray-200 p-6 text-xs text-gray-800 transition-all rounded-lg ${
                paperSize === '58mm'
                  ? 'w-[320px] font-mono'
                  : paperSize === 'a4'
                  ? 'w-full max-w-[580px] font-sans'
                  : 'w-[400px] font-mono'
              }`}
              style={paperSize === 'a4' ? undefined : { fontFamily: "'Courier New', Courier, monospace" }}
            >
              {/* Store Header */}
              <div className={`pb-3 border-b border-dashed border-gray-300 ${cust?.textAlignment === 'LEFT' ? 'text-left' : 'text-center'}`}>
                {cust?.logoUrl && (
                  <div className={`mb-2 flex ${cust.logoPosition === 'LEFT' ? 'justify-start' : (cust.logoPosition === 'RIGHT' ? 'justify-end' : 'justify-center')}`}>
                    <img
                      src={cust.logoUrl}
                      alt="Store Logo"
                      className={`object-contain ${cust.logoSize === 'SMALL' ? 'h-7' : (cust.logoSize === 'LARGE' ? 'h-14' : 'h-10')}`}
                    />
                  </div>
                )}
                <h2
                  className="text-base font-bold uppercase tracking-wider"
                  style={{ color: cust?.primaryColor || '#000000' }}
                >
                  {receipt.storeName}
                </h2>
                {receipt.storeAddress && (
                  <p className="text-[11px] text-gray-600 mt-0.5 whitespace-pre-line">{receipt.storeAddress}</p>
                )}
                {receipt.storePhone && (
                  <p className="text-[11px] text-gray-600">Tel: {receipt.storePhone}</p>
                )}
                {receipt.taxNumber && (
                  <p className="text-[11px] text-gray-700 font-semibold mt-0.5">GSTIN: {receipt.taxNumber}</p>
                )}
                {(cust?.headerMessage || receipt.receiptHeaderMessage) && (
                  <p className="text-[10px] text-gray-500 italic mt-1">
                    {cust?.headerMessage || receipt.receiptHeaderMessage}
                  </p>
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
                {(cust?.showCustomerDetails ?? true) && receipt.customerName && (
                  <div className="flex justify-between">
                    <span className="text-gray-500">Customer:</span>
                    <span>{receipt.customerName} {receipt.customerPhone ? `(${receipt.customerPhone})` : ''}</span>
                  </div>
                )}
              </div>

              {/* Line Items Table */}
              <div className="py-2.5 border-b border-dashed border-gray-300">
                <div className="flex justify-between font-bold border-b border-gray-200 pb-1 mb-1.5 text-[10px] uppercase">
                  <span className="w-1/2">Item / Details</span>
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
                        {(cust?.showBrand ?? true) && item.brandName ? `${item.brandName} • ` : ''}
                        {(cust?.showSize ?? true) && `Size: ${item.sizeValue} `}
                        {(cust?.showColor ?? true) && `• ${item.color} `}
                        {(cust?.showSku ?? true) && `• SKU: ${item.sku}`}
                        {(cust?.showDiscount ?? true) && item.discountAmount > 0 && ` • Disc: -${currencySymbol}${item.discountAmount.toFixed(2)}`}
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
                {(cust?.showDiscount ?? true) && receipt.discountAmount > 0 && (
                  <div className="flex justify-between text-emerald-700">
                    <span>Discount:</span>
                    <span>-{currencySymbol}{receipt.discountAmount.toFixed(2)}</span>
                  </div>
                )}
                {(cust?.showTaxBreakdown ?? true) && receipt.taxAmount > 0 && (
                  <>
                    <div className="flex justify-between text-gray-600 tabular-nums">
                      <span>GST (CGST + SGST):</span>
                      <span>+{currencySymbol}{receipt.taxAmount.toFixed(2)}</span>
                    </div>
                    <div className="flex justify-between text-[10px] text-gray-500 pl-2 tabular-nums">
                      <span>CGST (50%) / SGST (50%):</span>
                      <span>
                        {currencySymbol}{(receipt.taxAmount / 2).toFixed(2)} / {currencySymbol}{(receipt.taxAmount / 2).toFixed(2)}
                      </span>
                    </div>
                  </>
                )}
                <div
                  className="flex justify-between text-sm font-bold border-t border-gray-200 pt-1.5 mt-1"
                  style={{ color: cust?.primaryColor || '#000000' }}
                >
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
                {receipt.changeAmount && receipt.changeAmount > 0 ? (
                  <div className="flex justify-between items-center text-[10px] text-emerald-700 font-bold border-t border-dashed border-gray-200 pt-1">
                    <span>Change Returned:</span>
                    <span>{currencySymbol}{receipt.changeAmount.toFixed(2)}</span>
                  </div>
                ) : null}
              </div>

              {/* Thermal Receipt Footer */}
              <div className={`pt-3 text-[10px] text-gray-500 space-y-1 ${cust?.textAlignment === 'LEFT' ? 'text-left' : 'text-center'}`}>
                {cust?.thankYouMessage ? (
                  <p className="font-medium text-gray-800">{cust.thankYouMessage}</p>
                ) : (
                  <p className="font-medium text-gray-700">
                    {receipt.receiptFooterMessage || 'Thank you! Visit again · धन्यवाद! पुन्हा भेट द्या'}
                  </p>
                )}
                {(cust?.showReturnPolicy ?? true) && (
                  <p className="text-[9px]">
                    {cust?.returnPolicyText || 'Goods once sold can be exchanged within 7 days in original condition.'}
                  </p>
                )}
                {cust?.footerMessage && (
                  <p className="text-[9px] text-gray-400">{cust.footerMessage}</p>
                )}
                <p className="text-[9px] pt-1 text-gray-400">*** Powered by Footwear Shop SaaS ***</p>
              </div>
            </div>
          </div>

          {/* Digital Delivery Column (Cols 8-12) */}
          <div className="md:col-span-5 space-y-5">
            {/* Section A: Professional PDF Invoice */}
            <div className="bg-white rounded-2xl p-5 border border-slate-200 shadow-sm space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2 text-slate-800 font-bold text-sm">
                  <FileText className="w-4 h-4 text-indigo-600" />
                  <span>Download PDF Invoice</span>
                </div>
                {/* Language Picker */}
                <div className="flex bg-slate-100 p-0.5 rounded-lg text-xs font-medium">
                  <button
                    type="button"
                    onClick={() => setPdfLang('bilingual')}
                    className={`px-2 py-0.5 rounded-md transition-all ${
                      pdfLang === 'bilingual' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                    }`}
                  >
                    मराठी / EN
                  </button>
                  <button
                    type="button"
                    onClick={() => setPdfLang('en')}
                    className={`px-2 py-0.5 rounded-md transition-all ${
                      pdfLang === 'en' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                    }`}
                  >
                    English
                  </button>
                </div>
              </div>

              <p className="text-xs text-slate-500 leading-relaxed">
                Generate high-resolution A4 tax invoice featuring bilingual Marathi/English labels and embedded digital QR code.
              </p>

              <button
                onClick={handleDownloadPdf}
                disabled={pdfDownloading}
                className="w-full flex items-center justify-center gap-2 py-2.5 px-4 bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white rounded-xl text-xs font-semibold shadow-sm transition-all"
              >
                <Download className="w-4 h-4" />
                <span>{pdfDownloading ? 'Generating PDF...' : 'Download Official PDF Invoice'}</span>
              </button>
              <button
                type="button"
                onClick={() => posApi.downloadEscPos(receipt.saleId, paperSize === '58mm' ? 58 : 80)}
                className="w-full flex items-center justify-center gap-2 py-2 px-4 bg-slate-800 hover:bg-slate-900 text-white rounded-xl text-xs font-semibold shadow-sm transition-all"
              >
                <Printer className="w-4 h-4" />
                <span>Print ESC/POS ({paperSize})</span>
              </button>
            </div>

            {/* Section B: WhatsApp Instant Bill Sharing */}
            <div className="bg-white rounded-2xl p-5 border border-slate-200 shadow-sm space-y-3">
              <div className="flex items-center gap-2 text-slate-800 font-bold text-sm">
                <MessageSquare className="w-4 h-4 text-emerald-600" />
                <span>WhatsApp Bill Sharing</span>
              </div>

              <p className="text-xs text-slate-500 leading-relaxed">
                Send a secure customer invoice link via WhatsApp. No paid third-party API required.
              </p>

              <div className="space-y-2">
                <label className="text-[11px] font-semibold text-slate-600 block">
                  Customer Mobile Number:
                </label>
                <div className="flex gap-2">
                  <input
                    type="tel"
                    value={phoneInput}
                    onChange={(e) => setPhoneInput(e.target.value)}
                    placeholder="e.g. 9876543210"
                    className="flex-1 px-3 py-2 text-xs bg-slate-50 border border-slate-200 rounded-xl focus:ring-2 focus:ring-emerald-500 transition-all font-mono"
                  />
                  <button
                    onClick={handleShareWhatsApp}
                    disabled={sharingWhatsApp || sharingSms}
                    className="flex items-center gap-1.5 px-3.5 py-2 bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white rounded-xl text-xs font-semibold shadow-sm transition-all"
                  >
                    <Share2 className="w-3.5 h-3.5" />
                    <span>{sharingWhatsApp ? 'Preparing...' : 'WhatsApp'}</span>
                  </button>
                  <button
                    onClick={handleShareSms}
                    disabled={sharingSms || sharingWhatsApp}
                    className="flex items-center gap-1.5 px-3.5 py-2 bg-sky-600 hover:bg-sky-700 disabled:opacity-50 text-white rounded-xl text-xs font-semibold shadow-sm transition-all"
                  >
                    <MessageSquare className="w-3.5 h-3.5" />
                    <span>{sharingSms ? 'Preparing...' : 'Share via SMS'}</span>
                  </button>
                </div>
              </div>

              {shareErrorMessage && (
                <div className="p-2.5 bg-rose-50 border border-rose-200 rounded-xl text-[11px] text-rose-800">
                  {shareErrorMessage}
                </div>
              )}

              {shareSuccessMessage && (
                <div className="p-2.5 bg-emerald-50 border border-emerald-200 rounded-xl text-[11px] text-emerald-800 flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                  <span>{shareSuccessMessage}</span>
                </div>
              )}
            </div>

            {/* Section C: Customer QR Digital Invoice & Public Link */}
            <div className="bg-white rounded-2xl p-5 border border-slate-200 shadow-sm space-y-3">
              <div className="flex items-center gap-2 text-slate-800 font-bold text-sm">
                <QrCode className="w-4 h-4 text-indigo-600" />
                <span>Customer QR Digital Invoice</span>
              </div>

              <p className="text-xs text-slate-500 leading-relaxed">
                Scan with any smartphone camera to view the tamper-proof digital invoice without requiring login.
              </p>

              <div className="flex items-center gap-4 bg-slate-50 p-3 rounded-xl border border-slate-200">
                <img
                  src={publicQrUrl}
                  alt="Invoice QR Code"
                  className="w-24 h-24 bg-white p-1 rounded-lg border border-slate-200 shadow-xs shrink-0"
                />
                <div className="space-y-2 text-xs">
                  <span className="font-semibold text-slate-700 block">Public Token Masked:</span>
                  <span className="font-mono text-[10px] text-slate-500 block truncate max-w-[170px]" title={receipt.publicAccessToken}>
                    {receipt.publicAccessToken}
                  </span>
                  <button
                    onClick={handleCopyLink}
                    className="inline-flex items-center gap-1 px-2.5 py-1.5 bg-white border border-slate-200 hover:bg-slate-100 text-slate-700 rounded-lg text-xs font-medium transition-colors shadow-2xs"
                  >
                    {copiedLink ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                    <span>{copiedLink ? 'Copied Link!' : 'Copy Public Link'}</span>
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Modal Footer */}
        <div className="flex items-center justify-between p-4 px-6 border-t border-gray-100 bg-gray-50/80 rounded-b-3xl">
          <p className="text-xs text-gray-500">
            Compliant with multi-tenant data isolation &amp; guest access tokens.
          </p>
          <div className="flex items-center gap-2">
            <button
              onClick={onClose}
              className="px-4 py-2 border border-gray-200 hover:bg-gray-100 rounded-xl text-xs font-medium text-gray-700 transition-colors"
            >
              Close
            </button>
            <button
              type="button"
              onClick={handlePrint}
              className="flex items-center gap-1.5 px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white rounded-xl text-xs font-semibold transition-colors shadow-sm"
            >
              <Printer className="w-4 h-4" />
              <span>Print Invoice</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
