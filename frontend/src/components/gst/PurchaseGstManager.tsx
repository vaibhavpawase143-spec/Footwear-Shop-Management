import React, { useState, useEffect } from 'react';
import { gstApi } from '../../api/gst';
import type { PurchaseGstEntry, OcrExtractionResult } from '../../types/gst';

export const PurchaseGstManager: React.FC = () => {
  const [purchases, setPurchases] = useState<PurchaseGstEntry[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // New Purchase Modal state
  const [showAddModal, setShowAddModal] = useState(false);
  const [supplierGstin, setSupplierGstin] = useState('');
  const [supplierName, setSupplierName] = useState('');
  const [supplierInvoiceNumber, setSupplierInvoiceNumber] = useState('');
  const [invoiceDate, setInvoiceDate] = useState(new Date().toISOString().split('T')[0]);
  const [items, setItems] = useState([
    { itemDescription: 'Footwear Material', hsnCode: '6406', quantity: 1, unitPrice: 0, gstRate: 18 }
  ]);

  // OCR modal state
  const [showOcrModal, setShowOcrModal] = useState(false);
  const [rawOcrText, setRawOcrText] = useState('');
  const [ocrParsing, setOcrParsing] = useState(false);
  const [ocrScanningImage, setOcrScanningImage] = useState(false);
  const [ocrConfidence, setOcrConfidence] = useState<number | null>(null);

  const fetchPurchases = async () => {
    setLoading(true);
    try {
      const data = await gstApi.getPurchases();
      setPurchases(data || []);
      setError(null);
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to fetch purchase entries');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchPurchases();
  }, []);

  const handleAddItem = () => {
    setItems([...items, { itemDescription: '', hsnCode: '6406', quantity: 1, unitPrice: 0, gstRate: 18 }]);
  };

  const handleRemoveItem = (index: number) => {
    if (items.length > 1) {
      setItems(items.filter((_, i) => i !== index));
    }
  };

  const handleItemChange = (index: number, field: string, value: any) => {
    const updated = [...items];
    (updated[index] as any)[field] = value;
    setItems(updated);
  };

  const handleParseOcr = async () => {
    if (!rawOcrText.trim()) return;
    setOcrParsing(true);
    try {
      const parsed: OcrExtractionResult = await gstApi.parsePurchaseOcr(rawOcrText);
      if (parsed.supplierGstin) setSupplierGstin(parsed.supplierGstin);
      if (parsed.supplierInvoiceNumber) setSupplierInvoiceNumber(parsed.supplierInvoiceNumber);
      if (parsed.invoiceDate) setInvoiceDate(parsed.invoiceDate);
      if (parsed.supplierName) setSupplierName(parsed.supplierName);
      setOcrConfidence(parsed.confidenceScore);
      setShowOcrModal(false);
      setShowAddModal(true);
    } catch (err: any) {
      alert('OCR parsing failed: ' + (err?.response?.data?.message || err.message));
    } finally {
      setOcrParsing(false);
    }
  };

  const handleSubmitPurchase = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await gstApi.createPurchase({
        supplierGstin,
        supplierName,
        supplierInvoiceNumber,
        invoiceDate,
        items: items.map(it => ({
          ...it,
          taxableAmount: it.quantity * it.unitPrice
        }))
      });
      setShowAddModal(false);
      // Reset form
      setSupplierGstin('');
      setSupplierName('');
      setSupplierInvoiceNumber('');
      setItems([{ itemDescription: 'Footwear Material', hsnCode: '6406', quantity: 1, unitPrice: 0, gstRate: 18 }]);
      setOcrConfidence(null);
      fetchPurchases();
    } catch (err: any) {
      alert('Failed to record purchase: ' + (err?.response?.data?.message || err.message));
    }
  };

  const handleVerify = async (entryId: number) => {
    try {
      await gstApi.verifyPurchase(entryId);
      fetchPurchases();
    } catch (err: any) {
      alert('Verification failed: ' + (err?.response?.data?.message || err.message));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4 border-b pb-4">
        <div>
          <h2 className="text-xl font-bold text-gray-900">Inward Purchases & ITC Management</h2>
          <p className="text-sm text-gray-500">Record B2B inward supplier purchases, verify Input Tax Credit eligibility, or parse raw OCR invoices.</p>
        </div>
        <div className="flex gap-2">
          <button
            onClick={() => setShowOcrModal(true)}
            className="px-4 py-2 border border-blue-600 text-blue-600 rounded-md hover:bg-blue-50 text-sm font-medium flex items-center gap-1.5"
          >
            <span>Scan/Parse OCR</span>
          </button>
          <button
            onClick={() => setShowAddModal(true)}
            className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700 text-sm font-medium"
          >
            + Add Purchase
          </button>
        </div>
      </div>

      {error && (
        <div className="p-4 bg-red-50 text-red-700 rounded-md text-sm border border-red-200">
          {error}
        </div>
      )}

      {/* Purchases Table */}
      <div className="overflow-x-auto bg-white rounded-lg shadow border border-gray-200">
        <table className="min-w-full divide-y divide-gray-200 text-sm text-left">
          <thead className="bg-gray-50 text-gray-600 font-semibold">
            <tr>
              <th className="px-4 py-3">Purchase #</th>
              <th className="px-4 py-3">Supplier GSTIN / Name</th>
              <th className="px-4 py-3">Inv No / Date</th>
              <th className="px-4 py-3 text-right">Taxable</th>
              <th className="px-4 py-3 text-right">Tax (CGST+SGST/IGST)</th>
              <th className="px-4 py-3 text-right">Total</th>
              <th className="px-4 py-3 text-center">ITC Eligibility</th>
              <th className="px-4 py-3 text-center">Status</th>
              <th className="px-4 py-3 text-center">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr>
                <td colSpan={9} className="px-4 py-8 text-center text-gray-500">Loading purchase records...</td>
              </tr>
            ) : purchases.length === 0 ? (
              <tr>
                <td colSpan={9} className="px-4 py-8 text-center text-gray-500">No inward purchase entries found.</td>
              </tr>
            ) : (
              purchases.map(p => (
                <tr key={p.purchaseEntryId} className="hover:bg-gray-50">
                  <td className="px-4 py-3 font-mono font-medium text-gray-800">{p.purchaseEntryId}</td>
                  <td className="px-4 py-3">
                    <div className="font-semibold text-gray-800">{p.supplierName}</div>
                    <div className="text-xs text-gray-500 font-mono">{p.supplierGstin}</div>
                  </td>
                  <td className="px-4 py-3">
                    <div>{p.supplierInvoiceNumber}</div>
                    <div className="text-xs text-gray-500">{p.invoiceDate}</div>
                  </td>
                  <td className="px-4 py-3 text-right font-mono">₹{p.totalTaxableAmount?.toFixed(2)}</td>
                  <td className="px-4 py-3 text-right font-mono">₹{p.totalTaxAmount?.toFixed(2)}</td>
                  <td className="px-4 py-3 text-right font-mono font-semibold">₹{p.grandTotal?.toFixed(2)}</td>
                  <td className="px-4 py-3 text-center">
                    {p.itcEligibility === 'ELIGIBLE' ? (
                      <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-green-100 text-green-800">
                        Eligible ITC
                      </span>
                    ) : (
                      <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-red-100 text-red-800" title={p.ineligibilityReason}>
                        Ineligible
                      </span>
                    )}
                  </td>
                  <td className="px-4 py-3 text-center">
                    {p.verifiedByOwner ? (
                      <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-blue-100 text-blue-800">
                        Verified
                      </span>
                    ) : (
                      <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-yellow-100 text-yellow-800">
                        Pending
                      </span>
                    )}
                  </td>
                  <td className="px-4 py-3 text-center">
                    {!p.verifiedByOwner && (
                      <button
                        onClick={() => handleVerify(p.purchaseEntryId)}
                        className="text-xs px-2.5 py-1 bg-green-600 text-white rounded hover:bg-green-700"
                      >
                        Verify
                      </button>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Manual Add Purchase Modal */}
      {showAddModal && (
        <div className="fixed inset-0 bg-black/50 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-lg shadow-xl max-w-2xl w-full p-6 space-y-4 max-h-[90vh] overflow-y-auto">
            <div className="flex justify-between items-center border-b pb-2">
              <h3 className="text-lg font-bold">Record Inward Purchase</h3>
              <button onClick={() => setShowAddModal(false)} className="text-gray-400 hover:text-gray-600">✕</button>
            </div>

            {ocrConfidence !== null && (
              <div className="p-3 bg-blue-50 border border-blue-200 rounded text-xs text-blue-800">
                Data populated via OCR Scanner (Confidence: {(ocrConfidence * 100).toFixed(0)}%). Please review before saving.
              </div>
            )}

            <form onSubmit={handleSubmitPurchase} className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium text-gray-700">Supplier GSTIN</label>
                  <input
                    type="text"
                    required
                    maxLength={15}
                    value={supplierGstin}
                    onChange={e => setSupplierGstin(e.target.value.toUpperCase())}
                    placeholder="27AABCR1234M1Z8"
                    className="w-full mt-1 border rounded px-3 py-1.5 text-sm font-mono"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-gray-700">Supplier Legal Name</label>
                  <input
                    type="text"
                    required
                    value={supplierName}
                    onChange={e => setSupplierName(e.target.value)}
                    placeholder="National Sole Supplies"
                    className="w-full mt-1 border rounded px-3 py-1.5 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-gray-700">Supplier Invoice No</label>
                  <input
                    type="text"
                    required
                    value={supplierInvoiceNumber}
                    onChange={e => setSupplierInvoiceNumber(e.target.value)}
                    placeholder="INV/2026/001"
                    className="w-full mt-1 border rounded px-3 py-1.5 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-gray-700">Invoice Date</label>
                  <input
                    type="date"
                    required
                    value={invoiceDate}
                    onChange={e => setInvoiceDate(e.target.value)}
                    className="w-full mt-1 border rounded px-3 py-1.5 text-sm"
                  />
                </div>
              </div>

              {/* Items Section */}
              <div className="border-t pt-4">
                <div className="flex justify-between items-center mb-2">
                  <h4 className="text-sm font-semibold">Purchase Items</h4>
                  <button type="button" onClick={handleAddItem} className="text-xs text-blue-600 hover:underline">+ Add Row</button>
                </div>
                <div className="space-y-2">
                  {items.map((item, idx) => (
                    <div key={idx} className="grid grid-cols-12 gap-2 items-center bg-gray-50 p-2 rounded">
                      <div className="col-span-4">
                        <input
                          type="text"
                          placeholder="Item Description"
                          value={item.itemDescription}
                          onChange={e => handleItemChange(idx, 'itemDescription', e.target.value)}
                          className="w-full border rounded px-2 py-1 text-xs"
                          required
                        />
                      </div>
                      <div className="col-span-2">
                        <input
                          type="text"
                          placeholder="HSN"
                          value={item.hsnCode}
                          onChange={e => handleItemChange(idx, 'hsnCode', e.target.value)}
                          className="w-full border rounded px-2 py-1 text-xs font-mono"
                          required
                        />
                      </div>
                      <div className="col-span-2">
                        <input
                          type="number"
                          placeholder="Qty"
                          min={1}
                          value={item.quantity}
                          onChange={e => handleItemChange(idx, 'quantity', parseInt(e.target.value) || 1)}
                          className="w-full border rounded px-2 py-1 text-xs"
                          required
                        />
                      </div>
                      <div className="col-span-2">
                        <input
                          type="number"
                          placeholder="Rate ₹"
                          min={0}
                          step="0.01"
                          value={item.unitPrice}
                          onChange={e => handleItemChange(idx, 'unitPrice', parseFloat(e.target.value) || 0)}
                          className="w-full border rounded px-2 py-1 text-xs font-mono"
                          required
                        />
                      </div>
                      <div className="col-span-1">
                        <select
                          value={item.gstRate}
                          onChange={e => handleItemChange(idx, 'gstRate', parseFloat(e.target.value) || 0)}
                          className="w-full border rounded px-1 py-1 text-xs"
                        >
                          <option value="0">0%</option>
                          <option value="5">5%</option>
                          <option value="12">12%</option>
                          <option value="18">18%</option>
                          <option value="28">28%</option>
                        </select>
                      </div>
                      <div className="col-span-1 text-center">
                        {items.length > 1 && (
                          <button type="button" onClick={() => handleRemoveItem(idx)} className="text-red-500 hover:text-red-700 text-xs font-bold">✕</button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              <div className="flex justify-end gap-2 pt-4 border-t">
                <button
                  type="button"
                  onClick={() => setShowAddModal(false)}
                  className="px-4 py-2 border rounded text-sm text-gray-700 hover:bg-gray-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-blue-600 text-white rounded text-sm font-medium hover:bg-blue-700"
                >
                  Save Inward Purchase
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* OCR Scan / Text Extraction Modal */}
      {showOcrModal && (
        <div className="fixed inset-0 bg-black/50 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-lg shadow-xl max-w-lg w-full p-6 space-y-4">
            <div className="flex justify-between items-center border-b pb-2">
              <h3 className="text-lg font-bold">OCR Heuristic Invoice Parser</h3>
              <button onClick={() => setShowOcrModal(false)} className="text-gray-400 hover:text-gray-600">✕</button>
            </div>
            <p className="text-xs text-gray-500">
              Upload a bill image/scan for client-side OCR or paste raw invoice text below. Our extraction engine will automatically detect GSTIN, Invoice Number, Invoice Date, and Amounts.
            </p>
            <div className="flex items-center gap-3 bg-slate-50 border border-dashed border-slate-300 rounded-lg p-3">
              <label className="text-xs font-medium text-slate-700 cursor-pointer">
                <span>{ocrScanningImage ? 'Scanning image with Tesseract OCR...' : 'Upload Bill Image / Scan:'}</span>
                <input
                  type="file"
                  accept="image/*"
                  disabled={ocrScanningImage}
                  onChange={async (e) => {
                    const file = e.target.files?.[0];
                    if (!file) return;
                    setOcrScanningImage(true);
                    try {
                      const Tesseract = await import('tesseract.js');
                      const result = await Tesseract.recognize(file, 'eng');
                      const extracted = result?.data?.text || '';
                      setRawOcrText(extracted);
                    } catch (err: any) {
                      alert('Image OCR failed: ' + (err?.message || 'Unable to read image'));
                    } finally {
                      setOcrScanningImage(false);
                    }
                  }}
                  className="block mt-1 text-xs text-slate-600"
                />
              </label>
            </div>
            <textarea
              rows={8}
              value={rawOcrText}
              onChange={e => setRawOcrText(e.target.value)}
              placeholder="Paste raw invoice OCR text here...&#10;e.g. TAX INVOICE&#10;GSTIN: 27AABCR1234M1Z8&#10;Invoice No: INV/2026/9821&#10;Date: 15-05-2026"
              className="w-full border rounded p-3 text-xs font-mono"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowOcrModal(false)}
                className="px-4 py-2 border rounded text-sm text-gray-700 hover:bg-gray-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={ocrParsing || !rawOcrText.trim()}
                onClick={handleParseOcr}
                className="px-4 py-2 bg-blue-600 text-white rounded text-sm font-medium hover:bg-blue-700 disabled:opacity-50"
              >
                {ocrParsing ? 'Extracting...' : 'Parse & Populate'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
