import React, { useState, useEffect } from 'react';
import { 
  Download, 
  CheckCircle2, 
  Calendar, 
  User, 
  Phone, 
  MapPin, 
  CreditCard, 
  AlertCircle,
  ArrowLeft,
  Sparkles,
  ShieldCheck
} from 'lucide-react';
import { posApi } from '../../api/pos';
import type { PublicInvoice } from '../../types/pos';

interface PublicInvoiceViewProps {
  token: string;
  onBackToApp?: () => void;
}

export const PublicInvoiceView: React.FC<PublicInvoiceViewProps> = ({ token, onBackToApp }) => {
  const [invoice, setInvoice] = useState<PublicInvoice | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const [language, setLanguage] = useState<'bilingual' | 'en'>('bilingual');

  useEffect(() => {
    loadPublicInvoice();
  }, [token]);

  const loadPublicInvoice = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await posApi.getPublicInvoice(token);
      setInvoice(data);
    } catch (err: any) {
      console.error('Failed to load public invoice:', err);
      const retryAfter = err.response?.headers?.['retry-after'];
      setError(
        err.response?.status === 404
          ? 'Invoice not found or invalid access token. Please verify the link or QR code.'
          : (err.response?.status === 429
             ? `Request limit reached. Please wait ${retryAfter ? retryAfter + ' seconds' : 'a minute'} before retrying.`
             : 'Unable to retrieve digital invoice at this moment. Please try again later.')
      );
    } finally {
      setLoading(false);
    }
  };

  const handleDownloadPdf = async () => {
    if (!invoice) return;
    try {
      setDownloading(true);
      await posApi.downloadPublicPdf(token, language, `Invoice-${invoice.saleNumber}.pdf`);
    } catch (err: any) {
      console.error('Failed to download PDF:', err);
      if (err.response?.status === 429) {
        const retryAfter = err.response?.headers?.['retry-after'];
        alert(`Download limit reached. Please wait ${retryAfter ? retryAfter + ' seconds' : 'a moment'} before retrying.`);
      } else {
        alert('Could not download PDF. Please try again.');
      }
    } finally {
      setDownloading(false);
    }
  };

  const currencySymbol = invoice?.currency === 'INR' ? '₹' : (invoice?.currency === 'EUR' ? '€' : '$');
  const cust = invoice?.customization;
  const brandColor = cust?.primaryColor || '#4F46E5';

  if (loading) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-4">
        <div className="bg-white p-8 rounded-2xl shadow-lg border border-slate-200 text-center max-w-sm w-full space-y-4">
          <div className="w-12 h-12 border-4 border-indigo-600 border-t-transparent rounded-full animate-spin mx-auto" />
          <h2 className="text-lg font-bold text-slate-800">Retrieving Digital Invoice...</h2>
          <p className="text-xs text-slate-500">Connecting securely to store invoice server</p>
        </div>
      </div>
    );
  }

  if (error || !invoice) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-4">
        <div className="bg-white p-8 rounded-2xl shadow-lg border border-red-200 text-center max-w-md w-full space-y-4">
          <div className="w-14 h-14 bg-red-50 text-red-600 rounded-full flex items-center justify-center mx-auto">
            <AlertCircle className="w-8 h-8" />
          </div>
          <h2 className="text-xl font-bold text-slate-900">Invoice Unavailable</h2>
          <p className="text-sm text-slate-600 leading-relaxed">{error || 'Invoice not found.'}</p>
          {onBackToApp && (
            <button
              onClick={onBackToApp}
              className="mt-4 inline-flex items-center gap-2 px-4 py-2 bg-slate-800 text-white rounded-xl text-xs font-semibold hover:bg-slate-900 transition-colors"
            >
              <ArrowLeft className="w-4 h-4" />
              Return to Application
            </button>
          )}
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-100 via-indigo-50/30 to-slate-100 py-8 px-4 sm:px-6 lg:px-8">
      <div className="max-w-3xl mx-auto space-y-6">
        {/* Top Control Bar */}
        <div className="flex flex-wrap items-center justify-between gap-3 bg-white/90 backdrop-blur-md p-4 rounded-2xl border border-slate-200 shadow-sm">
          <div className="flex items-center gap-2 text-indigo-700">
            <ShieldCheck className="w-5 h-5 text-emerald-600" />
            <span className="text-xs font-bold uppercase tracking-wider text-slate-700">Verified Customer Invoice</span>
          </div>

          <div className="flex items-center gap-2">
            <div className="flex bg-slate-100 p-0.5 rounded-lg text-xs font-medium">
              <button
                type="button"
                onClick={() => setLanguage('bilingual')}
                className={`px-2.5 py-1 rounded-md transition-all ${
                  language === 'bilingual' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                }`}
              >
                मराठी / EN
              </button>
              <button
                type="button"
                onClick={() => setLanguage('en')}
                className={`px-2.5 py-1 rounded-md transition-all ${
                  language === 'en' ? 'bg-white shadow text-indigo-700 font-bold' : 'text-slate-600'
                }`}
              >
                English
              </button>
            </div>

            <button
              onClick={handleDownloadPdf}
              disabled={downloading}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white rounded-xl text-xs font-semibold shadow-sm transition-all"
            >
              <Download className="w-3.5 h-3.5" />
              <span>{downloading ? 'Generating...' : 'Download PDF'}</span>
            </button>

            {onBackToApp && (
              <button
                onClick={onBackToApp}
                className="px-3 py-1.5 border border-slate-200 text-slate-600 hover:bg-slate-100 rounded-xl text-xs font-medium transition-colors"
              >
                Back
              </button>
            )}
          </div>
        </div>

        {/* Invoice Card Container */}
        <div className="bg-white rounded-3xl shadow-xl border border-slate-200 overflow-hidden">
          {/* Header Banner */}
          <div 
            className="p-6 sm:p-8 text-white relative"
            style={{ backgroundColor: brandColor }}
          >
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div>
                {cust?.logoUrl && (
                  <div className={`mb-3 flex ${cust.logoPosition === 'LEFT' ? 'justify-start' : (cust.logoPosition === 'RIGHT' ? 'justify-end' : 'justify-start')}`}>
                    <img
                      src={cust.logoUrl}
                      alt="Shop Logo"
                      className={`object-contain bg-white/10 backdrop-blur-md p-1.5 rounded-2xl border border-white/20 ${
                        cust.logoSize === 'SMALL' ? 'h-10' : (cust.logoSize === 'LARGE' ? 'h-20' : 'h-14')
                      }`}
                    />
                  </div>
                )}
                <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white/10 backdrop-blur-md text-[11px] font-semibold tracking-wide text-indigo-100 mb-2">
                  <Sparkles className="w-3.5 h-3.5 text-amber-300" />
                  E-RECEIPT &bull; डिजिटल पावती
                </div>
                <h1 className="text-2xl sm:text-3xl font-black tracking-tight">{invoice.storeName}</h1>
                {invoice.storeAddress && (
                  <p className="text-xs text-indigo-100 mt-1 flex items-center gap-1">
                    <MapPin className="w-3.5 h-3.5 shrink-0" />
                    <span>{invoice.storeAddress}</span>
                  </p>
                )}
                {invoice.storePhone && (
                  <p className="text-xs text-indigo-100 mt-0.5 flex items-center gap-1">
                    <Phone className="w-3.5 h-3.5 shrink-0" />
                    <span>{invoice.storePhone}</span>
                  </p>
                )}
                {invoice.taxNumber && (
                  <p className="text-xs font-mono text-indigo-200 mt-0.5">GST/Tax: {invoice.taxNumber}</p>
                )}
              </div>

              <div className="text-left sm:text-right bg-white/10 backdrop-blur-md p-3.5 rounded-2xl border border-white/10">
                <span className="text-[10px] uppercase font-bold tracking-wider text-indigo-200 block">Invoice Number</span>
                <span className="text-lg font-black font-mono tracking-wide text-white">{invoice.saleNumber}</span>
                <div className="mt-1 flex items-center sm:justify-end gap-1.5 text-xs text-emerald-400 font-semibold">
                  <CheckCircle2 className="w-4 h-4" />
                  <span>PAID FULLY</span>
                </div>
              </div>
            </div>
          </div>

          {/* Meta Details Strip */}
          <div className="p-6 bg-slate-50 border-b border-slate-200 grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs">
            <div>
              <span className="text-slate-400 font-medium block">Date &amp; Time (दिनांक):</span>
              <span className="font-semibold text-slate-800 flex items-center gap-1.5 mt-0.5">
                <Calendar className="w-3.5 h-3.5 text-indigo-600" />
                {new Date(invoice.createdAt).toLocaleString()}
              </span>
            </div>

            <div>
              <span className="text-slate-400 font-medium block">Customer (ग्राहक):</span>
              <span className="font-semibold text-slate-800 flex items-center gap-1.5 mt-0.5">
                <User className="w-3.5 h-3.5 text-indigo-600" />
                {invoice.customerName || 'Valued Walk-in Customer'}
              </span>
            </div>

            <div>
              <span className="text-slate-400 font-medium block">Contact (संपर्क):</span>
              <span className="font-semibold text-slate-800 flex items-center gap-1.5 mt-0.5">
                <Phone className="w-3.5 h-3.5 text-indigo-600" />
                {invoice.customerPhone || 'N/A'}
              </span>
            </div>
          </div>

          {/* Purchased Items Table */}
          <div className="p-6">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-3">
              Footwear Items / खरेदी केलेले पादत्राणे
            </h3>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b-2 border-slate-200 text-slate-500 font-bold uppercase text-[10px]">
                    <th className="py-2.5 px-3">Item &amp; Details</th>
                    <th className="py-2.5 px-3">Size &amp; Color</th>
                    <th className="py-2.5 px-3 text-center">Qty</th>
                    <th className="py-2.5 px-3 text-right">Price</th>
                    <th className="py-2.5 px-3 text-right">Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {invoice.items.map((item, idx) => (
                    <tr key={idx} className="hover:bg-slate-50/60">
                      <td className="py-3 px-3">
                        <span className="font-bold text-slate-900 block">{item.productName}</span>
                        <div className="text-[10px] text-slate-400 space-x-2">
                          {item.brandName && <span>Brand: {item.brandName}</span>}
                          {item.articleNumber && <span>Art: {item.articleNumber}</span>}
                        </div>
                      </td>
                      <td className="py-3 px-3">
                        <div className="font-semibold text-slate-700">Size: {item.sizeValue}</div>
                        <span className="text-[10px] text-slate-500">{item.color}</span>
                      </td>
                      <td className="py-3 px-3 text-center font-bold text-slate-800">{item.quantity}</td>
                      <td className="py-3 px-3 text-right font-medium text-slate-600">
                        {currencySymbol}{item.unitPrice.toFixed(2)}
                      </td>
                      <td className="py-3 px-3 text-right font-bold text-slate-900">
                        {currencySymbol}{item.itemTotal.toFixed(2)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Financial Breakdown Section */}
          <div className="p-6 bg-slate-50 border-t border-slate-200">
            <div className="flex flex-col sm:flex-row justify-between gap-6">
              {/* Payment Methods Breakdown */}
              <div className="sm:w-1/2 space-y-2">
                <span className="text-[11px] font-bold uppercase tracking-wider text-slate-500 flex items-center gap-1.5">
                  <CreditCard className="w-3.5 h-3.5 text-indigo-600" />
                  Payment Details (पेमेंट माहिती)
                </span>
                <div className="bg-white p-3 rounded-xl border border-slate-200 space-y-1.5 text-xs">
                  {invoice.payments.map((p, idx) => (
                    <div key={idx} className="flex justify-between items-center text-slate-700">
                      <span className="font-medium flex items-center gap-1">
                        {p.paymentMethod === 'UPI' ? 'UPI / QR' : 'Cash Tender'}
                        {p.upiReference && <span className="text-[10px] text-slate-400">({p.upiReference})</span>}
                      </span>
                      <span className="font-bold text-slate-900">{currencySymbol}{p.amount.toFixed(2)}</span>
                    </div>
                  ))}
                  {invoice.changeAmount && invoice.changeAmount > 0 ? (
                    <div className="flex justify-between items-center text-emerald-600 font-bold border-t border-slate-100 pt-1 text-[11px]">
                      <span>Change Returned (परत):</span>
                      <span>{currencySymbol}{invoice.changeAmount.toFixed(2)}</span>
                    </div>
                  ) : null}
                </div>
              </div>

              {/* Totals Summary */}
              <div className="sm:w-1/2 bg-white p-4 rounded-xl border border-slate-200 space-y-2 text-xs">
                <div className="flex justify-between text-slate-600">
                  <span>Subtotal (एकूण रक्कम):</span>
                  <span className="font-semibold">{currencySymbol}{invoice.subtotal.toFixed(2)}</span>
                </div>
                {invoice.discountAmount > 0 && (
                  <div className="flex justify-between text-emerald-600">
                    <span>Discount (सूट):</span>
                    <span className="font-semibold">-{currencySymbol}{invoice.discountAmount.toFixed(2)}</span>
                  </div>
                )}
                {invoice.taxAmount > 0 && (
                  <div className="flex justify-between text-slate-600">
                    <span>GST / Tax (कर):</span>
                    <span className="font-semibold">+{currencySymbol}{invoice.taxAmount.toFixed(2)}</span>
                  </div>
                )}
                <div className="pt-2 border-t border-slate-200 flex justify-between items-center text-base font-black text-slate-900">
                  <span>GRAND TOTAL (अंतिम रक्कम):</span>
                  <span className="text-indigo-600">{currencySymbol}{invoice.grandTotal.toFixed(2)}</span>
                </div>
              </div>
            </div>
          </div>

          {/* Footer Terms & Thank You */}
          <div className={`p-6 border-t border-slate-200 space-y-2 text-xs text-slate-500 ${cust?.textAlignment === 'LEFT' ? 'text-left' : 'text-center'}`}>
            <p className="font-semibold text-slate-800 text-sm">
              {cust?.thankYouMessage || invoice.receiptFooterMessage || 'Thank you for shopping with us! पुन्हा भेट द्या!'}
            </p>
            {(cust?.showReturnPolicy ?? true) && (
              <p className="text-[11px] text-slate-500 italic max-w-xl mx-auto">
                {cust?.returnPolicyText || 'Goods once sold can be exchanged within 7 days in unworn condition along with this invoice.'}
              </p>
            )}
            {cust?.footerMessage && (
              <p className="text-[10px] text-slate-400">{cust.footerMessage}</p>
            )}
            <div className="pt-2 text-[10px] text-slate-400">
              Powered by Footwear SaaS &bull; Secure Digital Delivery System
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
