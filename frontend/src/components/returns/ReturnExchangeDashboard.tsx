import React, { useState, useEffect } from 'react';
import {
  RotateCcw,
  ArrowLeftRight,
  Search,
  CheckCircle2,
  AlertCircle,
  Printer,
  RefreshCw,
  Box,
  Layers
} from 'lucide-react';
import { returnsApi } from '../../api/returns';
import { posApi } from '../../api/pos';
import type {
  ReturnEligibility,
  EligibleItem,
  ReturnResponse,
  ReturnReceipt
} from '../../types/returns';
import type { PosVariant, Sale } from '../../types/pos';
import { PrintableReturnReceiptModal } from './PrintableReturnReceiptModal';

export const ReturnExchangeDashboard: React.FC = () => {
  // Search & Selected Sale State
  const [saleSearch, setSaleSearch] = useState('');
  const [searchingSale, setSearchingSale] = useState(false);
  const [recentSales, setRecentSales] = useState<Sale[]>([]);
  const [selectedSale, setSelectedSale] = useState<Sale | null>(null);
  const [eligibility, setEligibility] = useState<ReturnEligibility | null>(null);
  const [loadingEligibility, setLoadingEligibility] = useState(false);
  const [eligibilityError, setEligibilityError] = useState<string | null>(null);

  // Operation Mode: Return vs Exchange
  const [mode, setMode] = useState<'RETURN' | 'EXCHANGE'>('RETURN');

  // Return Selection State (Map saleItemId -> return details)
  const [selectedItemIds, setSelectedItemIds] = useState<number[]>([]);
  const [returnQtys, setReturnQtys] = useState<Record<number, number>>({});
  const [itemConditions, setItemConditions] = useState<Record<number, 'RESALABLE' | 'DAMAGED' | 'DEFECTIVE'>>({});
  const [conditionNotes, setConditionNotes] = useState<Record<number, string>>({});
  const [returnReason, setReturnReason] = useState('Customer preference / size mismatch');

  // Exchange Replacement State
  const [replacementSearch, setReplacementSearch] = useState('');
  const [replacementResults, setReplacementResults] = useState<PosVariant[]>([]);
  const [selectedReplacements, setSelectedReplacements] = useState<Record<number, PosVariant>>({});
  const [replacementQtys, setReplacementQtys] = useState<Record<number, number>>({});

  // Payment / Refund Settlement State
  const [refundMethod, setRefundMethod] = useState<'CASH' | 'UPI'>('CASH');
  const [refundReference, setRefundReference] = useState('');
  const [additionalPaymentMethod, setAdditionalPaymentMethod] = useState<'CASH' | 'UPI'>('CASH');
  const [additionalPaymentReference, setAdditionalPaymentReference] = useState('');

  // Processing & Receipt States
  const [processing, setProcessing] = useState(false);
  const [activeReceipt, setActiveReceipt] = useState<ReturnReceipt | null>(null);
  const [successBanner, setSuccessBanner] = useState<string | null>(null);

  // Returns History State
  const [historyList, setHistoryList] = useState<ReturnResponse[]>([]);
  const [historySearch, setHistorySearch] = useState('');
  const [historyLoading, setHistoryLoading] = useState(false);

  useEffect(() => {
    loadRecentSales();
    loadReturnsHistory();
  }, []);

  const loadRecentSales = async () => {
    try {
      const data = await posApi.getSales({ size: 8 });
      setRecentSales(data.content);
    } catch (err) {
      console.error('Failed to load recent sales:', err);
    }
  };

  const loadReturnsHistory = async () => {
    try {
      setHistoryLoading(true);
      const data = await returnsApi.getReturns({ search: historySearch.trim() || undefined, size: 15 });
      setHistoryList(data.content);
    } catch (err) {
      console.error('Failed to load returns history:', err);
    } finally {
      setHistoryLoading(false);
    }
  };

  const handleSelectSale = async (sale: Sale) => {
    setSelectedSale(sale);
    setSelectedItemIds([]);
    setReturnQtys({});
    setItemConditions({});
    setConditionNotes({});
    setSelectedReplacements({});
    setReplacementQtys({});
    setSuccessBanner(null);
    setEligibilityError(null);

    try {
      setLoadingEligibility(true);
      const data = await returnsApi.checkEligibility(sale.id);
      setEligibility(data);
    } catch (err: any) {
      console.error('Failed to check eligibility:', err);
      setEligibilityError(err.response?.data?.message || 'Failed to check eligibility for this sale.');
    } finally {
      setLoadingEligibility(false);
    }
  };

  const handleSearchSale = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!saleSearch.trim()) return;

    try {
      setSearchingSale(true);
      setEligibilityError(null);
      const sales = await posApi.getSales({ search: saleSearch.trim(), size: 5 });
      if (sales.content.length > 0) {
        handleSelectSale(sales.content[0]);
      } else {
        setEligibilityError(`No completed sale found matching "${saleSearch}".`);
      }
    } catch (err: any) {
      console.error('Search error:', err);
      setEligibilityError('Error finding invoice. Please verify number.');
    } finally {
      setSearchingSale(false);
    }
  };

  const toggleItemSelection = (item: EligibleItem) => {
    if (selectedItemIds.includes(item.saleItemId)) {
      setSelectedItemIds(selectedItemIds.filter(id => id !== item.saleItemId));
    } else {
      setSelectedItemIds([...selectedItemIds, item.saleItemId]);
      if (!returnQtys[item.saleItemId]) {
        setReturnQtys(prev => ({ ...prev, [item.saleItemId]: 1 }));
      }
      if (!itemConditions[item.saleItemId]) {
        setItemConditions(prev => ({ ...prev, [item.saleItemId]: 'RESALABLE' }));
      }
    }
  };

  // Replacement Variant Search for Exchange
  const handleSearchReplacements = async () => {
    if (!replacementSearch.trim()) return;
    try {
      const data = await posApi.searchVariants(replacementSearch.trim());
      setReplacementResults(data);
    } catch (err) {
      console.error('Failed to search replacement variants:', err);
    }
  };

  // Financial Calculations
  const calculateTotals = () => {
    if (!eligibility) return { returnCredit: 0, replacementCharge: 0, difference: 0 };

    let returnCredit = 0;
    selectedItemIds.forEach(itemId => {
      const item = eligibility.items.find(i => i.saleItemId === itemId);
      if (item) {
        const qty = returnQtys[itemId] || 1;
        returnCredit += item.netUnitPrice * qty;
      }
    });

    let replacementCharge = 0;
    if (mode === 'EXCHANGE') {
      Object.keys(selectedReplacements).forEach(key => {
        const variant = selectedReplacements[Number(key)];
        const qty = replacementQtys[Number(key)] || 1;
        if (variant) {
          replacementCharge += variant.sellingPrice * qty;
        }
      });
    }

    const difference = replacementCharge - returnCredit;
    return { returnCredit, replacementCharge, difference };
  };

  const { returnCredit, replacementCharge, difference } = calculateTotals();

  // Submit Handler
  const handleProcess = async () => {
    if (!selectedSale || selectedItemIds.length === 0) {
      alert('Please select at least one item to return or exchange.');
      return;
    }

    try {
      setProcessing(true);
      setSuccessBanner(null);

      if (mode === 'RETURN') {
        const items = selectedItemIds.map(itemId => ({
          saleItemId: itemId,
          quantity: returnQtys[itemId] || 1,
          itemCondition: itemConditions[itemId] || 'RESALABLE',
          conditionNotes: conditionNotes[itemId]
        }));

        const result = await returnsApi.processReturn({
          saleId: selectedSale.id,
          items,
          refundPaymentMethod: refundMethod,
          refundPaymentReference: refundReference.trim() || undefined,
          reason: returnReason.trim(),
          idempotencyKey: `RET-UI-${Date.now()}`
        });

        setSuccessBanner(`Return #${result.returnNumber} processed successfully! Refund ₹${result.netRefundAmount.toFixed(2)} issued.`);
        const receipt = await returnsApi.getReturnReceipt(result.id);
        setActiveReceipt(receipt);
      } else {
        // Exchange Mode
        const replacementKeys = Object.keys(selectedReplacements);
        if (replacementKeys.length === 0) {
          alert('Please select at least one replacement item for the exchange.');
          setProcessing(false);
          return;
        }

        const returnItems = selectedItemIds.map(itemId => ({
          saleItemId: itemId,
          quantity: returnQtys[itemId] || 1,
          itemCondition: itemConditions[itemId] || 'RESALABLE',
          conditionNotes: conditionNotes[itemId]
        }));

        const replacementItems = replacementKeys.map(k => ({
          variantId: selectedReplacements[Number(k)].id,
          quantity: replacementQtys[Number(k)] || 1
        }));

        const result = await returnsApi.processExchange({
          saleId: selectedSale.id,
          returnItems,
          replacementItems,
          additionalPaymentMethod: difference > 0 ? additionalPaymentMethod : undefined,
          additionalPaymentReference: difference > 0 ? additionalPaymentReference.trim() || undefined : undefined,
          refundPaymentMethod: difference < 0 ? refundMethod : undefined,
          refundPaymentReference: difference < 0 ? refundReference.trim() || undefined : undefined,
          reason: returnReason.trim(),
          idempotencyKey: `EXC-UI-${Date.now()}`
        });

        setSuccessBanner(`Exchange #${result.returnNumber} completed successfully!`);
        const receipt = await returnsApi.getReturnReceipt(result.id);
        setActiveReceipt(receipt);
      }

      // Refresh eligibility and returns history
      handleSelectSale(selectedSale);
      loadReturnsHistory();
    } catch (err: any) {
      console.error('Process error:', err);
      alert(err.response?.data?.message || 'Failed to process return/exchange.');
    } finally {
      setProcessing(false);
    }
  };

  const handleOpenReceipt = async (returnId: number) => {
    try {
      const receipt = await returnsApi.getReturnReceipt(returnId);
      setActiveReceipt(receipt);
    } catch (err) {
      console.error('Receipt error:', err);
      alert('Could not load return receipt.');
    }
  };

  return (
    <div className="flex flex-col h-full bg-slate-50 overflow-y-auto p-6 space-y-6">
      {/* Top Header */}
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <ArrowLeftRight className="w-7 h-7 text-indigo-600" />
            <span>Returns &amp; Shoe Size Exchange Hub</span>
          </h1>
          <p className="text-sm text-slate-500">
            Process item returns, shoe size replacements, condition grading, and atomic stock ledger adjustments
          </p>
        </div>
        <button
          onClick={loadReturnsHistory}
          className="flex items-center gap-1.5 px-3.5 py-2 bg-white border border-slate-200 hover:bg-slate-100 text-slate-700 rounded-xl text-xs font-semibold shadow-xs transition-all"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          <span>Refresh History</span>
        </button>
      </div>

      {/* Success Notification Banner */}
      {successBanner && (
        <div className="p-4 bg-emerald-50 border border-emerald-200 rounded-2xl flex items-center justify-between text-emerald-900 text-sm font-medium">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-5 h-5 text-emerald-600" />
            <span>{successBanner}</span>
          </div>
          <button
            onClick={() => setSuccessBanner(null)}
            className="text-emerald-700 hover:text-emerald-900 text-xs font-bold"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Step 1: Invoice Search & Quick Recent Selector */}
      <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-sm space-y-4">
        <h2 className="text-sm font-bold uppercase tracking-wider text-slate-600 flex items-center gap-2">
          <Search className="w-4 h-4 text-indigo-600" />
          <span>Step 1: Locate Original Completed Invoice</span>
        </h2>

        <form onSubmit={handleSearchSale} className="flex gap-3">
          <div className="relative flex-1">
            <Search className="w-4 h-4 absolute left-3.5 top-3 text-slate-400" />
            <input
              type="text"
              value={saleSearch}
              onChange={e => setSaleSearch(e.target.value)}
              placeholder="Enter Invoice Number (e.g. INV-2026-00001) or customer phone..."
              className="w-full pl-10 pr-4 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-sm focus:ring-2 focus:ring-indigo-500 font-mono"
            />
          </div>
          <button
            type="submit"
            disabled={searchingSale}
            className="px-5 py-2.5 bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white rounded-xl text-xs font-semibold shadow-xs transition-all"
          >
            {searchingSale ? 'Searching...' : 'Find Invoice'}
          </button>
        </form>

        {/* Quick Recent Invoices Pills */}
        <div className="flex flex-wrap items-center gap-2 pt-1 text-xs">
          <span className="text-slate-400 font-medium">Recent Invoices:</span>
          {recentSales.map(sale => (
            <button
              key={sale.id}
              onClick={() => handleSelectSale(sale)}
              className={`px-3 py-1 rounded-lg border font-mono transition-all ${
                selectedSale?.id === sale.id
                  ? 'bg-indigo-50 border-indigo-300 text-indigo-700 font-bold shadow-2xs'
                  : 'bg-slate-50 border-slate-200 text-slate-600 hover:bg-slate-100'
              }`}
            >
              {sale.saleNumber} (₹{sale.grandTotal.toFixed(2)})
            </button>
          ))}
        </div>

        {loadingEligibility && (
          <div className="p-4 text-center text-xs text-indigo-600 font-semibold animate-pulse">
            Checking return eligibility and purchase line items...
          </div>
        )}

        {eligibilityError && (
          <div className="p-3 bg-rose-50 border border-rose-200 rounded-xl text-xs text-rose-800 flex items-center gap-2">
            <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
            <span>{eligibilityError}</span>
          </div>
        )}
      </div>

      {/* Step 2: Selected Sale & Return / Exchange Items Processing */}
      {selectedSale && eligibility && (
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-sm space-y-6">
          {/* Sale Meta Card */}
          <div className="bg-slate-50 p-4 rounded-2xl border border-slate-200 flex flex-wrap items-center justify-between gap-4">
            <div>
              <span className="text-[10px] uppercase font-bold text-slate-400 block tracking-wider">
                Original Invoice Reference
              </span>
              <h3 className="text-lg font-black font-mono text-slate-900">{eligibility.saleNumber}</h3>
              <p className="text-xs text-slate-500">
                Purchased: {new Date(eligibility.saleDate).toLocaleString()} &bull; Cashier:{' '}
                {selectedSale.salespersonName}
              </p>
            </div>

            <div className="flex items-center gap-4 text-xs">
              <div>
                <span className="text-slate-400 block">Customer:</span>
                <span className="font-semibold text-slate-800">
                  {eligibility.customerName || 'Walk-in'} {eligibility.customerPhone ? `(${eligibility.customerPhone})` : ''}
                </span>
              </div>

              <div className="text-right">
                <span className="text-slate-400 block">Original Paid:</span>
                <span className="font-black text-slate-900 text-base">₹{eligibility.grandTotal.toFixed(2)}</span>
              </div>
            </div>
          </div>

          {/* Mode Switcher Toggle */}
          <div className="flex items-center justify-between border-b border-slate-100 pb-4">
            <div className="flex bg-slate-100 p-1 rounded-2xl text-xs font-semibold">
              <button
                type="button"
                onClick={() => setMode('RETURN')}
                className={`flex items-center gap-2 px-4 py-2 rounded-xl transition-all ${
                  mode === 'RETURN'
                    ? 'bg-rose-600 text-white shadow-sm'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <RotateCcw className="w-4 h-4" />
                <span>Product Return (Refund)</span>
              </button>

              <button
                type="button"
                onClick={() => setMode('EXCHANGE')}
                className={`flex items-center gap-2 px-4 py-2 rounded-xl transition-all ${
                  mode === 'EXCHANGE'
                    ? 'bg-indigo-600 text-white shadow-sm'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                <ArrowLeftRight className="w-4 h-4" />
                <span>Shoe Size Exchange</span>
              </button>
            </div>

            <div className="text-xs text-slate-500 italic">
              {eligibility.policyNotes}
            </div>
          </div>

          {/* Purchased Items Eligibility Table */}
          <div className="space-y-3">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-600">
              Select Footwear Items to Return / Exchange:
            </h3>

            <div className="overflow-x-auto border border-slate-200 rounded-2xl overflow-hidden">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 border-b border-slate-200 text-slate-500 font-bold uppercase text-[10px]">
                  <tr>
                    <th className="py-3 px-4 w-12 text-center">Select</th>
                    <th className="py-3 px-4">Footwear Item &amp; SKU</th>
                    <th className="py-3 px-4">Size &amp; Color</th>
                    <th className="py-3 px-4 text-center">Purchased</th>
                    <th className="py-3 px-4 text-center">Already Returned</th>
                    <th className="py-3 px-4 text-center">Eligible Qty</th>
                    <th className="py-3 px-4 text-right">Net Price</th>
                    <th className="py-3 px-4">Condition &amp; Qty Return</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {eligibility.items.map(item => {
                    const isSelected = selectedItemIds.includes(item.saleItemId);
                    const isEligible = item.remainingReturnableQuantity > 0;

                    return (
                      <tr
                        key={item.saleItemId}
                        className={`transition-colors ${
                          isSelected ? 'bg-indigo-50/50' : isEligible ? 'hover:bg-slate-50' : 'bg-slate-50/60 opacity-60'
                        }`}
                      >
                        <td className="py-3 px-4 text-center">
                          <input
                            type="checkbox"
                            disabled={!isEligible}
                            checked={isSelected}
                            onChange={() => toggleItemSelection(item)}
                            className="w-4 h-4 text-indigo-600 rounded-md border-slate-300 focus:ring-indigo-500 cursor-pointer disabled:cursor-not-allowed"
                          />
                        </td>
                        <td className="py-3 px-4">
                          <span className="font-bold text-slate-900 block">{item.productName}</span>
                          <span className="text-[10px] text-slate-400 font-mono">
                            {item.brandName ? `${item.brandName} • ` : ''}SKU: {item.sku}
                          </span>
                        </td>
                        <td className="py-3 px-4">
                          <span className="font-semibold text-slate-800">
                            Size: {item.sizeValue} ({item.sizeSystem})
                          </span>
                          <span className="text-[10px] text-slate-400 block">{item.color}</span>
                        </td>
                        <td className="py-3 px-4 text-center font-semibold text-slate-700">
                          {item.purchasedQuantity}
                        </td>
                        <td className="py-3 px-4 text-center font-semibold text-rose-600">
                          {item.alreadyReturnedQuantity}
                        </td>
                        <td className="py-3 px-4 text-center">
                          <span
                            className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                              isEligible ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-500'
                            }`}
                          >
                            {item.remainingReturnableQuantity} pairs
                          </span>
                        </td>
                        <td className="py-3 px-4 text-right font-bold text-slate-900">
                          ₹{item.netUnitPrice.toFixed(2)}
                        </td>
                        <td className="py-3 px-4">
                          {isSelected && isEligible && (
                            <div className="space-y-1.5">
                              <div className="flex items-center gap-2">
                                <label className="text-[10px] text-slate-500">Qty:</label>
                                <select
                                  value={returnQtys[item.saleItemId] || 1}
                                  onChange={e =>
                                    setReturnQtys(prev => ({
                                      ...prev,
                                      [item.saleItemId]: Number(e.target.value)
                                    }))
                                  }
                                  className="px-2 py-1 bg-white border border-slate-300 rounded-lg text-xs font-bold"
                                >
                                  {Array.from({ length: item.remainingReturnableQuantity }, (_, i) => i + 1).map(
                                    n => (
                                      <option key={n} value={n}>
                                        {n}
                                      </option>
                                    )
                                  )}
                                </select>

                                <label className="text-[10px] text-slate-500">Condition:</label>
                                <select
                                  value={itemConditions[item.saleItemId] || 'RESALABLE'}
                                  onChange={e =>
                                    setItemConditions(prev => ({
                                      ...prev,
                                      [item.saleItemId]: e.target.value as any
                                    }))
                                  }
                                  className="px-2 py-1 bg-white border border-slate-300 rounded-lg text-xs font-semibold"
                                >
                                  <option value="RESALABLE">Resalable (Restock)</option>
                                  <option value="DAMAGED">Damaged (No Restock)</option>
                                  <option value="DEFECTIVE">Defective (No Restock)</option>
                                </select>
                              </div>

                              <input
                                type="text"
                                placeholder="Condition notes / reason (optional)..."
                                value={conditionNotes[item.saleItemId] || ''}
                                onChange={e =>
                                  setConditionNotes(prev => ({
                                    ...prev,
                                    [item.saleItemId]: e.target.value
                                  }))
                                }
                                className="w-full px-2 py-1 bg-white border border-slate-200 rounded-lg text-[11px]"
                              />
                            </div>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>

          {/* Step 2B: If in EXCHANGE Mode, search and select replacement shoes */}
          {mode === 'EXCHANGE' && (
            <div className="bg-indigo-50/60 p-5 rounded-2xl border border-indigo-100 space-y-4">
              <h3 className="text-xs font-bold uppercase tracking-wider text-indigo-900 flex items-center gap-2">
                <Box className="w-4 h-4 text-indigo-600" />
                <span>Select New Replacement Footwear (Same Shoe New Size or Other Variant):</span>
              </h3>

              <div className="flex gap-2">
                <input
                  type="text"
                  value={replacementSearch}
                  onChange={e => setReplacementSearch(e.target.value)}
                  placeholder="Search replacement by size (e.g. 43, 9, 10), product name, article number, or SKU..."
                  className="flex-1 px-3 py-2 bg-white border border-indigo-200 rounded-xl text-xs"
                />
                <button
                  type="button"
                  onClick={handleSearchReplacements}
                  className="px-4 py-2 bg-indigo-600 hover:bg-indigo-700 text-white rounded-xl text-xs font-semibold transition-all"
                >
                  Lookup Replacement
                </button>
              </div>

              {/* Replacement Search Results */}
              {replacementResults.length > 0 && (
                <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3 pt-2">
                  {replacementResults.map(variant => {
                    const isAdded = Boolean(selectedReplacements[variant.id]);
                    return (
                      <div
                        key={variant.id}
                        className={`p-3 bg-white rounded-xl border transition-all flex flex-col justify-between ${
                          isAdded ? 'border-indigo-500 shadow-sm ring-2 ring-indigo-500/20' : 'border-slate-200'
                        }`}
                      >
                        <div>
                          <div className="flex justify-between items-start">
                            <span className="font-bold text-slate-900 text-xs">{variant.productName}</span>
                            <span className="text-xs font-black text-indigo-700">₹{variant.sellingPrice.toFixed(2)}</span>
                          </div>
                          <p className="text-[11px] text-slate-500 mt-0.5">
                            Size: <strong className="text-slate-800">{variant.sizeValue}</strong> ({variant.sizeSystemCode}) &bull;{' '}
                            {variant.color}
                          </p>
                          <span className="text-[10px] text-slate-400 font-mono block">SKU: {variant.sku}</span>
                          <span
                            className={`inline-block mt-1 px-2 py-0.5 rounded text-[10px] font-bold ${
                              variant.availableStock > 0
                                ? 'bg-emerald-100 text-emerald-800'
                                : 'bg-rose-100 text-rose-800'
                            }`}
                          >
                            Stock: {variant.availableStock} available
                          </span>
                        </div>

                        <div className="mt-3 pt-2 border-t border-slate-100 flex items-center justify-between">
                          {isAdded ? (
                            <button
                              type="button"
                              onClick={() => {
                                const copy = { ...selectedReplacements };
                                delete copy[variant.id];
                                setSelectedReplacements(copy);
                              }}
                              className="text-xs text-rose-600 font-bold hover:underline"
                            >
                              Remove
                            </button>
                          ) : (
                            <button
                              type="button"
                              disabled={variant.availableStock <= 0}
                              onClick={() => {
                                setSelectedReplacements(prev => ({ ...prev, [variant.id]: variant }));
                                setReplacementQtys(prev => ({ ...prev, [variant.id]: 1 }));
                              }}
                              className="px-3 py-1 bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white rounded-lg text-xs font-semibold"
                            >
                              Select Replacement
                            </button>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          )}

          {/* Reason Input */}
          <div>
            <label className="text-xs font-semibold text-slate-700 block mb-1">
              Reason for Return / Exchange:
            </label>
            <input
              type="text"
              value={returnReason}
              onChange={e => setReturnReason(e.target.value)}
              placeholder="e.g. Size tight, changed mind, slight sole damage..."
              className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs"
            />
          </div>

          {/* Step 3: Financial Settlement & Mode Summary */}
          <div className="bg-slate-50 p-5 rounded-2xl border border-slate-200 flex flex-col sm:flex-row justify-between items-start sm:items-center gap-6">
            <div className="space-y-1 text-xs">
              <div className="flex items-center gap-4">
                <span className="text-slate-500">Total Return Credit:</span>
                <span className="font-bold text-slate-900 text-sm">₹{returnCredit.toFixed(2)}</span>
              </div>
              {mode === 'EXCHANGE' && (
                <div className="flex items-center gap-4">
                  <span className="text-slate-500">Replacement Footwear Charge:</span>
                  <span className="font-bold text-indigo-700 text-sm">₹{replacementCharge.toFixed(2)}</span>
                </div>
              )}
            </div>

            {/* Net Difference & Payment Method Inputs */}
            <div className="flex flex-col sm:flex-row items-start sm:items-center gap-4">
              {/* Case 1: Pure Return or Exchange with Refund */}
              {(mode === 'RETURN' || difference < 0) && (
                <div className="space-y-1 text-right">
                  <span className="text-xs text-rose-700 font-bold block uppercase tracking-wider">
                    Refund Amount to Customer:
                  </span>
                  <span className="text-2xl font-black text-rose-600">
                    ₹{mode === 'RETURN' ? returnCredit.toFixed(2) : Math.abs(difference).toFixed(2)}
                  </span>
                  <div className="flex items-center gap-2 pt-1">
                    <select
                      value={refundMethod}
                      onChange={e => setRefundMethod(e.target.value as any)}
                      className="px-2.5 py-1.5 bg-white border border-slate-200 rounded-xl text-xs font-semibold"
                    >
                      <option value="CASH">Cash Refund</option>
                      <option value="UPI">UPI Refund</option>
                    </select>
                    {refundMethod === 'UPI' && (
                      <input
                        type="text"
                        placeholder="UPI Ref ID"
                        value={refundReference}
                        onChange={e => setRefundReference(e.target.value)}
                        className="w-28 px-2 py-1.5 bg-white border border-slate-200 rounded-xl text-xs font-mono"
                      />
                    )}
                  </div>
                </div>
              )}

              {/* Case 2: Exchange with Customer Paying Difference */}
              {mode === 'EXCHANGE' && difference > 0 && (
                <div className="space-y-1 text-right">
                  <span className="text-xs text-emerald-700 font-bold block uppercase tracking-wider">
                    Customer Pays Difference:
                  </span>
                  <span className="text-2xl font-black text-emerald-600">
                    ₹{difference.toFixed(2)}
                  </span>
                  <div className="flex items-center gap-2 pt-1">
                    <select
                      value={additionalPaymentMethod}
                      onChange={e => setAdditionalPaymentMethod(e.target.value as any)}
                      className="px-2.5 py-1.5 bg-white border border-slate-200 rounded-xl text-xs font-semibold"
                    >
                      <option value="CASH">Cash Payment</option>
                      <option value="UPI">UPI / QR Payment</option>
                    </select>
                    {additionalPaymentMethod === 'UPI' && (
                      <input
                        type="text"
                        placeholder="UPI Transaction ID"
                        value={additionalPaymentReference}
                        onChange={e => setAdditionalPaymentReference(e.target.value)}
                        className="w-32 px-2 py-1.5 bg-white border border-slate-200 rounded-xl text-xs font-mono"
                      />
                    )}
                  </div>
                </div>
              )}

              {/* Case 3: Even Exchange */}
              {mode === 'EXCHANGE' && difference === 0 && selectedItemIds.length > 0 && (
                <div className="text-right">
                  <span className="text-xs text-indigo-700 font-bold block uppercase tracking-wider">
                    Even Size Exchange
                  </span>
                  <span className="text-2xl font-black text-indigo-600">₹0.00</span>
                  <span className="text-[10px] text-slate-400 block">No price difference</span>
                </div>
              )}

              <button
                type="button"
                onClick={handleProcess}
                disabled={processing || selectedItemIds.length === 0}
                className="px-6 py-3 bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white rounded-2xl text-xs font-bold shadow-md transition-all self-stretch sm:self-auto"
              >
                {processing
                  ? 'Processing...'
                  : mode === 'RETURN'
                  ? 'Complete Return & Refund'
                  : 'Complete Size Exchange'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Step 4: Returns & Exchanges History Table */}
      <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-sm space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <Layers className="w-5 h-5 text-indigo-600" />
            <h2 className="text-base font-bold text-slate-900">Return &amp; Exchange Audit History</h2>
          </div>

          <div className="w-72">
            <input
              type="text"
              value={historySearch}
              onChange={e => setHistorySearch(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && loadReturnsHistory()}
              placeholder="Search by return # or invoice #..."
              className="w-full px-3 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs"
            />
          </div>
        </div>

        <div className="overflow-x-auto border border-slate-200 rounded-2xl overflow-hidden">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 border-b border-slate-200 text-slate-500 font-bold uppercase text-[10px]">
              <tr>
                <th className="py-3 px-4">Return Ref #</th>
                <th className="py-3 px-4">Type</th>
                <th className="py-3 px-4">Original Invoice</th>
                <th className="py-3 px-4">Date</th>
                <th className="py-3 px-4">Customer</th>
                <th className="py-3 px-4">Cashier</th>
                <th className="py-3 px-4 text-right">Net Adjustment</th>
                <th className="py-3 px-4 text-center">Receipt</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {historyLoading ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-slate-400">
                    Loading return records...
                  </td>
                </tr>
              ) : historyList.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-8 text-center text-slate-400">
                    No returns or exchanges recorded yet.
                  </td>
                </tr>
              ) : (
                historyList.map(item => (
                  <tr key={item.id} className="hover:bg-slate-50 transition-colors">
                    <td className="py-3 px-4 font-mono font-bold text-slate-900">
                      {item.returnNumber}
                    </td>
                    <td className="py-3 px-4">
                      <span
                        className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold ${
                          item.returnType === 'EXCHANGE'
                            ? 'bg-indigo-100 text-indigo-800'
                            : 'bg-rose-100 text-rose-800'
                        }`}
                      >
                        {item.returnType === 'EXCHANGE' ? (
                          <ArrowLeftRight className="w-3 h-3" />
                        ) : (
                          <RotateCcw className="w-3 h-3" />
                        )}
                        {item.returnType}
                      </span>
                    </td>
                    <td className="py-3 px-4 font-mono font-semibold text-indigo-600">
                      {item.originalSaleNumber}
                    </td>
                    <td className="py-3 px-4 text-slate-500">
                      {new Date(item.createdAt).toLocaleString()}
                    </td>
                    <td className="py-3 px-4 font-medium text-slate-800">
                      {item.customerName || 'Walk-in'}
                    </td>
                    <td className="py-3 px-4 text-slate-600">{item.processedByName}</td>
                    <td className="py-3 px-4 text-right font-bold">
                      {item.netRefundAmount > 0 ? (
                        <span className="text-rose-600">-₹{item.netRefundAmount.toFixed(2)} (Refund)</span>
                      ) : item.additionalPaymentAmount > 0 ? (
                        <span className="text-emerald-600">+₹{item.additionalPaymentAmount.toFixed(2)} (Paid)</span>
                      ) : (
                        <span className="text-slate-500">₹0.00 (Even)</span>
                      )}
                    </td>
                    <td className="py-3 px-4 text-center">
                      <button
                        onClick={() => handleOpenReceipt(item.id)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg text-xs font-semibold transition-colors"
                      >
                        <Printer className="w-3.5 h-3.5" />
                        <span>Voucher</span>
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Printable Receipt Modal */}
      <PrintableReturnReceiptModal
        receipt={activeReceipt}
        isOpen={Boolean(activeReceipt)}
        onClose={() => setActiveReceipt(null)}
      />
    </div>
  );
};
