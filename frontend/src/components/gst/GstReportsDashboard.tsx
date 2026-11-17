import React, { useState, useEffect } from 'react';
import { gstApi } from '../../api/gst';
import type { GstReportSummary, HsnSummary } from '../../types/gst';

export const GstReportsDashboard: React.FC = () => {
  const [summary, setSummary] = useState<GstReportSummary | null>(null);
  const [hsnSummary, setHsnSummary] = useState<HsnSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Default dates: current month
  const now = new Date();
  const firstDay = new Date(now.getFullYear(), now.getMonth(), 1).toISOString().split('T')[0];
  const lastDay = new Date(now.getFullYear(), now.getMonth() + 1, 0).toISOString().split('T')[0];

  const [startDate, setStartDate] = useState(firstDay);
  const [endDate, setEndDate] = useState(lastDay);

  const fetchReports = async () => {
    setLoading(true);
    setError(null);
    try {
      const [sumData, hsnData] = await Promise.all([
        gstApi.getSummaryReport(startDate, endDate),
        gstApi.getHsnSummary(startDate, endDate),
      ]);
      setSummary(sumData);
      setHsnSummary(hsnData || []);
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load GST reports');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchReports();
  }, [startDate, endDate]);

  const handleDownloadGstr1 = async () => {
    try {
      const data = await gstApi.getGstr1(startDate, endDate);
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `GSTR1_${summary?.financialYear || '2026-27'}_${startDate}_${endDate}.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err: any) {
      alert('Failed to export GSTR-1 JSON: ' + (err?.response?.data?.message || err.message));
    }
  };

  const handleDownloadGstr3b = async () => {
    try {
      const data = await gstApi.getGstr3b(startDate, endDate);
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `GSTR3B_${summary?.financialYear || '2026-27'}_${startDate}_${endDate}.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err: any) {
      alert('Failed to export GSTR-3B JSON: ' + (err?.response?.data?.message || err.message));
    }
  };

  const handleExportCsv = () => {
    const csvUrl = `${window.location.origin}/api/v1/gst/reports/sales-csv?startDate=${startDate}&endDate=${endDate}`;
    window.open(csvUrl, '_blank');
  };

  return (
    <div className="space-y-6">
      {/* Header and Filter */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4 border-b pb-4">
        <div>
          <h2 className="text-xl font-bold text-gray-900">GST Reports & Statutory Compliance</h2>
          <p className="text-sm text-gray-500">
            Outward supply liabilities, Inward ITC reconciliation, HSN breakdown, and GSTR JSON exports.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center gap-1.5 text-xs">
            <span>From:</span>
            <input
              type="date"
              value={startDate}
              onChange={e => setStartDate(e.target.value)}
              className="border rounded px-2 py-1 text-xs"
            />
          </div>
          <div className="flex items-center gap-1.5 text-xs">
            <span>To:</span>
            <input
              type="date"
              value={endDate}
              onChange={e => setEndDate(e.target.value)}
              className="border rounded px-2 py-1 text-xs"
            />
          </div>
          <button
            onClick={fetchReports}
            className="px-3 py-1 bg-gray-100 hover:bg-gray-200 text-gray-700 rounded text-xs font-medium"
          >
            Refresh
          </button>
        </div>
      </div>

      {error && (
        <div className="p-4 bg-red-50 text-red-700 rounded-md text-sm border border-red-200">
          {error}
        </div>
      )}

      {/* Summary Metrics Cards */}
      {summary && (
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div className="bg-white p-4 rounded-lg shadow border border-gray-200">
            <div className="text-xs font-medium text-gray-500 uppercase">Total Sales (Gross)</div>
            <div className="text-2xl font-bold text-gray-900 mt-1 font-mono">₹{summary.totalSalesGross?.toFixed(2)}</div>
            <div className="text-xs text-gray-500 mt-1">Taxable: ₹{summary.totalSalesTaxable?.toFixed(2)} ({summary.totalInvoices} Invoices)</div>
          </div>

          <div className="bg-white p-4 rounded-lg shadow border border-gray-200">
            <div className="text-xs font-medium text-gray-500 uppercase">Output GST Liability</div>
            <div className="text-2xl font-bold text-blue-600 mt-1 font-mono">₹{summary.totalSalesTax?.toFixed(2)}</div>
            <div className="text-xs text-gray-500 mt-1">
              CGST: ₹{summary.totalSalesCgst?.toFixed(2)} | SGST: ₹{summary.totalSalesSgst?.toFixed(2)}
            </div>
          </div>

          <div className="bg-white p-4 rounded-lg shadow border border-gray-200">
            <div className="text-xs font-medium text-gray-500 uppercase">Eligible ITC (Purchases)</div>
            <div className="text-2xl font-bold text-green-600 mt-1 font-mono">₹{summary.totalEligibleItc?.toFixed(2)}</div>
            <div className="text-xs text-gray-500 mt-1">
              Ineligible: ₹{summary.totalIneligibleItc?.toFixed(2)} ({summary.totalPurchases} Purchases)
            </div>
          </div>

          <div className="bg-white p-4 rounded-lg shadow border border-gray-200">
            <div className="text-xs font-medium text-gray-500 uppercase">Net Tax Payable</div>
            <div className="text-2xl font-bold text-purple-600 mt-1 font-mono">₹{summary.netTaxPayableAfterItc?.toFixed(2)}</div>
            <div className="text-xs text-gray-500 mt-1">After deducting eligible Input Tax Credit</div>
          </div>
        </div>
      )}

      {/* Compliance / JSON Export Panel */}
      <div className="bg-slate-50 border border-slate-200 rounded-lg p-5">
        <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4">
          <div>
            <h3 className="font-bold text-gray-900 text-sm">GSTR Statutory Offline Tool Exports</h3>
            <p className="text-xs text-gray-500 mt-0.5">
              Exports JSON files formatted for the official GST Portal Offline Preparation Tool (v1.0 schema). Direct portal filing or E-Way/IRN generation requires Government NIC GSP integration.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              onClick={handleDownloadGstr1}
              className="px-3.5 py-1.5 bg-blue-600 text-white rounded text-xs font-medium hover:bg-blue-700 shadow-sm flex items-center gap-1"
            >
              <span>Download GSTR-1 JSON</span>
            </button>
            <button
              onClick={handleDownloadGstr3b}
              className="px-3.5 py-1.5 bg-indigo-600 text-white rounded text-xs font-medium hover:bg-indigo-700 shadow-sm flex items-center gap-1"
            >
              <span>Download GSTR-3B JSON</span>
            </button>
            <button
              onClick={handleExportCsv}
              className="px-3.5 py-1.5 border border-gray-300 bg-white text-gray-700 rounded text-xs font-medium hover:bg-gray-50 shadow-sm flex items-center gap-1"
            >
              <span>Export Sales CSV</span>
            </button>
          </div>
        </div>
      </div>

      {/* HSN Summary Table */}
      <div className="bg-white rounded-lg shadow border border-gray-200 overflow-hidden">
        <div className="px-4 py-3 bg-gray-50 border-b border-gray-200 flex justify-between items-center">
          <h3 className="font-semibold text-gray-800 text-sm">HSN Chapter 64 Summary (Footwear & Accessories)</h3>
          <span className="text-xs text-gray-500">{hsnSummary.length} HSN records</span>
        </div>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-xs text-left">
            <thead className="bg-gray-100 text-gray-600 font-semibold">
              <tr>
                <th className="px-4 py-2.5">HSN Code</th>
                <th className="px-4 py-2.5">Description</th>
                <th className="px-4 py-2.5 text-center">UQC</th>
                <th className="px-4 py-2.5 text-right">Total Qty</th>
                <th className="px-4 py-2.5 text-right">Taxable Value</th>
                <th className="px-4 py-2.5 text-right">Rate %</th>
                <th className="px-4 py-2.5 text-right">CGST</th>
                <th className="px-4 py-2.5 text-right">SGST</th>
                <th className="px-4 py-2.5 text-right">IGST</th>
                <th className="px-4 py-2.5 text-right font-bold">Total Tax</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {loading ? (
                <tr>
                  <td colSpan={10} className="px-4 py-6 text-center text-gray-500">Loading HSN breakdown...</td>
                </tr>
              ) : hsnSummary.length === 0 ? (
                <tr>
                  <td colSpan={10} className="px-4 py-6 text-center text-gray-500">No transactions recorded in selected date range.</td>
                </tr>
              ) : (
                hsnSummary.map((item, index) => (
                  <tr key={index} className="hover:bg-gray-50">
                    <td className="px-4 py-2 font-mono font-bold text-gray-900">{item.hsnCode}</td>
                    <td className="px-4 py-2 text-gray-700">{item.description}</td>
                    <td className="px-4 py-2 text-center font-mono">{item.uqc || 'PRS'}</td>
                    <td className="px-4 py-2 text-right font-mono">{item.totalQuantity}</td>
                    <td className="px-4 py-2 text-right font-mono">₹{item.taxableValue?.toFixed(2)}</td>
                    <td className="px-4 py-2 text-right font-mono">{item.rate?.toFixed(2)}%</td>
                    <td className="px-4 py-2 text-right font-mono">₹{item.cgstAmount?.toFixed(2)}</td>
                    <td className="px-4 py-2 text-right font-mono">₹{item.sgstAmount?.toFixed(2)}</td>
                    <td className="px-4 py-2 text-right font-mono">₹{item.igstAmount?.toFixed(2)}</td>
                    <td className="px-4 py-2 text-right font-mono font-bold text-gray-900">₹{item.totalTax?.toFixed(2)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
