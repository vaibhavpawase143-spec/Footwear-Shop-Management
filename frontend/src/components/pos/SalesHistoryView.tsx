import React, { useState, useEffect } from 'react';
import {
  FileText,
  Search,
  Printer,
  Banknote,
  QrCode,
  TrendingUp,
  ShoppingBag,
  RefreshCw,
  Download,
  Share2,
  ExternalLink,
  MessageSquare,
  Link2,
  Check,
  Eye,
  X
} from 'lucide-react';
import { posApi } from '../../api/pos';
import type { Sale, DigitalReceipt, SalesDailySummary } from '../../types/pos';
import { PrintableReceiptModal } from './PrintableReceiptModal';

export const SalesHistoryView: React.FC = () => {
  const [sales, setSales] = useState<Sale[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState('');
  const [paymentFilter, setPaymentFilter] = useState<'ALL' | 'CASH' | 'UPI' | 'SPLIT' | 'CREDIT'>('ALL');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [copiedSaleId, setCopiedSaleId] = useState<number | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [dailySummary, setDailySummary] = useState<SalesDailySummary | null>(null);
  const [selectedReceipt, setSelectedReceipt] = useState<DigitalReceipt | null>(null);
  const [selectedSaleDetails, setSelectedSaleDetails] = useState<Sale | null>(null);
  const [actionSaleId, setActionSaleId] = useState<number | null>(null);

  useEffect(() => {
    loadSales();
    loadSummary();
  }, [page, search]);

  const loadSummary = async () => {
    try {
      const summary = await posApi.getTodaySummary();
      setDailySummary(summary);
    } catch (err) {
      console.error('Failed to load summary:', err);
    }
  };

  const loadSales = async () => {
    try {
      setLoading(true);
      const data = await posApi.getSales({
        search: search.trim() || undefined,
        page,
        size: 15
      });
      setSales(data.content);
      setTotalPages(data.totalPages);
      setTotalElements(data.totalElements);
    } catch (err) {
      console.error('Failed to load sales history:', err);
    } finally {
      setLoading(false);
    }
  };

  const handleReprint = async (saleId: number) => {
    try {
      setActionError(null);
      const receipt = await posApi.getReceipt(saleId);
      setSelectedReceipt(receipt);
    } catch (err) {
      console.error('Failed to fetch receipt:', err);
      setActionError('Could not retrieve digital receipt.');
    }
  };

  const handleDirectPdfDownload = async (sale: Sale) => {
    try {
      setActionSaleId(sale.id);
      setActionError(null);
      await posApi.downloadPdf(sale.id, 'bilingual', `Invoice-${sale.saleNumber}.pdf`);
    } catch (err) {
      console.error('Failed to download PDF:', err);
      setActionError('Could not download PDF invoice.');
    } finally {
      setActionSaleId(null);
    }
  };

  const handleDirectWhatsAppShare = async (sale: Sale) => {
    try {
      setActionSaleId(sale.id);
      setActionError(null);
      const shareData = await posApi.shareWhatsApp(sale.id, sale.customerPhone || undefined);
      window.open(shareData.whatsappUrl, '_blank', 'noopener,noreferrer');
    } catch (err) {
      console.error('Failed to share via WhatsApp:', err);
      setActionError('Could not generate WhatsApp share link.');
    } finally {
      setActionSaleId(null);
    }
  };

  const handleDirectSmsShare = async (sale: Sale) => {
    try {
      setActionSaleId(sale.id);
      setActionError(null);
      const shareData = await posApi.shareSms(sale.id, sale.customerPhone || undefined);
      window.open(shareData.smsUrl, '_blank', 'noopener,noreferrer');
    } catch (err: any) {
      console.error('Failed to share via SMS:', err);
      setActionError(err?.response?.data?.message || 'Customer phone number is required to generate an SMS share link.');
    } finally {
      setActionSaleId(null);
    }
  };

  const handleCopyPublicLink = (sale: Sale) => {
    const url = `${window.location.origin}/?invoice=${sale.publicAccessToken}`;
    navigator.clipboard?.writeText(url);
    setCopiedSaleId(sale.id);
    setTimeout(() => setCopiedSaleId(null), 2000);
  };

  const handleOpenPublicInvoice = (publicAccessToken: string) => {
    const url = `${window.location.origin}/?invoice=${publicAccessToken}`;
    window.open(url, '_blank', 'noopener,noreferrer');
  };

  return (
    <div className="flex flex-col h-full bg-gray-50 overflow-y-auto p-6 space-y-6">
      {actionError && (
        <div className="bg-rose-50 border border-rose-200 text-rose-800 px-4 py-2.5 rounded-xl text-xs flex items-center justify-between">
          <span>{actionError}</span>
          <button type="button" onClick={() => setActionError(null)} className="font-bold ml-3">✕</button>
        </div>
      )}
      {/* View Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2">
            <FileText className="w-7 h-7 text-indigo-600" />
            <span>Sales History &amp; Invoicing</span>
          </h1>
          <p className="text-sm text-gray-500">Track shop orders, download official PDF invoices, share via WhatsApp, and reprint receipts</p>
        </div>
        <button
          onClick={() => {
            loadSales();
            loadSummary();
          }}
          className="flex items-center gap-1.5 px-3.5 py-2 bg-white border border-gray-200 hover:bg-gray-100 text-gray-700 rounded-xl text-xs font-semibold shadow-sm transition-all"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          <span>Refresh</span>
        </button>
      </div>

      {/* Daily Metrics Dashboard Cards */}
      {dailySummary && (
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div className="bg-white border border-gray-200 rounded-2xl p-4 shadow-sm flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wider">Today's Revenue</p>
              <h3 className="text-2xl font-black text-gray-900 mt-1">₹{dailySummary.totalRevenue.toFixed(2)}</h3>
            </div>
            <div className="p-3 bg-indigo-50 text-indigo-600 rounded-xl">
              <TrendingUp className="w-6 h-6" />
            </div>
          </div>

          <div className="bg-white border border-gray-200 rounded-2xl p-4 shadow-sm flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wider">Cash Revenue</p>
              <h3 className="text-2xl font-black text-emerald-600 mt-1">₹{dailySummary.cashRevenue.toFixed(2)}</h3>
            </div>
            <div className="p-3 bg-emerald-50 text-emerald-600 rounded-xl">
              <Banknote className="w-6 h-6" />
            </div>
          </div>

          <div className="bg-white border border-gray-200 rounded-2xl p-4 shadow-sm flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wider">UPI / QR Revenue</p>
              <h3 className="text-2xl font-black text-sky-600 mt-1">₹{dailySummary.upiRevenue.toFixed(2)}</h3>
            </div>
            <div className="p-3 bg-sky-50 text-sky-600 rounded-xl">
              <QrCode className="w-6 h-6" />
            </div>
          </div>

          <div className="bg-white border border-gray-200 rounded-2xl p-4 shadow-sm flex items-center justify-between">
            <div>
              <p className="text-xs font-medium text-gray-500 uppercase tracking-wider">Orders Completed</p>
              <h3 className="text-2xl font-black text-purple-600 mt-1">{dailySummary.totalSalesCount}</h3>
            </div>
            <div className="p-3 bg-purple-50 text-purple-600 rounded-xl">
              <ShoppingBag className="w-6 h-6" />
            </div>
          </div>
        </div>
      )}

      {/* Search & Payment Filter Bar */}
      <div className="bg-white border border-gray-200 rounded-2xl p-4 shadow-sm flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="w-4 h-4 absolute left-3 top-3 text-gray-400" />
          <input
            type="text"
            value={search}
            onChange={e => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search by invoice number (e.g. INV-2026-00001), customer phone or name..."
            className="w-full pl-9 pr-4 py-2 bg-gray-50 border border-gray-200 rounded-xl text-sm focus:ring-2 focus:ring-indigo-500 transition-all"
          />
        </div>
        <select
          aria-label="Filter by payment method"
          value={paymentFilter}
          onChange={e => setPaymentFilter(e.target.value as any)}
          className="h-9 px-3 bg-gray-50 border border-gray-200 rounded-xl text-xs font-medium text-gray-700 focus:ring-2 focus:ring-indigo-500"
        >
          <option value="ALL">All Payments</option>
          <option value="CASH">Cash</option>
          <option value="UPI">UPI</option>
          <option value="SPLIT">Split</option>
          <option value="CREDIT">Credit / Udhaar</option>
        </select>
      </div>

      {/* Sales Table */}
      <div className="bg-white border border-gray-200 rounded-2xl shadow-sm overflow-hidden flex flex-col">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs text-gray-600">
            <thead className="bg-gray-50 border-b border-gray-200 text-gray-500 font-semibold uppercase">
              <tr>
                <th className="py-3 px-4">Invoice #</th>
                <th className="py-3 px-4">Date &amp; Time</th>
                <th className="py-3 px-4">Customer</th>
                <th className="py-3 px-4">Cashier</th>
                <th className="py-3 px-4">Items</th>
                <th className="py-3 px-4">Payment</th>
                <th className="py-3 px-4 text-right">Grand Total</th>
                <th className="py-3 px-4 text-center">Receipt &amp; Delivery Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {loading ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-gray-400">
                    Loading sales records...
                  </td>
                </tr>
              ) : sales.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-gray-400">
                    No sales recorded yet.
                  </td>
                </tr>
              ) : (
                sales
                  .filter(sale => {
                    if (paymentFilter === 'ALL') return true;
                    const methods = (sale.payments || []).map(p => p.paymentMethod);
                    if (paymentFilter === 'SPLIT') return methods.length > 1;
                    if (paymentFilter === 'CREDIT') return (sale.dueAmount ?? 0) > 0 || sale.paymentStatus === 'CREDIT' || sale.paymentStatus === 'PARTIAL';
                    return methods.includes(paymentFilter);
                  })
                  .map(sale => {
                    const paymentMethod =
                      (sale.payments?.length ?? 0) > 1
                        ? 'SPLIT'
                        : sale.payments?.[0]?.paymentMethod || ((sale.dueAmount ?? 0) > 0 ? 'CREDIT' : 'CASH');
                    const isActionLoading = actionSaleId === sale.id;

                  return (
                    <tr key={sale.id} className="hover:bg-gray-50/80 transition-colors">
                      <td className="py-3 px-4 font-bold text-gray-900">
                        <span className="block font-mono">{sale.saleNumber}</span>
                        {sale.publicAccessToken && (
                          <button
                            onClick={() => handleOpenPublicInvoice(sale.publicAccessToken)}
                            className="inline-flex items-center gap-1 text-[10px] text-indigo-600 hover:text-indigo-800 font-medium hover:underline mt-0.5"
                            title="Open Customer Public Invoice Link"
                          >
                            <span>Public Link</span>
                            <ExternalLink className="w-2.5 h-2.5" />
                          </button>
                        )}
                      </td>
                      <td className="py-3 px-4 text-gray-500">
                        {new Date(sale.createdAt).toLocaleString()}
                      </td>
                      <td className="py-3 px-4">
                        {sale.customerName ? (
                          <div>
                            <span className="font-medium text-gray-900">{sale.customerName}</span>
                            {sale.customerPhone && (
                              <p className="text-[10px] text-gray-400">{sale.customerPhone}</p>
                            )}
                          </div>
                        ) : (
                          <span className="text-gray-400 italic">Walk-in</span>
                        )}
                      </td>
                      <td className="py-3 px-4 text-gray-700">{sale.salespersonName}</td>
                      <td className="py-3 px-4">
                        <span className="font-semibold text-gray-900">
                          {sale.items?.reduce((sum, i) => sum + i.quantity, 0) || 0} pairs
                        </span>
                      </td>
                      <td className="py-3 px-4">
                        <span
                          className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold ${
                            paymentMethod === 'UPI'
                              ? 'bg-sky-100 text-sky-800'
                              : 'bg-emerald-100 text-emerald-800'
                          }`}
                        >
                          {paymentMethod === 'UPI' ? <QrCode className="w-3 h-3" /> : <Banknote className="w-3 h-3" />}
                          {paymentMethod}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right font-extrabold text-gray-900 tabular-nums">
                        ₹{sale.grandTotal.toFixed(2)}
                      </td>
                      <td className="py-3 px-4 text-center">
                        <div className="flex items-center justify-center gap-1.5">
                          <button
                            onClick={() => setSelectedSaleDetails(sale)}
                            title="View Sale Details"
                            className="inline-flex items-center gap-1 px-2 py-1 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg text-xs font-semibold transition-all"
                          >
                            <Eye className="w-3.5 h-3.5" />
                            <span>Details</span>
                          </button>
                          {/* Thermal Reprint Modal Button */}
                          <button
                            onClick={() => handleReprint(sale.id)}
                            title="View Thermal Receipt & Digital Delivery Hub"
                            className="inline-flex items-center gap-1 px-2.5 py-1 bg-indigo-50 hover:bg-indigo-600 text-indigo-700 hover:text-white rounded-lg text-xs font-semibold transition-all shadow-xs"
                          >
                            <Printer className="w-3.5 h-3.5" />
                            <span>Receipt</span>
                          </button>

                          {/* Quick PDF Download */}
                          <button
                            onClick={() => handleDirectPdfDownload(sale)}
                            disabled={isActionLoading}
                            title="Download Official Bilingual PDF Invoice"
                            className="p-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg transition-colors"
                          >
                            <Download className="w-3.5 h-3.5" />
                          </button>

                          {/* Quick ESC/POS Thermal Receipt */}
                          <button
                            onClick={() => posApi.downloadEscPos(sale.id, 80, `Receipt-${sale.saleNumber}-80mm.bin`)}
                            disabled={isActionLoading}
                            title="Print ESC/POS (80mm)"
                            className="p-1.5 bg-slate-800 hover:bg-slate-900 text-white rounded-lg transition-colors"
                          >
                            <Printer className="w-3.5 h-3.5" />
                          </button>

                          {/* Quick WhatsApp Share */}
                          <button
                            onClick={() => handleDirectWhatsAppShare(sale)}
                            disabled={isActionLoading}
                            title="Share Invoice on WhatsApp"
                            className="p-1.5 bg-emerald-50 hover:bg-emerald-600 text-emerald-700 hover:text-white rounded-lg transition-colors"
                          >
                            <Share2 className="w-3.5 h-3.5" />
                          </button>

                          {/* Quick SMS Share */}
                          <button
                            onClick={() => handleDirectSmsShare(sale)}
                            disabled={isActionLoading}
                            title="Share Invoice via SMS"
                            className="p-1.5 bg-sky-50 hover:bg-sky-600 text-sky-700 hover:text-white rounded-lg transition-colors"
                          >
                            <MessageSquare className="w-3.5 h-3.5" />
                          </button>

                          {/* Copy Public Invoice Link */}
                          <button
                            onClick={() => handleCopyPublicLink(sale)}
                            title="Copy Public Invoice Link"
                            className="p-1.5 bg-indigo-50 hover:bg-indigo-600 text-indigo-700 hover:text-white rounded-lg transition-colors"
                          >
                            {copiedSaleId === sale.id ? <Check className="w-3.5 h-3.5" /> : <Link2 className="w-3.5 h-3.5" />}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination Footer */}
        {totalPages > 1 && (
          <div className="p-4 border-t border-gray-100 flex items-center justify-between text-xs text-gray-500">
            <span>
              Showing {sales.length} of {totalElements} sales
            </span>
            <div className="flex gap-1">
              <button
                disabled={page === 0}
                onClick={() => setPage(p => Math.max(0, p - 1))}
                className="px-3 py-1 bg-white border border-gray-200 rounded-lg disabled:opacity-50 hover:bg-gray-50"
              >
                Previous
              </button>
              <span className="px-3 py-1 font-semibold text-gray-800">
                Page {page + 1} of {totalPages}
              </span>
              <button
                disabled={page >= totalPages - 1}
                onClick={() => setPage(p => p + 1)}
                className="px-3 py-1 bg-white border border-gray-200 rounded-lg disabled:opacity-50 hover:bg-gray-50"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Sale Details Modal */}
      {selectedSaleDetails && (
        <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4 overflow-y-auto">
          <div className="bg-white rounded-2xl border border-slate-200 shadow-2xl max-w-2xl w-full p-6 space-y-4 text-xs">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h3 className="text-base font-bold text-slate-900 font-mono">{selectedSaleDetails.saleNumber}</h3>
                <p className="text-[11px] text-slate-500">
                  {new Date(selectedSaleDetails.createdAt).toLocaleString()} &middot; Cashier: {selectedSaleDetails.salespersonName}
                </p>
              </div>
              <button
                type="button"
                aria-label="Close sale details"
                onClick={() => setSelectedSaleDetails(null)}
                className="p-1.5 rounded-lg hover:bg-slate-100 text-slate-500"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="grid grid-cols-2 gap-3 bg-slate-50 p-3 rounded-xl border border-slate-200">
              <div>
                <span className="text-slate-500 block">Customer</span>
                <span className="font-semibold text-slate-900">{selectedSaleDetails.customerName || 'Walk-in Customer'}</span>
                {selectedSaleDetails.customerPhone && (
                  <span className="block text-[11px] text-slate-500 tabular-nums">{selectedSaleDetails.customerPhone}</span>
                )}
              </div>
              <div>
                <span className="text-slate-500 block">Payment</span>
                <span className="font-semibold text-slate-900">
                  {selectedSaleDetails.payments?.length
                    ? selectedSaleDetails.payments.map(p => `${p.paymentMethod} ₹${p.amount.toFixed(2)}`).join(' + ')
                    : selectedSaleDetails.paymentStatus}
                </span>
              </div>
            </div>

            <div className="border border-slate-200 rounded-xl overflow-hidden">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-slate-600 font-semibold border-b border-slate-200">
                  <tr>
                    <th className="py-2 px-3">Product &amp; Size</th>
                    <th className="py-2 px-3 text-center">Qty</th>
                    <th className="py-2 px-3 text-right">Price</th>
                    <th className="py-2 px-3 text-right">Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {(selectedSaleDetails.items || []).map(item => (
                    <tr key={item.id}>
                      <td className="py-2 px-3">
                        <span className="font-semibold text-slate-900 block">{item.productName}</span>
                        <span className="text-[11px] text-slate-500">
                          {item.brandName} &middot; {item.sizeSystem} {item.sizeValue} &middot; {item.color}
                        </span>
                      </td>
                      <td className="py-2 px-3 text-center tabular-nums">{item.quantity}</td>
                      <td className="py-2 px-3 text-right tabular-nums">₹{item.unitPrice.toFixed(2)}</td>
                      <td className="py-2 px-3 text-right font-semibold tabular-nums">₹{item.itemTotal.toFixed(2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="flex flex-col items-end space-y-1 pt-2 border-t border-slate-100 tabular-nums">
              <div className="flex justify-between w-56 text-slate-600">
                <span>Subtotal</span>
                <span>₹{selectedSaleDetails.subtotal.toFixed(2)}</span>
              </div>
              {selectedSaleDetails.discountAmount > 0 && (
                <div className="flex justify-between w-56 text-emerald-700">
                  <span>Discount</span>
                  <span>-₹{selectedSaleDetails.discountAmount.toFixed(2)}</span>
                </div>
              )}
              <div className="flex justify-between w-56 text-slate-600">
                <span>Tax ({selectedSaleDetails.taxRate}%)</span>
                <span>₹{selectedSaleDetails.taxAmount.toFixed(2)}</span>
              </div>
              <div className="flex justify-between w-56 text-sm font-bold text-slate-900 border-t border-slate-200 pt-1">
                <span>Grand Total</span>
                <span>₹{selectedSaleDetails.grandTotal.toFixed(2)}</span>
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => {
                  const id = selectedSaleDetails.id;
                  setSelectedSaleDetails(null);
                  handleReprint(id);
                }}
                className="px-3.5 py-2 rounded-lg bg-indigo-600 hover:bg-indigo-700 text-white font-semibold text-xs inline-flex items-center gap-1.5"
              >
                <Printer className="w-3.5 h-3.5" />
                Open Receipt
              </button>
              <button
                type="button"
                onClick={() => setSelectedSaleDetails(null)}
                className="px-3.5 py-2 rounded-lg border border-slate-300 hover:bg-slate-50 text-slate-700 font-semibold text-xs"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Digital Receipt & Delivery Modal */}
      <PrintableReceiptModal
        receipt={selectedReceipt}
        isOpen={Boolean(selectedReceipt)}
        onClose={() => setSelectedReceipt(null)}
      />
    </div>
  );
};
