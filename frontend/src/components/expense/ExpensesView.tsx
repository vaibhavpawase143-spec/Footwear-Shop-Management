import React, { useState, useEffect, useCallback } from 'react'
import { Wallet, Plus, RefreshCw } from 'lucide-react'
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { getExpenses, createExpense } from '@/api/expense'
import { getLocations } from '@/api/reports'
import type { StoreExpenseDto } from '@/types/expense'
import type { LocationDto } from '@/types/enterprise'

const EXPENSE_CATEGORIES = ['RENT', 'UTILITIES', 'SALARIES', 'FREIGHT', 'MARKETING', 'MAINTENANCE', 'OTHER']

export function ExpensesView() {
  const [expenses, setExpenses] = useState<StoreExpenseDto[]>([])
  const [locations, setLocations] = useState<LocationDto[]>([])
  const [selectedLocationId, setSelectedLocationId] = useState<number | undefined>(undefined)

  const [category, setCategory] = useState('RENT')
  const [amount, setAmount] = useState<number>(1000)
  const [description, setDescription] = useState('')
  const [paymentMethod, setPaymentMethod] = useState('CASH')
  const [formLocationId, setFormLocationId] = useState<string>('')

  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  const loadExpenses = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const list = await getExpenses(selectedLocationId)
      setExpenses(list)
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to load store expenses')
    } finally {
      setLoading(false)
    }
  }, [selectedLocationId])

  useEffect(() => {
    loadExpenses()
  }, [loadExpenses])

  useEffect(() => {
    try {
      if (typeof getLocations === 'function') {
        getLocations()
          .then(list => {
            if (Array.isArray(list)) {
              setLocations(list)
              if (list.length > 0) setFormLocationId(String(list[0].id))
            }
          })
          .catch(() => {})
      }
    } catch {
      // Partial mock environment
    }
  }, [])

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setSuccess(null)
    try {
      await createExpense({
        locationId: formLocationId ? Number(formLocationId) : undefined,
        category,
        amount,
        paymentMethod,
        description
      })
      setDescription('')
      setSuccess('Store expense recorded!')
      await loadExpenses()
    } catch (e: any) {
      setError(e.response?.data?.message || 'Failed to record expense')
    }
  }

  const totalAmount = expenses.reduce((sum, e) => sum + Number(e.amount || 0), 0)

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-white p-5 rounded-xl border border-slate-200 shadow-xs">
        <div>
          <h2 className="text-xl font-bold text-slate-900 flex items-center gap-2">
            <Wallet className="w-5 h-5 text-indigo-600" />
            Store Expenses &amp; Operating Overheads
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Track rent, utilities, salaries, and freight per store/warehouse (deducted from Net Profit)
          </p>
        </div>

        <div className="flex items-center gap-2">
          {locations.length > 0 && (
            <select
              aria-label="Expense Filter Location"
              value={selectedLocationId ?? ''}
              onChange={e => setSelectedLocationId(e.target.value ? Number(e.target.value) : undefined)}
              className="h-8 px-2.5 border border-slate-200 rounded-md text-xs bg-white text-slate-800"
            >
              <option value="">All Locations</option>
              {locations.map(l => (
                <option key={l.id} value={l.id}>{l.name}</option>
              ))}
            </select>
          )}
          <Button size="sm" variant="outline" onClick={loadExpenses} disabled={loading} className="gap-1.5">
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </Button>
        </div>
      </div>

      {error && <div className="bg-red-50 border border-red-200 text-red-700 px-4 py-2.5 rounded-lg text-xs">{error}</div>}
      {success && <div className="bg-emerald-50 border border-emerald-200 text-emerald-700 px-4 py-2.5 rounded-lg text-xs">{success}</div>}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Card>
          <CardHeader>
            <CardTitle className="text-sm">Record Store Expense</CardTitle>
            <CardDescription className="text-xs">Total Filtered: ₹{totalAmount.toFixed(2)}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} className="space-y-3 text-xs">
              {locations.length > 0 && (
                <div>
                  <label className="block font-semibold mb-1">Location</label>
                  <select
                    value={formLocationId}
                    onChange={e => setFormLocationId(e.target.value)}
                    className="w-full border rounded-md px-2.5 py-2 bg-white"
                  >
                    {locations.map(l => (
                      <option key={l.id} value={l.id}>{l.name}</option>
                    ))}
                  </select>
                </div>
              )}
              <div>
                <label className="block font-semibold mb-1">Category</label>
                <select
                  aria-label="Expense Category"
                  value={category}
                  onChange={e => setCategory(e.target.value)}
                  className="w-full border rounded-md px-2.5 py-2 bg-white"
                >
                  {EXPENSE_CATEGORIES.map(c => (
                    <option key={c} value={c}>{c}</option>
                  ))}
                </select>
              </div>
              <div className="grid grid-cols-2 gap-2">
                <div>
                  <label className="block font-semibold mb-1">Amount (₹)</label>
                  <input
                    type="number"
                    min={0.01}
                    step="0.01"
                    required
                    value={amount}
                    onChange={e => setAmount(Number(e.target.value))}
                    className="w-full border rounded-md px-2.5 py-1.5"
                  />
                </div>
                <div>
                  <label className="block font-semibold mb-1">Payment Mode</label>
                  <select
                    value={paymentMethod}
                    onChange={e => setPaymentMethod(e.target.value)}
                    className="w-full border rounded-md px-2.5 py-1.5 bg-white"
                  >
                    <option value="CASH">CASH</option>
                    <option value="UPI">UPI</option>
                    <option value="BANK_TRANSFER">BANK_TRANSFER</option>
                  </select>
                </div>
              </div>
              <input
                required
                placeholder="Description (e.g. Shop Rent Dec)"
                value={description}
                onChange={e => setDescription(e.target.value)}
                className="w-full border rounded-md px-2.5 py-2"
              />
              <Button type="submit" size="sm" className="w-full bg-indigo-600 hover:bg-indigo-700 text-white gap-1.5">
                <Plus className="w-3.5 h-3.5" /> Record Expense
              </Button>
            </form>
          </CardContent>
        </Card>

        <Card className="lg:col-span-2">
          <CardHeader>
            <CardTitle className="text-sm">Recorded Expenses</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead className="bg-slate-50 text-slate-600 uppercase">
                  <tr>
                    <th className="p-2.5">Expense #</th>
                    <th className="p-2.5">Date</th>
                    <th className="p-2.5">Location</th>
                    <th className="p-2.5">Category</th>
                    <th className="p-2.5">Description</th>
                    <th className="p-2.5 text-right">Amount</th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {expenses.map(exp => (
                    <tr key={exp.id}>
                      <td className="p-2.5 font-mono font-semibold">{exp.expenseNumber}</td>
                      <td className="p-2.5">{exp.expenseDate}</td>
                      <td className="p-2.5">{exp.locationName}</td>
                      <td className="p-2.5"><Badge variant="outline">{exp.category}</Badge></td>
                      <td className="p-2.5">{exp.description}</td>
                      <td className="p-2.5 text-right font-semibold">₹{Number(exp.amount || 0).toFixed(2)}</td>
                    </tr>
                  ))}
                  {expenses.length === 0 && (
                    <tr>
                      <td colSpan={6} className="p-4 text-center text-slate-400">No store expenses recorded</td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  )
}
