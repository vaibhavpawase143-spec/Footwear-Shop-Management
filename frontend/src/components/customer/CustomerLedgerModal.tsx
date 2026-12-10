import React, { useState, useEffect } from 'react';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import {
  Users,
  Search,
  IndianRupee,
  Receipt,
  ArrowUpRight,
  ArrowDownLeft,
  X,
  CreditCard,
  UserPlus,
  BookOpen
} from 'lucide-react';
import axios from 'axios';

interface Customer {
  id: number;
  name: string;
  phone: string;
  email?: string;
  address?: string;
  city?: string;
  creditLimit?: number;
  currentBalance: number;
  isActive: boolean;
}

interface LedgerEntry {
  id: number;
  customerId: number;
  customerName: string;
  saleId?: number;
  saleNumber?: string;
  entryType: 'DEBIT' | 'CREDIT';
  amount: number;
  balanceBefore: number;
  balanceAfter: number;
  paymentMethod?: string;
  referenceNumber?: string;
  notes?: string;
  createdBy: string;
  createdAt: string;
}

interface OutstandingSummary {
  totalCustomers: number;
  customersWithOutstanding: number;
  totalOutstandingBalance: number;
  topDebtors: Customer[];
}

interface CustomerLedgerModalProps {
  isOpen: boolean;
  onClose: () => void;
  tenantId: string;
}

export const CustomerLedgerModal: React.FC<CustomerLedgerModalProps> = ({ isOpen, onClose, tenantId }) => {
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCustomer, setSelectedCustomer] = useState<Customer | null>(null);
  const [ledgerEntries, setLedgerEntries] = useState<LedgerEntry[]>([]);
  const [summary, setSummary] = useState<OutstandingSummary | null>(null);
  const [loading, setLoading] = useState(false);

  // Collect Payment Form State
  const [collectAmount, setCollectAmount] = useState('');
  const [collectMethod, setCollectMethod] = useState<'CASH' | 'UPI'>('CASH');
  const [collectRef, setCollectRef] = useState('');
  const [collectNotes, setCollectNotes] = useState('');
  const [collecting, setCollecting] = useState(false);
  const [showCollectForm, setShowCollectForm] = useState(false);

  // New Customer Form State
  const [showNewCustomerForm, setShowNewCustomerForm] = useState(false);
  const [newName, setNewName] = useState('');
  const [newPhone, setNewPhone] = useState('');
  const [newCreditLimit, setNewCreditLimit] = useState('');

  useEffect(() => {
    if (isOpen) {
      fetchSummary();
      searchCustomers('');
    }
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  const fetchSummary = async () => {
    try {
      const res = await axios.get('/api/v1/customers/summary/outstanding', {
        headers: { 'X-Tenant-ID': tenantId }
      });
      if (res.data?.data) {
        setSummary(res.data.data);
      }
    } catch (err) {
      console.error('Failed to fetch outstanding summary', err);
    }
  };

  const searchCustomers = async (q: string) => {
    setLoading(true);
    try {
      const res = await axios.get('/api/v1/customers', {
        params: { query: q, size: 20 },
        headers: { 'X-Tenant-ID': tenantId }
      });
      if (res.data?.data?.content) {
        setCustomers(res.data.data.content);
      }
    } catch (err) {
      console.error('Failed to search customers', err);
    } finally {
      setLoading(false);
    }
  };

  const selectCustomer = async (cust: Customer) => {
    setSelectedCustomer(cust);
    setShowCollectForm(false);
    try {
      const res = await axios.get(`/api/v1/customers/${cust.id}/ledger`, {
        headers: { 'X-Tenant-ID': tenantId }
      });
      if (res.data?.data?.content) {
        setLedgerEntries(res.data.data.content);
      }
    } catch (err) {
      console.error('Failed to load ledger', err);
    }
  };

  const handleCreateCustomer = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName || !newPhone) return;

    try {
      const res = await axios.post('/api/v1/customers', {
        name: newName,
        phone: newPhone,
        creditLimit: newCreditLimit ? parseFloat(newCreditLimit) : 0
      }, {
        headers: { 'X-Tenant-ID': tenantId }
      });

      if (res.data?.data) {
        setNewName('');
        setNewPhone('');
        setNewCreditLimit('');
        setShowNewCustomerForm(false);
        searchCustomers('');
        selectCustomer(res.data.data);
      }
    } catch (err: any) {
      alert(err.response?.data?.message || 'Failed to create customer');
    }
  };

  const handleCollectPayment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedCustomer || !collectAmount) return;

    setCollecting(true);
    try {
      const res = await axios.post('/api/v1/customers/payments/collect', {
        customerId: selectedCustomer.id,
        amount: parseFloat(collectAmount),
        paymentMethod: collectMethod,
        transactionReference: collectRef,
        notes: collectNotes
      }, {
        headers: { 'X-Tenant-ID': tenantId }
      });

      if (res.data?.data) {
        alert(`Payment of ₹${collectAmount} collected! Receipt: ${res.data.data.receiptNumber}`);
        setCollectAmount('');
        setCollectRef('');
        setCollectNotes('');
        setShowCollectForm(false);
        // Refresh customer and ledger
        const updatedCust = await axios.get(`/api/v1/customers/${selectedCustomer.id}`, {
          headers: { 'X-Tenant-ID': tenantId }
        });
        if (updatedCust.data?.data) {
          selectCustomer(updatedCust.data.data);
        }
        fetchSummary();
        searchCustomers(searchQuery);
      }
    } catch (err: any) {
      alert(err.response?.data?.message || 'Failed to record payment');
    } finally {
      setCollecting(false);
    }
  };

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-xs p-4 overflow-y-auto">
      <div className="bg-slate-900 border border-slate-700 w-full max-w-6xl rounded-2xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh]">
        {/* Header */}
        <div className="p-4 bg-slate-800/80 border-b border-slate-700 flex justify-between items-center">
          <div className="flex items-center gap-3">
            <div className="p-2 bg-indigo-500/20 text-indigo-400 rounded-lg">
              <BookOpen className="w-6 h-6" />
            </div>
            <div>
              <h2 className="text-xl font-bold text-white flex items-center gap-2">
                Customer Khata & Udhari Management
                <Badge variant="outline" className="bg-amber-500/10 text-amber-400 border-amber-500/30">
                  Credit Sales
                </Badge>
              </h2>
              <p className="text-xs text-slate-400">Track customer credit accounts, passbook ledgers, and collect settlements</p>
            </div>
          </div>
          <button
            type="button"
            aria-label="Close"
            onClick={onClose}
            className="p-2 text-slate-400 hover:text-white rounded-lg hover:bg-slate-700"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Outstanding Metrics Bar */}
        {summary && (
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3 p-4 bg-slate-950/40 border-b border-slate-800">
            <div className="bg-slate-800/50 p-3 rounded-xl border border-slate-700/50 flex items-center gap-3">
              <Users className="w-8 h-8 text-blue-400 p-1.5 bg-blue-500/10 rounded-lg" />
              <div>
                <div className="text-xs text-slate-400">Total Customers</div>
                <div className="text-lg font-bold text-white">{summary.totalCustomers}</div>
              </div>
            </div>
            <div className="bg-slate-800/50 p-3 rounded-xl border border-slate-700/50 flex items-center gap-3">
              <Receipt className="w-8 h-8 text-amber-400 p-1.5 bg-amber-500/10 rounded-lg" />
              <div>
                <div className="text-xs text-slate-400">Customers with Due</div>
                <div className="text-lg font-bold text-amber-400">{summary.customersWithOutstanding}</div>
              </div>
            </div>
            <div className="bg-slate-800/50 p-3 rounded-xl border border-slate-700/50 flex items-center gap-3">
              <IndianRupee className="w-8 h-8 text-red-400 p-1.5 bg-red-500/10 rounded-lg" />
              <div>
                <div className="text-xs text-slate-400">Total Outstanding Udhari</div>
                <div className="text-lg font-bold text-red-400">₹{summary.totalOutstandingBalance?.toFixed(2)}</div>
              </div>
            </div>
          </div>
        )}

        {/* Main Body */}
        <div className="flex-1 overflow-hidden grid grid-cols-1 md:grid-cols-12">
          {/* Left Panel: Customer Directory */}
          <div className="md:col-span-4 border-r border-slate-800 p-4 flex flex-col gap-3 overflow-hidden">
            <div className="flex gap-2">
              <div className="relative flex-1">
                <Search className="w-4 h-4 absolute left-3 top-3 text-slate-400" />
                <input
                  type="text"
                  placeholder="Search name or phone..."
                  value={searchQuery}
                  onChange={(e) => {
                    setSearchQuery(e.target.value);
                    searchCustomers(e.target.value);
                  }}
                  className="w-full pl-9 pr-3 py-2 bg-slate-800 border border-slate-700 rounded-lg text-sm text-white placeholder-slate-500 focus:outline-none focus:border-indigo-500"
                />
              </div>
              <Button
                size="sm"
                variant="outline"
                onClick={() => setShowNewCustomerForm(!showNewCustomerForm)}
                className="bg-indigo-600/20 text-indigo-400 border-indigo-500/30 hover:bg-indigo-600/30"
              >
                <UserPlus className="w-4 h-4" />
              </Button>
            </div>

            {/* Create Customer Inline Form */}
            {showNewCustomerForm && (
              <form onSubmit={handleCreateCustomer} className="p-3 bg-slate-800/80 rounded-xl border border-slate-700 space-y-2">
                <div className="text-xs font-semibold text-indigo-400">Add New Customer Account</div>
                <input
                  type="text"
                  placeholder="Full Name *"
                  value={newName}
                  onChange={(e) => setNewName(e.target.value)}
                  className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-700 rounded text-xs text-white"
                  required
                />
                <input
                  type="tel"
                  placeholder="Phone Number *"
                  value={newPhone}
                  onChange={(e) => setNewPhone(e.target.value)}
                  className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-700 rounded text-xs text-white"
                  required
                />
                <input
                  type="number"
                  placeholder="Credit Limit (₹, Optional)"
                  value={newCreditLimit}
                  onChange={(e) => setNewCreditLimit(e.target.value)}
                  className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-700 rounded text-xs text-white"
                />
                <div className="flex justify-end gap-2 pt-1">
                  <Button type="button" size="sm" variant="ghost" onClick={() => setShowNewCustomerForm(false)} className="text-xs h-7">
                    Cancel
                  </Button>
                  <Button type="submit" size="sm" className="bg-indigo-600 hover:bg-indigo-500 text-xs h-7">
                    Save
                  </Button>
                </div>
              </form>
            )}

            {/* Customers List */}
            <div className="flex-1 overflow-y-auto space-y-2 pr-1">
              {loading ? (
                <div className="text-center py-8 text-xs text-slate-500">Loading customers...</div>
              ) : customers.length === 0 ? (
                <div className="text-center py-8 text-xs text-slate-500">No customers found</div>
              ) : (
                customers.map((c) => (
                  <div
                    key={c.id}
                    onClick={() => selectCustomer(c)}
                    className={`p-3 rounded-xl cursor-pointer transition-all border ${
                      selectedCustomer?.id === c.id
                        ? 'bg-indigo-600/20 border-indigo-500 text-white'
                        : 'bg-slate-800/40 border-slate-700/50 text-slate-300 hover:bg-slate-800 hover:border-slate-600'
                    }`}
                  >
                    <div className="flex justify-between items-start">
                      <div>
                        <div className="font-semibold text-sm">{c.name}</div>
                        <div className="text-xs text-slate-400">{c.phone}</div>
                      </div>
                      <div className="text-right">
                        <div className={`text-sm font-bold ${c.currentBalance > 0 ? 'text-red-400' : 'text-emerald-400'}`}>
                          ₹{c.currentBalance.toFixed(2)}
                        </div>
                        <div className="text-[10px] text-slate-500 uppercase">
                          {c.currentBalance > 0 ? 'Outstanding' : 'Clear'}
                        </div>
                      </div>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>

          {/* Right Panel: Passbook & Settlements */}
          <div className="md:col-span-8 p-4 flex flex-col gap-4 overflow-hidden">
            {selectedCustomer ? (
              <>
                {/* Customer Account Header */}
                <div className="p-4 bg-slate-800/60 rounded-xl border border-slate-700 flex flex-wrap justify-between items-center gap-3">
                  <div>
                    <h3 className="text-lg font-bold text-white flex items-center gap-2">
                      {selectedCustomer.name}
                      <Badge className={selectedCustomer.currentBalance > 0 ? 'bg-red-500/20 text-red-400 border-red-500/30' : 'bg-emerald-500/20 text-emerald-400 border-emerald-500/30'}>
                        {selectedCustomer.currentBalance > 0 ? `₹${selectedCustomer.currentBalance.toFixed(2)} Due` : 'All Dues Cleared'}
                      </Badge>
                    </h3>
                    <div className="text-xs text-slate-400 flex gap-4 mt-1">
                      <span>Phone: {selectedCustomer.phone}</span>
                      {selectedCustomer.creditLimit && selectedCustomer.creditLimit > 0 ? (
                        <span>Credit Limit: ₹{selectedCustomer.creditLimit}</span>
                      ) : null}
                    </div>
                  </div>
                  <div className="flex gap-2">
                    <Button
                      onClick={() => setShowCollectForm(!showCollectForm)}
                      className="bg-emerald-600 hover:bg-emerald-500 text-white text-xs flex items-center gap-1.5"
                    >
                      <CreditCard className="w-4 h-4" />
                      Collect Payment
                    </Button>
                  </div>
                </div>

                {/* Collect Payment Form Drawer/Box */}
                {showCollectForm && (
                  <form onSubmit={handleCollectPayment} className="p-4 bg-emerald-950/30 border border-emerald-600/40 rounded-xl space-y-3">
                    <div className="flex justify-between items-center">
                      <h4 className="text-sm font-bold text-emerald-400 flex items-center gap-2">
                        <Receipt className="w-4 h-4" />
                        Record Udhari Payment Settlement
                      </h4>
                      <button type="button" onClick={() => setShowCollectForm(false)} className="text-slate-400 hover:text-white">
                        <X className="w-4 h-4" />
                      </button>
                    </div>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                      <div>
                        <label className="text-xs text-slate-400 block mb-1">Amount (₹) *</label>
                        <input
                          type="number"
                          step="0.01"
                          placeholder="Amount in INR"
                          value={collectAmount}
                          onChange={(e) => setCollectAmount(e.target.value)}
                          className="w-full px-3 py-2 bg-slate-900 border border-slate-700 rounded-lg text-sm text-white"
                          required
                        />
                      </div>
                      <div>
                        <label className="text-xs text-slate-400 block mb-1">Payment Method *</label>
                        <select
                          value={collectMethod}
                          onChange={(e) => setCollectMethod(e.target.value as 'CASH' | 'UPI')}
                          className="w-full px-3 py-2 bg-slate-900 border border-slate-700 rounded-lg text-sm text-white"
                        >
                          <option value="CASH">CASH</option>
                          <option value="UPI">UPI / GPay / PhonePe</option>
                        </select>
                      </div>
                      <div>
                        <label className="text-xs text-slate-400 block mb-1">Reference / UTR</label>
                        <input
                          type="text"
                          placeholder="Optional UPI Ref or Cheque No"
                          value={collectRef}
                          onChange={(e) => setCollectRef(e.target.value)}
                          className="w-full px-3 py-2 bg-slate-900 border border-slate-700 rounded-lg text-sm text-white"
                        />
                      </div>
                    </div>
                    <div className="flex justify-end gap-2 pt-1">
                      <Button type="button" variant="ghost" size="sm" onClick={() => setShowCollectForm(false)}>
                        Cancel
                      </Button>
                      <Button type="submit" size="sm" disabled={collecting} className="bg-emerald-600 hover:bg-emerald-500 text-white">
                        {collecting ? 'Recording...' : 'Confirm Payment & Issue Receipt'}
                      </Button>
                    </div>
                  </form>
                )}

                {/* Ledger / Passbook Transactions Table */}
                <div className="flex-1 overflow-hidden flex flex-col bg-slate-900/60 rounded-xl border border-slate-800">
                  <div className="p-3 border-b border-slate-800 flex justify-between items-center text-xs text-slate-400 font-semibold uppercase tracking-wider">
                    <span>Transaction History / Passbook</span>
                    <span>{ledgerEntries.length} Transactions</span>
                  </div>
                  <div className="flex-1 overflow-y-auto">
                    <table className="w-full text-left text-xs text-slate-300">
                      <thead className="bg-slate-800/80 sticky top-0 text-slate-400 uppercase font-semibold">
                        <tr>
                          <th className="py-2.5 px-3">Date</th>
                          <th className="py-2.5 px-3">Type</th>
                          <th className="py-2.5 px-3">Reference</th>
                          <th className="py-2.5 px-3">Mode</th>
                          <th className="py-2.5 px-3 text-right">Debit (Owed)</th>
                          <th className="py-2.5 px-3 text-right">Credit (Paid)</th>
                          <th className="py-2.5 px-3 text-right">Balance</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800">
                        {ledgerEntries.length === 0 ? (
                          <tr>
                            <td colSpan={7} className="py-8 text-center text-slate-500">
                              No ledger entries found for this customer
                            </td>
                          </tr>
                        ) : (
                          ledgerEntries.map((entry) => (
                            <tr key={entry.id} className="hover:bg-slate-800/30">
                              <td className="py-2 px-3 whitespace-nowrap text-slate-400">
                                {new Date(entry.createdAt).toLocaleDateString()}
                              </td>
                              <td className="py-2 px-3">
                                {entry.entryType === 'DEBIT' ? (
                                  <span className="inline-flex items-center gap-1 text-red-400 font-medium">
                                    <ArrowUpRight className="w-3.5 h-3.5" /> Credit Sale
                                  </span>
                                ) : (
                                  <span className="inline-flex items-center gap-1 text-emerald-400 font-medium">
                                    <ArrowDownLeft className="w-3.5 h-3.5" /> Payment
                                  </span>
                                )}
                              </td>
                              <td className="py-2 px-3 font-mono text-slate-300">
                                {entry.referenceNumber || entry.saleNumber || '-'}
                              </td>
                              <td className="py-2 px-3 text-slate-400">
                                {entry.paymentMethod || '-'}
                              </td>
                              <td className="py-2 px-3 text-right font-medium text-red-400">
                                {entry.entryType === 'DEBIT' ? `₹${entry.amount.toFixed(2)}` : '-'}
                              </td>
                              <td className="py-2 px-3 text-right font-medium text-emerald-400">
                                {entry.entryType === 'CREDIT' ? `₹${entry.amount.toFixed(2)}` : '-'}
                              </td>
                              <td className="py-2 px-3 text-right font-bold text-white">
                                ₹{entry.balanceAfter.toFixed(2)}
                              </td>
                            </tr>
                          ))
                        )}
                      </tbody>
                    </table>
                  </div>
                </div>
              </>
            ) : (
              <div className="flex-1 flex flex-col items-center justify-center text-slate-500 gap-2">
                <BookOpen className="w-12 h-12 opacity-30" />
                <p className="text-sm">Select a customer from the left to view their Khata statement</p>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
