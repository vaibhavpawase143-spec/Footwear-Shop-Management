import { useState, useEffect } from 'react'
import {
  Boxes,
  Layers,
  AlertTriangle,
  XCircle,
  Tag,
  ShieldAlert,
  Info
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { getInventorySummary } from '@/api/reports'
import type { InventorySummaryDto } from '@/types/reports'
import { formatCurrency, formatIndianNumber } from './reportDateUtils'

interface InventoryAnalyticsViewProps {
  locationId?: number
  lang?: 'en' | 'mr'
}

export function InventoryAnalyticsView({ locationId, lang = 'en' }: InventoryAnalyticsViewProps) {
  const [summary, setSummary] = useState<InventorySummaryDto | null>(null)
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    loadData()
  }, [locationId])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    try {
      const data = await getInventorySummary(locationId)
      setSummary(data)
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load inventory summary')
    } finally {
      setLoading(false)
    }
  }

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading inventory valuation...' : 'इन्व्हेंटरी मूल्यांकन लोड होत आहे...'}</div>
        </CardContent>
      </Card>
    )
  }

  if (error) {
    return (
      <Card className="border-red-200 bg-red-50">
        <CardContent className="p-6 text-center text-red-700 flex items-center justify-center gap-2">
          <ShieldAlert className="w-5 h-5" />
          <span>{error}</span>
        </CardContent>
      </Card>
    )
  }

  if (!summary) return null

  return (
    <div className="space-y-6">
      {/* Physical Units & Stock Health KPIs */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        {/* Total Variants */}
        <div className="bg-white p-4 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Layers className="w-4 h-4 text-blue-600" />
            {lang === 'en' ? 'Active Variants' : 'सक्रिय प्रकार (SKUs)'}
          </span>
          <div className="text-2xl font-bold text-slate-900 mt-1">
            {formatIndianNumber(summary.totalVariantsCount)}
          </div>
          <div className="text-xs text-slate-400 mt-0.5">Catalog shoe variants</div>
        </div>

        {/* Total Physical Stock */}
        <div className="bg-white p-4 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Boxes className="w-4 h-4 text-indigo-600" />
            {lang === 'en' ? 'Physical Stock' : 'एकूण भौतिक साठा'}
          </span>
          <div className="text-2xl font-bold text-indigo-700 mt-1">
            {formatIndianNumber(summary.totalPhysicalUnits)} <span className="text-sm font-normal text-slate-500">units</span>
          </div>
          <div className="text-xs text-slate-400 mt-0.5">In-store inventory count</div>
        </div>

        {/* Low Stock Alert */}
        <div className="bg-white p-4 rounded-xl border shadow-xs border-amber-200 bg-amber-50/20">
          <span className="text-xs font-semibold text-amber-800 uppercase flex items-center gap-1">
            <AlertTriangle className="w-4 h-4 text-amber-600" />
            {lang === 'en' ? 'Low Stock Alerts' : 'कमी साठा सूचना'}
          </span>
          <div className="text-2xl font-bold text-amber-700 mt-1">
            {formatIndianNumber(summary.lowStockVariantsCount)}
          </div>
          <div className="text-xs text-amber-600 mt-0.5">&le; 2 pairs remaining</div>
        </div>

        {/* Out of Stock Alert */}
        <div className="bg-white p-4 rounded-xl border shadow-xs border-rose-200 bg-rose-50/20">
          <span className="text-xs font-semibold text-rose-800 uppercase flex items-center gap-1">
            <XCircle className="w-4 h-4 text-rose-600" />
            {lang === 'en' ? 'Out of Stock' : 'साठा संपला (शून्य)'}
          </span>
          <div className="text-2xl font-bold text-rose-700 mt-1">
            {formatIndianNumber(summary.outOfStockVariantsCount)}
          </div>
          <div className="text-xs text-rose-600 mt-0.5">0 units available</div>
        </div>
      </div>

      {/* Strict Inventory Valuation Cards */}
      <Card>
        <CardHeader>
          <CardTitle className="text-lg flex items-center gap-2">
            <Tag className="w-5 h-5 text-blue-600" />
            {lang === 'en' ? 'Inventory Valuation Metrics' : 'इन्व्हेंटरी मूल्यांकन मेट्रिक्स'}
          </CardTitle>
          <CardDescription>
            {lang === 'en'
              ? 'Valuation calculated across on-hand inventory units using selling price and Maximum Retail Price (MRP).'
              : 'विक्री किंमत आणि कमाल किरकोळ किंमत (MRP) नुसार इन्व्हेंटरी मूल्य.'}
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {/* Retail Valuation (Selling Price Basis) */}
            <div className="bg-gradient-to-br from-blue-50 to-indigo-50 p-5 rounded-xl border border-blue-200">
              <div className="flex justify-between items-start">
                <span className="text-xs font-bold text-blue-900 uppercase">
                  {lang === 'en' ? 'Retail Valuation' : 'किरकोळ मूल्यांकन (विक्री दर)'}
                </span>
                <Badge className="bg-blue-600 text-[10px]">Selling Price Basis</Badge>
              </div>
              <div className="text-3xl font-extrabold text-blue-800 mt-2">
                {formatCurrency(summary.retailValuationSellingPriceBasis)}
              </div>
              <div className="text-xs text-blue-600 mt-1">
                &Sigma; (physical_quantity &times; selling_price)
              </div>
              <p className="text-[11px] text-slate-500 mt-2 leading-relaxed">
                Projected cash inflow if all current in-stock footwear units are sold at standard store selling price.
              </p>
            </div>

            {/* MRP Valuation */}
            <div className="bg-slate-50 p-5 rounded-xl border">
              <div className="flex justify-between items-start">
                <span className="text-xs font-bold text-slate-700 uppercase">
                  {lang === 'en' ? 'MRP Valuation' : 'कमाल छापील दर (MRP) मूल्य'}
                </span>
                <Badge variant="outline" className="text-[10px] text-slate-600">Printed Tag Basis</Badge>
              </div>
              <div className="text-3xl font-extrabold text-slate-800 mt-2">
                {formatCurrency(summary.mrpValuation)}
              </div>
              <div className="text-xs text-slate-500 mt-1">
                &Sigma; (physical_quantity &times; mrp)
              </div>
              <p className="text-[11px] text-slate-500 mt-2 leading-relaxed">
                Total printed tag value across all stock before promotional shop discounts.
              </p>
            </div>

            {/* Cost Valuation (Data Gap Notice) */}
            <div className="bg-amber-50/40 p-5 rounded-xl border border-amber-200 flex flex-col justify-between">
              <div>
                <div className="flex justify-between items-start">
                  <span className="text-xs font-bold text-amber-900 uppercase">
                    {lang === 'en' ? 'Purchase Cost Valuation' : 'खरेदी खर्च मूल्यांकन'}
                  </span>
                  <Badge variant="secondary" className="bg-amber-200 text-amber-900 font-mono text-[10px]">
                    {summary.costValuationStatus || 'UNSUPPORTED_DATA_GAP'}
                  </Badge>
                </div>
                <div className="text-xl font-bold text-amber-800 mt-2">
                  {summary.costValuationStatus === 'AVAILABLE'
                    ? `₹${Number(summary.costValuationBasis || 0).toFixed(2)}`
                    : 'Not Available'}
                </div>
                <p className="text-xs text-amber-900/80 mt-1">
                  {summary.costValuationMessage}
                </p>
              </div>
              <div className="text-[11px] text-amber-700/80 mt-3 flex items-center gap-1.5 pt-2 border-t border-amber-200/60">
                <Info className="w-3.5 h-3.5 flex-shrink-0" />
                <span>Unit purchase cost is not tracked; historical COGS valuation is omitted.</span>
              </div>
            </div>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
