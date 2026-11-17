import { useState, useEffect } from 'react';
import { Button } from '@/components/ui/button';
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { gstApi } from '@/api/gst';
import type { GstInvoice } from '@/types/gst';
import { FileText, Eye, Ban, CheckCircle2, AlertCircle, QrCode } from 'lucide-react';

export function GstInvoiceList() {
  const [invoices, setInvoices] = useState<GstInvoice[]>([]);
  const [loading, setLoading] = useState(false);
  const [selectedInvoice, setSelectedInvoice] = useState<GstInvoice | null>(null);
  const [cancelModalInvoice, setCancelModalInvoice] = useState<GstInvoice | null>(null);
  const [cancelReason, setCancelReason] = useState('');
  const [msg, setMsg] = useState<{ text: string; type: 'success' | 'error' } | null>(null);

  useEffect(() => {
    loadInvoices();
  }, []);

  const loadInvoices = async () => {
    setLoading(true);
    try {
      const data = await gstApi.getInvoices();
      setInvoices(data);
    } catch (e: any) {
      setMsg({ text: 'Failed to load invoices: ' + (e.response?.data?.message || e.message), type: 'error' });
    } finally {
      setLoading(false);
    }
  };

  const handleCancelInvoice = async () => {
    if (!cancelModalInvoice || !cancelReason.trim()) return;
    try {
      await gstApi.cancelInvoice(cancelModalInvoice.invoiceId, cancelReason.trim());
      setMsg({ text: `Invoice ${cancelModalInvoice.invoiceNumber} cancelled successfully`, type: 'success' });
      setCancelModalInvoice(null);
      setCancelReason('');
      loadInvoices();
    } catch (e: any) {
      setMsg({ text: 'Failed to cancel invoice: ' + (e.response?.data?.message || e.message), type: 'error' });
    }
  };

  return (
    <div className="space-y-6">
      {msg && (
        <div
          className={`p-4 rounded-lg text-sm flex items-center gap-2 ${
            msg.type === 'success' ? 'bg-emerald-50 text-emerald-800 border border-emerald-200' : 'bg-rose-50 text-rose-800 border border-rose-200'
          }`}
        >
          {msg.type === 'success' ? <CheckCircle2 className="w-5 h-5 text-emerald-600" /> : <AlertCircle className="w-5 h-5 text-rose-600" />}
          {msg.text}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle className="text-lg flex items-center gap-2">
            <FileText className="w-5 h-5 text-indigo-600" />
            GST Invoices & Historical Records
          </CardTitle>
          <CardDescription>
            Financial Year gapless sequential invoices. Historical tax bills are permanently immutable.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm text-left border-collapse">
              <thead>
                <tr className="border-b bg-slate-50 text-slate-600">
                  <th className="py-3 px-4 font-semibold">Invoice Number</th>
                  <th className="py-3 px-4 font-semibold">Type</th>
                  <th className="py-3 px-4 font-semibold">Customer / GSTIN</th>
                  <th className="py-3 px-4 font-semibold text-right">Taxable (₹)</th>
                  <th className="py-3 px-4 font-semibold text-right">Tax (₹)</th>
                  <th className="py-3 px-4 font-semibold text-right">Total (₹)</th>
                  <th className="py-3 px-4 font-semibold text-center">Status</th>
                  <th className="py-3 px-4 font-semibold text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y text-slate-700">
                {loading ? (
                  <tr>
                    <td colSpan={8} className="py-8 text-center text-slate-400">Loading invoices...</td>
                  </tr>
                ) : invoices.length === 0 ? (
                  <tr>
                    <td colSpan={8} className="py-8 text-center text-slate-400">
                      No GST invoices issued yet. Invoices are automatically generated upon POS checkout.
                    </td>
                  </tr>
                ) : (
                  invoices.map((inv) => (
                    <tr key={inv.invoiceId} className="hover:bg-slate-50">
                      <td className="py-3 px-4 font-mono font-medium text-slate-900">{inv.invoiceNumber}</td>
                      <td className="py-3 px-4">
                        <Badge variant="outline" className="text-xs">
                          {inv.invoiceType}
                        </Badge>
                      </td>
                      <td className="py-3 px-4">
                        <div className="font-medium text-slate-900">{inv.buyerLegalName || 'Counter Cash Sale'}</div>
                        {inv.buyerGstin && <div className="text-xs font-mono text-slate-500">{inv.buyerGstin}</div>}
                      </td>
                      <td className="py-3 px-4 text-right font-mono">₹{inv.totalTaxableAmount?.toFixed(2)}</td>
                      <td className="py-3 px-4 text-right font-mono text-indigo-600">₹{inv.totalTaxAmount?.toFixed(2)}</td>
                      <td className="py-3 px-4 text-right font-mono font-bold text-slate-900">₹{inv.grandTotal?.toFixed(2)}</td>
                      <td className="py-3 px-4 text-center">
                        <Badge variant={inv.invoiceStatus === 'ACTIVE' ? 'default' : 'destructive'} className="text-xs">
                          {inv.invoiceStatus}
                        </Badge>
                      </td>
                      <td className="py-3 px-4 text-right space-x-2">
                        <Button
                          size="sm"
                          variant="ghost"
                          onClick={() => setSelectedInvoice(inv)}
                          className="h-8 w-8 p-0"
                          title="View Details"
                        >
                          <Eye className="w-4 h-4 text-slate-600" />
                        </Button>
                        {inv.invoiceStatus === 'ACTIVE' && (
                          <Button
                            size="sm"
                            variant="ghost"
                            onClick={() => setCancelModalInvoice(inv)}
                            className="h-8 w-8 p-0 text-rose-600 hover:text-rose-700 hover:bg-rose-50"
                            title="Cancel Invoice"
                          >
                            <Ban className="w-4 h-4" />
                          </Button>
                        )}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      {/* Invoice Details Modal */}
      {selectedInvoice && (
        <div className="fixed inset-0 bg-black/50 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-2xl max-w-2xl w-full p-6 space-y-5 max-h-[90vh] overflow-y-auto">
            <div className="flex justify-between items-start border-b pb-3">
              <div>
                <h3 className="text-lg font-bold text-slate-900">Tax Invoice: {selectedInvoice.invoiceNumber}</h3>
                <p className="text-xs text-slate-500">FY {selectedInvoice.financialYear} • Status: {selectedInvoice.invoiceStatus}</p>
              </div>
              <Button size="sm" variant="outline" onClick={() => setSelectedInvoice(null)}>
                Close
              </Button>
            </div>

            <div className="grid grid-cols-2 gap-4 text-xs bg-slate-50 p-3 rounded-lg">
              <div>
                <span className="font-semibold block text-slate-700">Supplier:</span>
                <div>{selectedInvoice.supplierLegalName}</div>
                <div className="font-mono">GSTIN: {selectedInvoice.supplierGstin || 'NA'}</div>
              </div>
              <div>
                <span className="font-semibold block text-slate-700">Buyer:</span>
                <div>{selectedInvoice.buyerLegalName || 'Counter Sale'}</div>
                <div className="font-mono">GSTIN: {selectedInvoice.buyerGstin || 'B2C (Unregistered)'}</div>
                <div>Place of Supply: State Code {selectedInvoice.placeOfSupply}</div>
              </div>
            </div>

            {/* Line items */}
            <div>
              <h4 className="text-xs font-semibold uppercase text-slate-500 mb-2">Item Breakdown</h4>
              <table className="w-full text-xs text-left border-collapse">
                <thead>
                  <tr className="border-b bg-slate-100 text-slate-600">
                    <th className="py-2 px-3">Item / Description</th>
                    <th className="py-2 px-3">HSN</th>
                    <th className="py-2 px-3 text-right">Qty</th>
                    <th className="py-2 px-3 text-right">Rate</th>
                    <th className="py-2 px-3 text-right">Taxable</th>
                    <th className="py-2 px-3 text-right">GST %</th>
                    <th className="py-2 px-3 text-right">Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y text-slate-700">
                  {selectedInvoice.items?.map((item, idx) => (
                    <tr key={idx}>
                      <td className="py-2 px-3 font-medium">{item.itemDescription}</td>
                      <td className="py-2 px-3 font-mono">{item.hsnCode}</td>
                      <td className="py-2 px-3 text-right">{item.quantity}</td>
                      <td className="py-2 px-3 text-right font-mono">₹{item.unitPrice?.toFixed(2)}</td>
                      <td className="py-2 px-3 text-right font-mono">₹{item.taxableAmount?.toFixed(2)}</td>
                      <td className="py-2 px-3 text-right">{item.gstRate}%</td>
                      <td className="py-2 px-3 text-right font-mono font-bold">₹{item.netTotal?.toFixed(2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Tax totals */}
            <div className="border-t pt-3 flex justify-between items-center text-sm">
              <div className="flex items-center gap-2 text-xs text-slate-500 font-mono">
                <QrCode className="w-4 h-4 text-indigo-600" />
                {selectedInvoice.verificationQrData?.substring(0, 32)}...
              </div>
              <div className="text-right space-y-1">
                <div className="text-xs text-slate-500">Taxable: ₹{selectedInvoice.totalTaxableAmount?.toFixed(2)}</div>
                <div className="text-xs text-slate-500">
                  CGST: ₹{selectedInvoice.totalCgstAmount?.toFixed(2)} | SGST: ₹{selectedInvoice.totalSgstAmount?.toFixed(2)} | IGST: ₹{selectedInvoice.totalIgstAmount?.toFixed(2)}
                </div>
                <div className="text-base font-bold text-slate-900">Grand Total: ₹{selectedInvoice.grandTotal?.toFixed(2)}</div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Cancellation Modal */}
      {cancelModalInvoice && (
        <div className="fixed inset-0 bg-black/50 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-2xl max-w-md w-full p-6 space-y-4">
            <h3 className="text-lg font-bold text-rose-600 flex items-center gap-2">
              <Ban className="w-5 h-5" />
              Cancel Invoice {cancelModalInvoice.invoiceNumber}
            </h3>
            <p className="text-xs text-slate-600 leading-relaxed">
              In compliance with GST statutory rules, this invoice number will never be reused, and the cancellation audit record will be preserved permanently.
            </p>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Mandatory Reason for Cancellation *</label>
              <textarea
                rows={3}
                placeholder="e.g. Order cancelled by customer before delivery, incorrect billing details..."
                value={cancelReason}
                onChange={(e) => setCancelReason(e.target.value)}
                className="w-full px-3 py-2 border rounded-md text-sm focus:ring-rose-500 focus:border-rose-500"
                required
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button size="sm" variant="outline" onClick={() => setCancelModalInvoice(null)}>
                Back
              </Button>
              <Button
                size="sm"
                onClick={handleCancelInvoice}
                disabled={!cancelReason.trim()}
                className="bg-rose-600 hover:bg-rose-700 text-white"
              >
                Confirm Cancellation
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
