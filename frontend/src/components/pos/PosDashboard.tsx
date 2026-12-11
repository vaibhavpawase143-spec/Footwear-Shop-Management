import React, { useState, useEffect, useRef } from 'react';
import {
  Search,
  Barcode,
  ShoppingCart,
  Trash2,
  Plus,
  Minus,
  QrCode,
  Banknote,
  Receipt,
  User,
  Phone,
  AlertCircle,
  ShoppingBag
} from 'lucide-react';
import { posApi } from '../../api/pos';
import { getLocations } from '../../api/reports';
import { getShopSettings } from '../../api/tenant';
import { getCurrentUser } from '../../api/auth';
import type { PosVariant, CartItem, DigitalReceipt, SalesDailySummary } from '../../types/pos';
import type { TenantSettingsDto, UserSummaryDto } from '../../types';
import type { LocationDto } from '../../types/enterprise';
import { PrintableReceiptModal } from './PrintableReceiptModal';
import { CustomerLedgerModal } from '../customer/CustomerLedgerModal';

export interface PosDashboardProps {
  onNavigate?: (view: string) => void;
}

export const PosDashboard: React.FC<PosDashboardProps> = ({ onNavigate }) => {
  // State
  const [searchQuery, setSearchQuery] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<string>('ALL');
  const [sizeFilter, setSizeFilter] = useState<string>('ALL');
  const [barcodeInput, setBarcodeInput] = useState('');
  const [variants, setVariants] = useState<PosVariant[]>([]);
  const [loadingVariants, setLoadingVariants] = useState(false);
  const [cart, setCart] = useState<CartItem[]>([]);

  // Customer & Discount
  const [customerLookup, setCustomerLookup] = useState('');
  const [customerOptions, setCustomerOptions] = useState<Array<{ id: number; name: string; phone: string; currentBalance?: number }>>([]);
  const [showCustomerDropdown, setShowCustomerDropdown] = useState(false);
  const [customerName, setCustomerName] = useState('');
  const [customerPhone, setCustomerPhone] = useState('');
  const [customerGstin, setCustomerGstin] = useState('');
  const [isInterState, setIsInterState] = useState(false);
  const [discountPercent, setDiscountPercent] = useState<number>(0);
  const taxRate = 5.0; // Default 5%

  // Payment State
  const [paymentMethod, setPaymentMethod] = useState<'CASH' | 'UPI' | 'SPLIT' | 'CREDIT'>('CASH');
  const [cashTendered, setCashTendered] = useState<string>('');
  const [upiReference, setUpiReference] = useState('');
  const [upiConfirmed, setUpiConfirmed] = useState(false);
  const [splitCashAmount, setSplitCashAmount] = useState<string>('');
  const [splitUpiAmount, setSplitUpiAmount] = useState<string>('');
  const [creditAdvanceAmount, setCreditAdvanceAmount] = useState<string>('');

  // Status & Receipts
  const [checkingOut, setCheckingOut] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successReceipt, setSuccessReceipt] = useState<DigitalReceipt | null>(null);
  const [dailySummary, setDailySummary] = useState<SalesDailySummary | null>(null);
  const [currentUser, setCurrentUser] = useState<UserSummaryDto | null>(null);
  const [shopSettings, setShopSettings] = useState<TenantSettingsDto | null>(null);
  const [locations, setLocations] = useState<LocationDto[]>([]);
  const [selectedLocationId, setSelectedLocationId] = useState<number | undefined>(undefined);
  const [showKhataModal, setShowKhataModal] = useState(false);

  const barcodeInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'F2') {
        e.preventDefault();
        barcodeInputRef.current?.focus();
      } else if (e.key === 'F9' && cart.length > 0 && !checkingOut) {
        e.preventDefault();
        handleCheckout();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [cart.length, checkingOut]);

  // Fetch product variants on mount, search, or location change
  useEffect(() => {
    loadVariants(searchQuery);
  }, [searchQuery, selectedLocationId]);

  useEffect(() => {
    loadDailySummary();
    getCurrentUser().then(setCurrentUser).catch(() => {});
    getShopSettings().then(setShopSettings).catch(() => {});
    try {
      if (typeof getLocations === 'function') {
        getLocations()
          .then(list => {
            if (Array.isArray(list)) {
              setLocations(list);
              const def = list.find(l => l.isDefault);
              if (def) setSelectedLocationId(def.id);
            }
          })
          .catch(() => {});
      }
    } catch {
      // Partial mock environment
    }
  }, []);

  useEffect(() => {
    if (!showCustomerDropdown || typeof posApi.searchCustomers !== 'function') return;
    const timer = window.setTimeout(() => {
      posApi
        .searchCustomers(customerLookup)
        .then(setCustomerOptions)
        .catch(() => setCustomerOptions([]));
    }, 150);
    return () => window.clearTimeout(timer);
  }, [customerLookup, showCustomerDropdown]);

  const isOwnerOrAdmin = currentUser?.roles?.some(r => r === 'ROLE_SHOP_OWNER' || r === 'ROLE_SUPER_ADMIN') ?? true;
  const allowStaffDiscount = shopSettings?.allowStaffDiscount ?? true;
  const isDiscountDisabled = !isOwnerOrAdmin && !allowStaffDiscount;
  const maxDiscountPct = shopSettings?.maxDiscountPercentage ?? 100;

  const loadDailySummary = async () => {
    try {
      const summary = await posApi.getTodaySummary();
      setDailySummary(summary);
    } catch (err) {
      console.error('Failed to load daily summary:', err);
    }
  };

  const loadVariants = async (query: string) => {
    try {
      setLoadingVariants(true);
      const data = await posApi.searchVariants(query, selectedLocationId);
      setVariants(data);
    } catch (err) {
      console.error('Failed to load variants:', err);
    } finally {
      setLoadingVariants(false);
    }
  };

  const availableCategories = Array.from(
    new Set(variants.map(v => v.categoryName).filter(Boolean))
  ).sort();

  const availableSizes = Array.from(
    new Set(variants.map(v => v.sizeValue).filter(Boolean))
  ).sort((a, b) => a.localeCompare(b, undefined, { numeric: true }));

  const filteredVariants = variants.filter(v => {
    const matchesCategory = categoryFilter === 'ALL' || v.categoryName === categoryFilter;
    const matchesSize = sizeFilter === 'ALL' || v.sizeValue === sizeFilter;
    return matchesCategory && matchesSize;
  });

  // Fast Barcode Scanner handler
  const handleBarcodeSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!barcodeInput.trim()) return;

    setErrorMessage(null);
    try {
      const variant = await posApi.lookupVariant(barcodeInput.trim(), selectedLocationId);
      addToCart(variant);
      setBarcodeInput('');
    } catch (err: any) {
      setErrorMessage(err.response?.data?.message || `No product found for barcode/SKU: ${barcodeInput}`);
    }
  };

  // Add variant to Cart
  const addToCart = (variant: PosVariant) => {
    setErrorMessage(null);
    if (variant.availableStock <= 0) {
      setErrorMessage(`Cannot add "${variant.productName}". Out of stock!`);
      return;
    }

    setCart(prev => {
      const existing = prev.find(item => item.variantId === variant.id);
      if (existing) {
        if (existing.quantity >= variant.availableStock) {
          setErrorMessage(`Cannot add more. Only ${variant.availableStock} in stock!`);
          return prev;
        }
        return prev.map(item =>
          item.variantId === variant.id
            ? {
                ...item,
                quantity: item.quantity + 1,
                lineTotal: (item.quantity + 1) * item.unitPrice - item.discountAmount
              }
            : item
        );
      }

      const newItem: CartItem = {
        variantId: variant.id,
        productName: variant.productName,
        articleNumber: variant.articleNumber,
        brandName: variant.brandName,
        sizeSystemCode: variant.sizeSystemCode,
        sizeValue: variant.sizeValue,
        color: variant.color,
        sku: variant.sku,
        barcode: variant.barcode,
        unitPrice: variant.sellingPrice,
        mrp: variant.mrp,
        quantity: 1,
        discountAmount: 0,
        lineTotal: variant.sellingPrice,
        availableStock: variant.availableStock
      };
      return [...prev, newItem];
    });
  };

  const updateQuantity = (variantId: number, delta: number) => {
    setCart(prev =>
      prev
        .map(item => {
          if (item.variantId === variantId) {
            const newQty = item.quantity + delta;
            if (newQty <= 0) return null;
            if (newQty > item.availableStock) {
              setErrorMessage(`Cannot exceed available stock of ${item.availableStock}!`);
              return item;
            }
            return {
              ...item,
              quantity: newQty,
              lineTotal: newQty * item.unitPrice - item.discountAmount
            };
          }
          return item;
        })
        .filter((item): item is CartItem => item !== null)
    );
  };

  const removeFromCart = (variantId: number) => {
    setCart(prev => prev.filter(item => item.variantId !== variantId));
  };

  const clearCart = () => {
    setCart([]);
    setCustomerName('');
    setCustomerPhone('');
    setDiscountPercent(0);
    setCustomerName('');
    setCustomerPhone('');
    setCustomerGstin('');
    setIsInterState(false);
    setCashTendered('');
    setUpiReference('');
    setUpiConfirmed(false);
    setSplitCashAmount('');
    setSplitUpiAmount('');
    setCreditAdvanceAmount('');
    setErrorMessage(null);
  };

  // Calculations
  const subtotal = cart.reduce((sum, item) => sum + item.quantity * item.unitPrice, 0);
  const discountAmount = Number(((subtotal * discountPercent) / 100).toFixed(2));
  const taxableAmount = Math.max(0, subtotal - discountAmount);
  const taxAmount = Number(((taxableAmount * taxRate) / 100).toFixed(2));
  const grandTotal = Number((taxableAmount + taxAmount).toFixed(2));

  // Change computation for cash
  const tenderedNum = parseFloat(cashTendered) || 0;
  const changeDue = Math.max(0, tenderedNum - grandTotal);

  // Checkout Handler
  const handleCheckout = async () => {
    setErrorMessage(null);
    if (cart.length === 0) {
      setErrorMessage('Cart is empty. Please add items before checking out.');
      return;
    }

    if (paymentMethod === 'UPI' && !upiConfirmed) {
      setErrorMessage('Please confirm that the customer has completed the UPI payment.');
      return;
    }

    if (paymentMethod === 'CASH') {
      const tendered = parseFloat(cashTendered);
      if (isNaN(tendered) || tendered < grandTotal) {
        setErrorMessage(`Cash tendered (${tendered || 0}) is less than grand total (${grandTotal.toFixed(2)})`);
        return;
      }
    }

    const splitCash = parseFloat(splitCashAmount) || 0;
    const splitUpi = parseFloat(splitUpiAmount) || 0;
    if (paymentMethod === 'SPLIT') {
      if (splitCash <= 0 || splitUpi <= 0) {
        setErrorMessage('Enter both Cash and UPI amounts for a split payment.');
        return;
      }
      if (splitUpi > grandTotal) {
        setErrorMessage(`UPI amount (₹${splitUpi.toFixed(2)}) cannot exceed grand total (₹${grandTotal.toFixed(2)}).`);
        return;
      }
      if (splitCash + splitUpi < grandTotal) {
        setErrorMessage(`Split total (₹${(splitCash + splitUpi).toFixed(2)}) is less than grand total (₹${grandTotal.toFixed(2)}).`);
        return;
      }
    }

    const creditAdvance = parseFloat(creditAdvanceAmount) || 0;
    if (paymentMethod === 'CREDIT') {
      if (!customerPhone.trim()) {
        setErrorMessage('Customer phone number is required for Credit / Udhaar sales.');
        return;
      }
      if (creditAdvance < 0 || creditAdvance >= grandTotal) {
        setErrorMessage('Advance paid for Credit / Udhaar must be less than the grand total.');
        return;
      }
    }

    setCheckingOut(true);
    try {
      // Generate client-side UUID for idempotency
      const idempotencyKey = `POS-${Date.now()}-${Math.random().toString(36).substring(2, 9)}`;

      const paymentsPayload =
        paymentMethod === 'SPLIT'
          ? [
              { paymentMethod: 'CASH' as const, amount: splitCash },
              {
                paymentMethod: 'UPI' as const,
                amount: splitUpi,
                upiReference: upiReference.trim() || undefined,
              },
            ]
          : paymentMethod === 'CREDIT'
          ? creditAdvance > 0
            ? [{ paymentMethod: 'CASH' as const, amount: creditAdvance }]
            : []
          : [
              {
                paymentMethod,
                amount: paymentMethod === 'CASH' ? parseFloat(cashTendered) || grandTotal : grandTotal,
                upiReference: paymentMethod === 'UPI' ? upiReference.trim() || undefined : undefined,
              },
            ];

      const gstNoteParts: string[] = [];
      if (customerGstin.trim()) gstNoteParts.push(`Party GSTIN: ${customerGstin.trim().toUpperCase()}`);
      if (isInterState) gstNoteParts.push('Supply: Inter-State (IGST)');

      const sale = await posApi.checkout({
        idempotencyKey,
        locationId: selectedLocationId,
        customerName: customerName.trim() || undefined,
        customerPhone: customerPhone.trim() || undefined,
        discountPercentage: discountPercent > 0 ? discountPercent : undefined,
        allowCredit: paymentMethod === 'CREDIT' ? true : undefined,
        notes: gstNoteParts.length > 0 ? gstNoteParts.join(' | ') : undefined,
        items: cart.map(item => ({
          variantId: item.variantId,
          quantity: item.quantity,
          discountAmount: item.discountAmount
        })),
        payments: paymentsPayload
      });

      // Fetch digital receipt
      const receipt = await posApi.getReceipt(sale.id);
      setSuccessReceipt(receipt);

      // Refresh daily metrics & clear cart
      clearCart();
      loadDailySummary();
      loadVariants(searchQuery);
    } catch (err: any) {
      setErrorMessage(err.response?.data?.message || 'Checkout failed. Please check stock and payment details.');
    } finally {
      setCheckingOut(false);
    }
  };

  return (
    <div className="flex flex-col h-full bg-gray-50 overflow-hidden">
      {/* Top Header & Daily Performance Strip */}
      <div className="bg-white border-b border-gray-200 px-6 py-3 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-gray-900 flex items-center gap-2">
            <ShoppingBag className="w-6 h-6 text-indigo-600" />
            <span>Point of Sale (POS)</span>
          </h1>
          <p className="text-xs text-gray-500">
            Fast barcode lookup, cart billing, and Cash/UPI invoicing
            <span className="ml-2 px-1.5 py-0.5 bg-slate-100 text-slate-600 rounded font-mono text-[10px]">
              F2 Scan · F9 Pay
            </span>
          </p>
        </div>

        {/* Location Selector & Daily Summary Metrics */}
        <div className="flex flex-wrap items-center gap-3">
          <button
            type="button"
            onClick={() => setShowKhataModal(true)}
            className="px-3 py-1.5 bg-amber-50 hover:bg-amber-100 border border-amber-200 text-amber-800 rounded-lg text-xs font-semibold flex items-center gap-1.5 transition-colors"
          >
            <User className="w-3.5 h-3.5" />
            <span>Customer Khata</span>
          </button>
          {locations.length > 0 && (
            <select
              aria-label="POS Location"
              value={selectedLocationId ?? ''}
              onChange={e => setSelectedLocationId(e.target.value ? Number(e.target.value) : undefined)}
              className="px-3 py-1.5 border border-gray-200 rounded-lg text-xs bg-white text-gray-800 focus:outline-none focus:ring-2 focus:ring-indigo-500"
            >
              {locations.map(loc => (
                <option key={loc.id} value={loc.id}>
                  {loc.name} ({loc.locationType})
                </option>
              ))}
            </select>
          )}
          {dailySummary && (
            <div className="flex items-center gap-4 text-xs">
            <div className="px-3 py-1.5 bg-indigo-50 border border-indigo-100 rounded-lg">
              <span className="text-indigo-600 font-medium">Today's Revenue:</span>{' '}
              <span className="font-bold text-indigo-900">₹{dailySummary.totalRevenue.toFixed(2)}</span>
            </div>
            <div className="px-3 py-1.5 bg-emerald-50 border border-emerald-100 rounded-lg">
              <span className="text-emerald-600 font-medium">Cash:</span>{' '}
              <span className="font-bold text-emerald-900">₹{dailySummary.cashRevenue.toFixed(2)}</span>
            </div>
            <div className="px-3 py-1.5 bg-sky-50 border border-sky-100 rounded-lg">
              <span className="text-sky-600 font-medium">UPI:</span>{' '}
              <span className="font-bold text-sky-900">₹{dailySummary.upiRevenue.toFixed(2)}</span>
            </div>
            <div className="px-3 py-1.5 bg-purple-50 border border-purple-100 rounded-lg">
              <span className="text-purple-600 font-medium">Orders:</span>{' '}
              <span className="font-bold text-purple-900">{dailySummary.totalSalesCount}</span>
            </div>
          </div>
          )}
        </div>
      </div>

      {/* Main Split Screen */}
      <div className="flex-1 flex overflow-hidden">
        {/* Left Section: Catalog Browser & Quick Scanner */}
        <div className="flex-1 flex flex-col border-r border-gray-200 p-4 overflow-hidden">
          {/* Barcode & Search Controls */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3 mb-4">
            {/* Handheld Barcode / SKU Scanner Input */}
            <form onSubmit={handleBarcodeSubmit} className="relative">
              <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-indigo-500">
                <Barcode className="w-5 h-5" />
              </div>
              <input
                ref={barcodeInputRef}
                type="text"
                value={barcodeInput}
                onChange={e => setBarcodeInput(e.target.value)}
                placeholder="Scan Barcode or SKU & press Enter..."
                className="w-full pl-10 pr-20 py-2.5 bg-indigo-50/50 border border-indigo-200 rounded-xl text-sm font-medium focus:ring-2 focus:ring-indigo-500 focus:bg-white transition-all"
              />
              <button
                type="submit"
                className="absolute inset-y-1 right-1 px-3 bg-indigo-600 hover:bg-indigo-700 text-white rounded-lg text-xs font-medium transition-colors"
              >
                Scan
              </button>
            </form>

            {/* Keyword Filter (No Scanner Needed) */}
            <form
              onSubmit={e => {
                e.preventDefault();
                const inStockMatches = filteredVariants.filter(v => v.availableStock > 0);
                if (inStockMatches.length === 1) {
                  addToCart(inStockMatches[0]);
                } else if (inStockMatches.length > 1 && searchQuery.trim()) {
                  const q = searchQuery.trim().toLowerCase();
                  const exact = inStockMatches.find(
                    v => v.sku.toLowerCase() === q || v.articleNumber.toLowerCase() === q
                  );
                  if (exact) addToCart(exact);
                }
              }}
              className="relative"
            >
              <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-gray-400">
                <Search className="w-4 h-4" />
              </div>
              <input
                type="text"
                value={searchQuery}
                onChange={e => setSearchQuery(e.target.value)}
                placeholder="Search by brand, article, name, or size (no scanner needed)..."
                className="w-full pl-9 pr-4 py-2.5 bg-white border border-gray-200 rounded-xl text-sm focus:ring-2 focus:ring-indigo-500 transition-all"
              />
            </form>
          </div>

          {/* Category & Size Filters */}
          <div className="flex flex-wrap items-center gap-2 mb-3 text-xs">
            <select
              aria-label="Filter by category"
              value={categoryFilter}
              onChange={e => setCategoryFilter(e.target.value)}
              className="h-8 px-2.5 bg-white border border-gray-200 rounded-lg text-xs text-gray-700 focus:ring-2 focus:ring-indigo-500"
            >
              <option value="ALL">All Categories</option>
              {availableCategories.map(cat => (
                <option key={cat} value={cat}>{cat}</option>
              ))}
            </select>
            <select
              aria-label="Filter by size"
              value={sizeFilter}
              onChange={e => setSizeFilter(e.target.value)}
              className="h-8 px-2.5 bg-white border border-gray-200 rounded-lg text-xs text-gray-700 focus:ring-2 focus:ring-indigo-500"
            >
              <option value="ALL">All Sizes</option>
              {availableSizes.map(sz => (
                <option key={sz} value={sz}>Size {sz}</option>
              ))}
            </select>
            {(categoryFilter !== 'ALL' || sizeFilter !== 'ALL') && (
              <button
                type="button"
                onClick={() => {
                  setCategoryFilter('ALL');
                  setSizeFilter('ALL');
                }}
                className="text-[11px] font-medium text-indigo-600 hover:underline px-1.5"
              >
                Clear filters
              </button>
            )}
          </div>

          {/* Error Message Toast */}
          {errorMessage && (
            <div className="mb-3 p-3 bg-rose-50 border border-rose-200 rounded-xl flex items-center gap-2 text-rose-800 text-xs">
              <AlertCircle className="w-4 h-4 shrink-0 text-rose-600" />
              <span>{errorMessage}</span>
            </div>
          )}

          {/* Variants Grid */}
          <div className="flex-1 overflow-y-auto pr-1">
            {loadingVariants ? (
              <div className="flex items-center justify-center h-48 text-gray-400 text-sm">
                Loading products...
              </div>
            ) : filteredVariants.length === 0 ? (
              <div className="flex flex-col items-center justify-center min-h-[220px] p-6 text-center bg-slate-50/70 border border-dashed border-slate-200 rounded-2xl">
                <ShoppingBag className="w-10 h-10 text-slate-400 stroke-1 mb-2" />
                {variants.length === 0 && !searchQuery.trim() ? (
                  <>
                    <p className="text-sm font-semibold text-slate-700">No products or stock available for billing yet</p>
                    <p className="text-xs text-slate-500 mt-1 max-w-md">
                      You can bill without a barcode scanner—just add footwear in Catalog and receive stock via GRN or Inventory.
                    </p>
                    <div className="flex flex-wrap items-center justify-center gap-2 mt-4">
                      {onNavigate && (
                        <>
                          <button
                            type="button"
                            onClick={() => onNavigate('catalog')}
                            className="px-3 py-1.5 bg-indigo-600 hover:bg-indigo-700 text-white rounded-lg text-xs font-medium transition-colors"
                          >
                            Go to Footwear Catalog
                          </button>
                          <button
                            type="button"
                            onClick={() => onNavigate('purchase')}
                            className="px-3 py-1.5 bg-white border border-slate-300 hover:bg-slate-100 text-slate-700 rounded-lg text-xs font-medium transition-colors"
                          >
                            Purchases &amp; GRN
                          </button>
                          <button
                            type="button"
                            onClick={() => onNavigate('inventory')}
                            className="px-3 py-1.5 bg-white border border-slate-300 hover:bg-slate-100 text-slate-700 rounded-lg text-xs font-medium transition-colors"
                          >
                            Inventory &amp; Stock
                          </button>
                        </>
                      )}
                      <button
                        type="button"
                        onClick={() => loadVariants(searchQuery)}
                        className="px-3 py-1.5 bg-white border border-slate-200 hover:bg-slate-100 text-slate-600 rounded-lg text-xs font-medium transition-colors"
                      >
                        Refresh Stock
                      </button>
                    </div>
                  </>
                ) : (
                  <>
                    <p className="text-sm font-medium text-slate-600">No products found matching your search.</p>
                    <button
                      type="button"
                      onClick={() => {
                        setSearchQuery('');
                        setCategoryFilter('ALL');
                        setSizeFilter('ALL');
                      }}
                      className="mt-3 px-3 py-1.5 bg-white border border-slate-300 hover:bg-slate-100 text-slate-700 rounded-lg text-xs font-medium"
                    >
                      Clear Search &amp; Filters
                    </button>
                  </>
                )}
              </div>
            ) : (
              <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-3">
                {filteredVariants.map(v => {
                  const inStock = v.availableStock > 0;
                  const isLow = v.availableStock > 0 && v.availableStock <= 3;

                  return (
                    <div
                      key={v.id}
                      onClick={() => inStock && addToCart(v)}
                      className={`group relative bg-white border rounded-xl p-3 shadow-sm transition-all flex flex-col justify-between ${
                        inStock
                          ? 'border-gray-200 hover:border-indigo-400 hover:shadow-md cursor-pointer'
                          : 'border-gray-100 opacity-60 cursor-not-allowed bg-gray-50'
                      }`}
                    >
                      <div>
                        <div className="flex items-start justify-between gap-1 mb-1">
                          <span className="text-[10px] font-semibold uppercase px-1.5 py-0.5 rounded bg-gray-100 text-gray-600 truncate">
                            {v.brandName || 'Brand'}
                          </span>
                          <span
                            className={`text-[10px] font-bold px-1.5 py-0.5 rounded-full ${
                              !inStock
                                ? 'bg-red-100 text-red-700'
                                : isLow
                                ? 'bg-amber-100 text-amber-800'
                                : 'bg-emerald-100 text-emerald-800'
                            }`}
                          >
                            {inStock ? `${v.availableStock} in stock` : 'Out of stock'}
                          </span>
                        </div>

                        <h3 className="text-xs font-semibold text-gray-900 group-hover:text-indigo-600 transition-colors line-clamp-1">
                          {v.productName}
                        </h3>
                        <p className="text-[10px] text-gray-400 mb-2">
                          Art: {v.articleNumber}{v.categoryName ? ` · ${v.categoryName}` : ''}
                        </p>

                        <div className="flex flex-wrap gap-1 text-[10px] mb-2">
                          <span className="px-1.5 py-0.5 bg-indigo-50 text-indigo-700 rounded font-medium">
                            {v.sizeSystemCode} {v.sizeValue}
                          </span>
                          <span className="px-1.5 py-0.5 bg-gray-100 text-gray-700 rounded">
                            {v.color}
                          </span>
                        </div>
                      </div>

                      <div className="pt-2 border-t border-gray-100 flex items-center justify-between">
                        <div>
                          <div className="text-xs font-bold text-gray-900 tabular-nums">₹{v.sellingPrice.toFixed(2)}</div>
                          {v.mrp > v.sellingPrice && (
                            <div className="text-[10px] text-gray-400 line-through tabular-nums">₹{v.mrp.toFixed(2)}</div>
                          )}
                        </div>
                        <button
                          type="button"
                          disabled={!inStock}
                          className={`px-2 py-1 rounded-lg text-[11px] font-semibold inline-flex items-center gap-1 transition-colors ${
                            inStock
                              ? 'bg-indigo-50 text-indigo-700 group-hover:bg-indigo-600 group-hover:text-white'
                              : 'bg-gray-100 text-gray-400'
                          }`}
                        >
                          <Plus className="w-3 h-3" />
                          <span>{inStock ? 'Add' : 'Out'}</span>
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        {/* Right Section: Interactive Cart & Checkout Panel */}
        <div className="w-[380px] lg:w-[440px] bg-white flex flex-col shadow-xl z-10">
          {/* Cart Header */}
          <div className="p-4 border-b border-gray-100 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <ShoppingCart className="w-5 h-5 text-indigo-600" />
              <h2 className="font-bold text-gray-900">Current Cart</h2>
              <span className="text-xs font-semibold px-2 py-0.5 bg-indigo-100 text-indigo-800 rounded-full">
                {cart.reduce((sum, item) => sum + item.quantity, 0)} items
              </span>
            </div>
            {cart.length > 0 && (
              <button
                onClick={clearCart}
                className="text-xs text-rose-600 hover:text-rose-800 font-medium transition-colors"
              >
                Clear Cart
              </button>
            )}
          </div>

          {/* Cart Items List */}
          <div className="flex-1 overflow-y-auto p-4 space-y-2">
            {cart.length === 0 ? (
              <div className="flex flex-col items-center justify-center h-48 text-gray-400">
                <ShoppingCart className="w-12 h-12 stroke-1 mb-2 text-gray-300" />
                <p className="text-sm font-medium">Cart is empty</p>
                <p className="text-xs text-gray-400">Scan barcodes or click products on the left</p>
              </div>
            ) : (
              cart.map(item => (
                <div
                  key={item.variantId}
                  className="bg-gray-50 border border-gray-100 rounded-xl p-3 flex flex-col gap-2"
                >
                  <div className="flex justify-between items-start">
                    <div className="flex-1 pr-2">
                      <h4 className="text-xs font-bold text-gray-900 line-clamp-1">{item.productName}</h4>
                      <p className="text-[10px] text-gray-500">
                        {item.brandName} • Size: {item.sizeValue} ({item.sizeSystemCode}) • {item.color}
                      </p>
                    </div>
                    <button
                      onClick={() => removeFromCart(item.variantId)}
                      className="text-gray-400 hover:text-rose-600 p-1 transition-colors"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>

                  <div className="flex items-center justify-between text-xs pt-1">
                    <div className="flex items-center gap-2 bg-white border border-gray-200 rounded-lg p-0.5 shadow-sm">
                      <button
                        onClick={() => updateQuantity(item.variantId, -1)}
                        className="p-1 text-gray-600 hover:text-indigo-600 rounded"
                      >
                        <Minus className="w-3 h-3" />
                      </button>
                      <span className="w-6 text-center font-bold text-gray-800">{item.quantity}</span>
                      <button
                        onClick={() => updateQuantity(item.variantId, 1)}
                        className="p-1 text-gray-600 hover:text-indigo-600 rounded"
                      >
                        <Plus className="w-3 h-3" />
                      </button>
                    </div>

                    <div className="text-right">
                      <div className="font-bold text-gray-900">₹{item.lineTotal.toFixed(2)}</div>
                      <div className="text-[10px] text-gray-400">@ ₹{item.unitPrice.toFixed(2)} / pair</div>
                    </div>
                  </div>
                </div>
              ))
            )}
          </div>

          {/* Customer & Discount Controls */}
          {cart.length > 0 && (
            <div className="p-4 border-t border-gray-100 bg-gray-50/70 space-y-3">
              {/* Existing / Old Customer Live Dropdown + Optional Customer info */}
              <div className="relative text-xs">
                <div className="flex items-center gap-1.5">
                  <div className="relative flex-1">
                    <Search className="w-3.5 h-3.5 absolute left-2.5 top-2.5 text-gray-400" />
                    <input
                      type="text"
                      value={customerLookup}
                      onFocus={() => setShowCustomerDropdown(true)}
                      onBlur={() => window.setTimeout(() => setShowCustomerDropdown(false), 180)}
                      onChange={e => {
                        setCustomerLookup(e.target.value);
                        setShowCustomerDropdown(true);
                      }}
                      placeholder="Select old customer by Name or Mobile..."
                      className="w-full pl-8 pr-2 py-1.5 bg-white border border-gray-200 rounded-lg text-xs"
                    />
                  </div>
                  {(customerName || customerPhone) && (
                    <button
                      type="button"
                      onClick={() => {
                        setCustomerName('');
                        setCustomerPhone('');
                        setCustomerLookup('');
                      }}
                      className="px-2 py-1.5 rounded-lg border border-gray-200 bg-white text-[11px] font-medium text-gray-600 hover:bg-gray-100 shrink-0"
                    >
                      Walk-in
                    </button>
                  )}
                </div>

                {showCustomerDropdown && customerOptions.length > 0 && (
                  <div className="absolute left-0 right-0 mt-1 max-h-40 overflow-y-auto bg-white border border-gray-200 rounded-lg shadow-lg z-20 divide-y divide-gray-100">
                    {customerOptions.map(c => (
                      <button
                        key={c.id}
                        type="button"
                        onMouseDown={e => {
                          e.preventDefault();
                          setCustomerName(c.name);
                          setCustomerPhone(c.phone || '');
                          setCustomerLookup(`${c.name} (${c.phone})`);
                          setShowCustomerDropdown(false);
                        }}
                        className="w-full px-3 py-2 text-left hover:bg-indigo-50 flex items-center justify-between gap-2"
                      >
                        <div>
                          <span className="font-semibold text-gray-900">{c.name}</span>
                          <span className="ml-2 text-gray-500 tabular-nums">{c.phone}</span>
                        </div>
                        {c.currentBalance && c.currentBalance > 0 ? (
                          <span className="text-[10px] font-semibold text-amber-700 tabular-nums">
                            Due ₹{c.currentBalance.toFixed(0)}
                          </span>
                        ) : null}
                      </button>
                    ))}
                  </div>
                )}
              </div>

              <div className="grid grid-cols-2 gap-2 text-xs">
                <div className="relative">
                  <User className="w-3.5 h-3.5 absolute left-2.5 top-2.5 text-gray-400" />
                  <input
                    type="text"
                    value={customerName}
                    onChange={e => setCustomerName(e.target.value)}
                    placeholder="Customer Name"
                    className="w-full pl-8 pr-2 py-1.5 bg-white border border-gray-200 rounded-lg text-xs"
                  />
                </div>
                <div className="relative">
                  <Phone className="w-3.5 h-3.5 absolute left-2.5 top-2.5 text-gray-400" />
                  <input
                    type="text"
                    value={customerPhone}
                    onChange={e => setCustomerPhone(e.target.value)}
                    placeholder="Customer Phone"
                    className="w-full pl-8 pr-2 py-1.5 bg-white border border-gray-200 rounded-lg text-xs"
                  />
                </div>
              </div>

              {/* B2B GSTIN & Inter-State Supply */}
              <div className="flex items-center gap-2 text-xs">
                <input
                  type="text"
                  maxLength={15}
                  value={customerGstin}
                  onChange={e => setCustomerGstin(e.target.value.toUpperCase())}
                  placeholder="Party GSTIN (Optional B2B)"
                  className="flex-1 px-2.5 py-1.5 bg-white border border-gray-200 rounded-lg text-xs font-mono uppercase"
                />
                <label className="flex items-center gap-1.5 text-[11px] text-gray-600 font-medium cursor-pointer shrink-0">
                  <input
                    type="checkbox"
                    checked={isInterState}
                    onChange={e => setIsInterState(e.target.checked)}
                    className="rounded border-gray-300 text-indigo-600 focus:ring-indigo-500"
                  />
                  IGST
                </label>
              </div>

              {/* Discount Selector */}
              {isDiscountDisabled ? (
                <div className="py-1 px-2.5 bg-amber-50 border border-amber-200 rounded-lg text-amber-800 text-[11px] font-medium text-center">
                  Staff discounts are disabled by shop policy.
                </div>
              ) : (
                <div className="flex items-center justify-between text-xs">
                  <span className="text-gray-600 font-medium">Discount:</span>
                  <div className="flex items-center gap-1">
                    {[0, 5, 10, 15, 20].filter(pct => pct <= maxDiscountPct).map(pct => (
                      <button
                        key={pct}
                        type="button"
                        onClick={() => setDiscountPercent(pct)}
                        className={`px-2 py-0.5 rounded text-[11px] font-semibold transition-all ${
                          discountPercent === pct
                            ? 'bg-indigo-600 text-white shadow-sm'
                            : 'bg-white border border-gray-200 text-gray-600 hover:border-gray-400'
                        }`}
                      >
                        {pct}%
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Totals Breakdown */}
              <div className="space-y-1 text-xs border-t border-gray-200 pt-2 text-gray-600">
                <div className="flex justify-between">
                  <span>Subtotal:</span>
                  <span className="font-medium">₹{subtotal.toFixed(2)}</span>
                </div>
                {discountAmount > 0 && (
                  <div className="flex justify-between text-emerald-700">
                    <span>Discount ({discountPercent}%):</span>
                    <span>-₹{discountAmount.toFixed(2)}</span>
                  </div>
                )}
                {taxAmount > 0 && (
                  <>
                    <div className="flex justify-between">
                      <span>Tax ({taxRate}% {isInterState ? 'IGST' : 'GST'}):</span>
                      <span className="tabular-nums">+₹{taxAmount.toFixed(2)}</span>
                    </div>
                    {!isInterState && (
                      <div className="flex justify-between text-[10px] text-gray-400 pl-2 tabular-nums">
                        <span>CGST ({(taxRate / 2).toFixed(1)}%) / SGST ({(taxRate / 2).toFixed(1)}%):</span>
                        <span>₹{(taxAmount / 2).toFixed(2)} + ₹{(taxAmount / 2).toFixed(2)}</span>
                      </div>
                    )}
                  </>
                )}
                <div className="flex justify-between text-base font-extrabold text-gray-900 border-t border-gray-200 pt-1.5">
                  <span>Grand Total:</span>
                  <span className="text-indigo-600 tabular-nums">₹{grandTotal.toFixed(2)}</span>
                </div>
              </div>

              {/* Payment Mode (Cash, UPI, Split, Credit/Udhaar) */}
              <div className="space-y-2 border-t border-gray-200 pt-2">
                <span className="text-xs font-semibold text-gray-700">Select Payment Method:</span>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('CASH')}
                    className={`flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border text-xs font-bold transition-all ${
                      paymentMethod === 'CASH'
                        ? 'bg-emerald-600 text-white border-emerald-600 shadow-sm'
                        : 'bg-white border-gray-200 text-gray-700 hover:bg-gray-100'
                    }`}
                  >
                    <Banknote className="w-4 h-4" />
                    <span>Cash</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('UPI')}
                    className={`flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border text-xs font-bold transition-all ${
                      paymentMethod === 'UPI'
                        ? 'bg-sky-600 text-white border-sky-600 shadow-sm'
                        : 'bg-white border-gray-200 text-gray-700 hover:bg-gray-100'
                    }`}
                  >
                    <QrCode className="w-4 h-4" />
                    <span>UPI / QR</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('SPLIT')}
                    className={`flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border text-xs font-bold transition-all ${
                      paymentMethod === 'SPLIT'
                        ? 'bg-indigo-600 text-white border-indigo-600 shadow-sm'
                        : 'bg-white border-gray-200 text-gray-700 hover:bg-gray-100'
                    }`}
                  >
                    <span>Split (Cash + UPI)</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('CREDIT')}
                    className={`flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl border text-xs font-bold transition-all ${
                      paymentMethod === 'CREDIT'
                        ? 'bg-amber-600 text-white border-amber-600 shadow-sm'
                        : 'bg-white border-gray-200 text-gray-700 hover:bg-gray-100'
                    }`}
                  >
                    <span>Credit / Udhaar</span>
                  </button>
                </div>

                {/* Cash Details */}
                {paymentMethod === 'CASH' && (
                  <div className="p-2.5 bg-emerald-50/60 border border-emerald-100 rounded-xl space-y-1.5 text-xs">
                    <div className="flex items-center justify-between">
                      <span className="text-emerald-900 font-medium">Cash Tendered:</span>
                      <input
                        type="number"
                        step="0.01"
                        value={cashTendered}
                        onChange={e => setCashTendered(e.target.value)}
                        placeholder={`Min ₹${grandTotal.toFixed(2)}`}
                        className="w-32 px-2.5 py-1 bg-white border border-emerald-300 rounded-lg text-right font-bold text-gray-900 text-xs focus:ring-1 focus:ring-emerald-500"
                      />
                    </div>
                    {tenderedNum >= grandTotal && (
                      <div className="flex items-center justify-between text-emerald-800 font-bold border-t border-emerald-200/60 pt-1">
                        <span>Change to Return:</span>
                        <span>₹{changeDue.toFixed(2)}</span>
                      </div>
                    )}
                  </div>
                )}

                {/* UPI Details & Confirmation Workflow */}
                {paymentMethod === 'UPI' && (
                  <div className="p-2.5 bg-sky-50/60 border border-sky-100 rounded-xl space-y-2 text-xs">
                    <p className="text-sky-900 font-medium text-[11px]">
                      Show shop static QR code to customer for amount <span className="font-bold">₹{grandTotal.toFixed(2)}</span>
                    </p>
                    <input
                      type="text"
                      value={upiReference}
                      onChange={e => setUpiReference(e.target.value)}
                      placeholder="UPI Transaction ID / Ref Number (Optional)"
                      className="w-full px-2.5 py-1.5 bg-white border border-sky-300 rounded-lg text-xs"
                    />
                    <label className="flex items-center gap-2 cursor-pointer text-[11px] text-sky-950 font-medium">
                      <input
                        type="checkbox"
                        checked={upiConfirmed}
                        onChange={e => setUpiConfirmed(e.target.checked)}
                        className="rounded border-sky-400 text-sky-600 focus:ring-sky-500"
                      />
                      <span>Confirmed payment received on shop UPI account</span>
                    </label>
                  </div>
                )}

                {/* Split Payment (Cash + UPI) */}
                {paymentMethod === 'SPLIT' && (
                  <div className="p-2.5 bg-indigo-50/70 border border-indigo-200 rounded-xl space-y-2 text-xs">
                    <div className="grid grid-cols-2 gap-2">
                      <div>
                        <span className="block text-[11px] font-medium text-indigo-900 mb-0.5">Cash Part (₹)</span>
                        <input
                          type="number"
                          step="0.01"
                          value={splitCashAmount}
                          onChange={e => setSplitCashAmount(e.target.value)}
                          placeholder="0.00"
                          className="w-full px-2 py-1 bg-white border border-indigo-200 rounded-lg text-right font-bold text-xs"
                        />
                      </div>
                      <div>
                        <span className="block text-[11px] font-medium text-indigo-900 mb-0.5">UPI Part (₹)</span>
                        <input
                          type="number"
                          step="0.01"
                          value={splitUpiAmount}
                          onChange={e => setSplitUpiAmount(e.target.value)}
                          placeholder="0.00"
                          className="w-full px-2 py-1 bg-white border border-indigo-200 rounded-lg text-right font-bold text-xs"
                        />
                      </div>
                    </div>
                    <input
                      type="text"
                      value={upiReference}
                      onChange={e => setUpiReference(e.target.value)}
                      placeholder="UPI UTR / Ref Number (Optional)"
                      className="w-full px-2.5 py-1 bg-white border border-indigo-200 rounded-lg text-xs"
                    />
                  </div>
                )}

                {/* Credit / Udhaar Sale */}
                {paymentMethod === 'CREDIT' && (
                  <div className="p-2.5 bg-amber-50/80 border border-amber-200 rounded-xl space-y-2 text-xs">
                    <p className="text-amber-900 font-medium text-[11px]">
                      Customer phone is required. Unpaid balance is posted to Customer Khata (Udhaar).
                    </p>
                    <div className="flex items-center justify-between">
                      <span className="text-amber-900 font-medium">Advance Paid (Cash ₹):</span>
                      <input
                        type="number"
                        step="0.01"
                        min={0}
                        value={creditAdvanceAmount}
                        onChange={e => setCreditAdvanceAmount(e.target.value)}
                        placeholder="0.00"
                        className="w-28 px-2 py-1 bg-white border border-amber-300 rounded-lg text-right font-bold text-xs"
                      />
                    </div>
                    <div className="flex items-center justify-between text-amber-900 font-bold border-t border-amber-200 pt-1 tabular-nums">
                      <span>Due to Khata:</span>
                      <span>₹{Math.max(0, grandTotal - (parseFloat(creditAdvanceAmount) || 0)).toFixed(2)}</span>
                    </div>
                  </div>
                )}
              </div>

              {/* Complete Sale Button */}
              <button
                disabled={checkingOut}
                onClick={handleCheckout}
                className={`w-full py-3 rounded-xl font-bold text-sm text-white shadow-lg transition-all flex items-center justify-center gap-2 ${
                  checkingOut
                    ? 'bg-gray-400 cursor-not-allowed'
                    : 'bg-indigo-600 hover:bg-indigo-700 active:scale-[0.99] shadow-indigo-200'
                }`}
              >
                <Receipt className="w-4 h-4" />
                <span>{checkingOut ? 'Processing Checkout...' : `Complete Sale (₹${grandTotal.toFixed(2)})`}</span>
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Printable Thermal Receipt Modal */}
      <PrintableReceiptModal
        receipt={successReceipt}
        isOpen={Boolean(successReceipt)}
        onClose={() => setSuccessReceipt(null)}
      />

      {/* Customer Khata / Udhari Collection Modal */}
      <CustomerLedgerModal
        isOpen={showKhataModal}
        onClose={() => setShowKhataModal(false)}
        tenantId={currentUser?.tenantId || localStorage.getItem('tenant_id') || 'tenant-demo'}
      />
    </div>
  );
};
