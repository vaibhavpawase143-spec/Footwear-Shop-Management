import { useState, useEffect } from 'react'
import {
  FileText,
  AlertCircle,
  Building2,
  Lock,
  Percent,
  CheckCircle2,
  Layers
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { getGstOverview } from '@/api/reports'
import { gstApi } from '@/api/gst'
import type { GstAnalyticsDto } from '@/types/reports'
import type { HsnSummary } from '@/types/gst'
import { formatCurrency, formatIndianNumber } from './reportDateUtils'

interface GstAnalyticsViewProps {
  isOwnerOrAdmin: boolean
  startDate?: string
  endDate?: string
  lang?: 'en' | 'mr'
}

export function GstAnalyticsView({
  isOwnerOrAdmin,
  startDate,
  endDate,
  lang = 'en'
}: GstAnalyticsViewProps) {
  const [gstOverview, setGstOverview] = useState<GstAnalyticsDto | null>(null)
  const [hsnList, setHsnList] = useState<HsnSummary[]>([])
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (isOwnerOrAdmin) {
      loadData()
    } else {
      setLoading(false)
    }
  }, [isOwnerOrAdmin, startDate, endDate])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    try {
      const [ovData, hsnData] = await Promise.all([
        getGstOverview(startDate, endDate),
        gstApi.getHsnSummary(startDate, endDate)
      ])
      setGstOverview(ovData)
      setHsnList(hsnData || [])
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load GST analytics data')
    } finally {
      setLoading(false)
    }
  }

  // Permission Gate
  if (!isOwnerOrAdmin) {
    return (
      <Card className="border-amber-200 bg-amber-50/30">
        <CardContent className="p-12 text-center space-y-3">
          <div className="mx-auto w-12 h-12 rounded-full bg-amber-100 flex items-center justify-center text-amber-700">
            <Lock className="w-6 h-6" />
          </div>
          <h3 className="text-lg font-bold text-slate-900">
            {lang === 'en' ? 'Owner Authorization Required' : 'फक्त दुकान मालकांसाठी'}
          </h3>
          <p className="text-sm text-slate-600 max-w-md mx-auto">
            {lang === 'en'
              ? 'GST tax liabilities, HSN summaries, and government filing analytics are confidential financial data restricted to Shop Owners and Super Admins.'
              : 'जीएसटी कर आणि एचएसएन सारांश अहवाल गोपनीय असल्याने फक्त दुकान मालकांसाठी उपलब्ध आहेत.'}
          </p>
        </CardContent>
      </Card>
    )
  }

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading GST compliance analytics...' : 'जीएसटी विश्लेषण लोड होत आहे...'}</div>
        </CardContent>
      </Card>
    )
  }

  if (error) {
    return (
      <Card className="border-red-200 bg-red-50">
        <CardContent className="p-6 text-center text-red-700 flex items-center justify-center gap-2">
          <AlertCircle className="w-5 h-5" />
          <span>{error}</span>
        </CardContent>
      </Card>
    )
  }

  if (!gstOverview) return null

  return (
    <div className="space-y-6">
      {/* Registration Status Banner */}
      {!gstOverview.isGstRegistered ? (
        <div className="bg-amber-50 border border-amber-300 rounded-xl p-4 flex items-start gap-3 text-amber-900">
          <AlertCircle className="w-5 h-5 text-amber-600 mt-0.5 flex-shrink-0" />
          <div>
            <div className="font-bold text-sm">
              {lang === 'en' ? 'Shop is Not GST Registered (Unregistered Status)' : 'दुकान जीएसटी अंतर्गत नोंदणीकृत नाही'}
            </div>
            <p className="text-xs text-amber-800/90 mt-0.5">
              {lang === 'en'
                ? 'GST figures displayed below represent calculated internal tax indicators based on catalog product rates, but no official GST returns are legally mandated.'
                : 'खाली दाखवलेले आकडे केवळ अंतर्गत संदर्भासाठी आहेत.'}
            </p>
          </div>
        </div>
      ) : (
        <div className="bg-emerald-50 border border-emerald-300 rounded-xl p-4 flex items-center justify-between text-emerald-900">
          <div className="flex items-center gap-3">
            <CheckCircle2 className="w-5 h-5 text-emerald-600 flex-shrink-0" />
            <div>
              <div className="font-bold text-sm flex items-center gap-2">
                <span>GSTIN:</span>
                <span className="font-mono bg-white px-2 py-0.5 rounded border border-emerald-300 text-slate-900">
                  {gstOverview.gstin || '-'}
                </span>
              </div>
              <p className="text-xs text-emerald-800 mt-0.5">
                Registration Type: {gstOverview.registrationType || 'REGULAR'} &bull; Standard Filing
              </p>
            </div>
          </div>
          <Badge className="bg-emerald-600">Active Taxpayer</Badge>
        </div>
      )}

      {/* GST Tax Overview KPIs */}
      <div className="grid grid-cols-2 md:grid-cols-4 lg:grid-cols-6 gap-3">
        {/* Total Taxable Sales */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Building2 className="w-3.5 h-3.5 text-blue-600" />
            {lang === 'en' ? 'Taxable Supplies' : 'करपात्र पुरवठा'}
          </span>
          <div className="text-xl font-bold text-slate-900 mt-1">
            {formatCurrency(gstOverview.totalTaxableValue)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Base net turnover</div>
        </div>

        {/* CGST */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Percent className="w-3.5 h-3.5 text-purple-600" />
            {lang === 'en' ? 'CGST (Central)' : 'केंद्रीय कर (CGST)'}
          </span>
          <div className="text-xl font-bold text-purple-800 mt-1">
            {formatCurrency(gstOverview.totalCgst)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Intra-state central share</div>
        </div>

        {/* SGST */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Percent className="w-3.5 h-3.5 text-purple-600" />
            {lang === 'en' ? 'SGST (State)' : 'राज्य कर (SGST)'}
          </span>
          <div className="text-xl font-bold text-purple-800 mt-1">
            {formatCurrency(gstOverview.totalSgst)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Intra-state state share</div>
        </div>

        {/* IGST */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <Percent className="w-3.5 h-3.5 text-indigo-600" />
            {lang === 'en' ? 'IGST (Inter-state)' : 'एकत्रित कर (IGST)'}
          </span>
          <div className="text-xl font-bold text-indigo-800 mt-1">
            {formatCurrency(gstOverview.totalIgst)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Out-of-state sales</div>
        </div>

        {/* Total Output Tax */}
        <div className="bg-white p-3.5 rounded-xl border shadow-xs">
          <span className="text-xs font-semibold text-slate-500 uppercase flex items-center gap-1">
            <FileText className="w-3.5 h-3.5 text-slate-700" />
            {lang === 'en' ? 'Gross Output Tax' : 'एकूण विक्री कर'}
          </span>
          <div className="text-xl font-bold text-slate-900 mt-1">
            {formatCurrency(gstOverview.totalOutputTax)}
          </div>
          <div className="text-[11px] text-slate-400 mt-0.5">Before credit notes</div>
        </div>

        {/* Net Tax Liability */}
        <div className="bg-gradient-to-r from-blue-50 to-indigo-50 p-3.5 rounded-xl border border-blue-200 shadow-xs">
          <span className="text-xs font-bold text-blue-900 uppercase flex items-center gap-1">
            {lang === 'en' ? 'Net Tax Liability' : 'निव्वळ देय कर'}
          </span>
          <div className="text-xl font-extrabold text-blue-800 mt-1">
            {formatCurrency(gstOverview.netOutputTaxLiability)}
          </div>
          <div className="text-[11px] text-blue-600 mt-0.5">After return adjustments</div>
        </div>
      </div>

      {/* B2B vs B2C Breakdown */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* B2B Invoices */}
        <Card>
          <CardHeader className="pb-2">
            <div className="flex justify-between items-center">
              <CardTitle className="text-base flex items-center gap-2">
                <Building2 className="w-4 h-4 text-blue-600" />
                {lang === 'en' ? 'B2B Supplies (Registered Buyers)' : 'बी२बी विक्री (जीएसटी ग्राहक)'}
              </CardTitle>
              <Badge variant="outline">{gstOverview.b2bInvoiceCount} Invoices</Badge>
            </div>
            <CardDescription className="text-xs">
              Sales made to customers providing valid GSTIN numbers
            </CardDescription>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-2 gap-3 pt-1">
              <div className="p-3 bg-slate-50 rounded-lg">
                <div className="text-xs text-slate-500 font-semibold uppercase">Taxable Value</div>
                <div className="text-lg font-bold text-slate-900 mt-1">
                  {formatCurrency(gstOverview.b2bTaxableValue)}
                </div>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg">
                <div className="text-xs text-slate-500 font-semibold uppercase">Tax Amount</div>
                <div className="text-lg font-bold text-blue-700 mt-1">
                  {formatCurrency(gstOverview.b2bTaxAmount)}
                </div>
              </div>
            </div>
          </CardContent>
        </Card>

        {/* B2C Invoices */}
        <Card>
          <CardHeader className="pb-2">
            <div className="flex justify-between items-center">
              <CardTitle className="text-base flex items-center gap-2">
                <Layers className="w-4 h-4 text-emerald-600" />
                {lang === 'en' ? 'B2C Supplies (Consumer Retail)' : 'बी२सी विक्री (किरकोळ ग्राहक)'}
              </CardTitle>
              <Badge variant="outline">{gstOverview.b2cInvoiceCount} Invoices</Badge>
            </div>
            <CardDescription className="text-xs">
              Retail sales to unregistered walk-in consumers
            </CardDescription>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-2 gap-3 pt-1">
              <div className="p-3 bg-slate-50 rounded-lg">
                <div className="text-xs text-slate-500 font-semibold uppercase">Taxable Value</div>
                <div className="text-lg font-bold text-slate-900 mt-1">
                  {formatCurrency(gstOverview.b2cTaxableValue)}
                </div>
              </div>
              <div className="p-3 bg-slate-50 rounded-lg">
                <div className="text-xs text-slate-500 font-semibold uppercase">Tax Amount</div>
                <div className="text-lg font-bold text-emerald-700 mt-1">
                  {formatCurrency(gstOverview.b2cTaxAmount)}
                </div>
              </div>
            </div>
          </CardContent>
        </Card>
      </div>

      {/* HSN Summary Table */}
      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-lg flex items-center gap-2">
            <FileText className="w-5 h-5 text-blue-600" />
            {lang === 'en' ? 'HSN / SAC Summary (GSTR-1 Table 12)' : 'एचएसएन सारांश (GSTR-1 टेबल १२)'}
          </CardTitle>
          <CardDescription>
            {lang === 'en'
              ? 'Commodity-wise footwear classification, taxable values, and tax bifurcation.'
              : 'वस्तूनुसार एचएसएन कोड आणि कर वर्गीकरण.'}
          </CardDescription>
        </CardHeader>
        <CardContent>
          {hsnList.length === 0 ? (
            <div className="text-center py-8 text-slate-400">
              {lang === 'en' ? 'No HSN records found for this period.' : 'या कालावधीत कोणतीही एचएसएन नोंद आढळली नाही.'}
            </div>
          ) : (
            <div className="border rounded-lg overflow-x-auto">
              <table className="w-full text-sm text-left">
                <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                  <tr>
                    <th className="px-4 py-3 border-b">HSN Code</th>
                    <th className="px-4 py-3 border-b">Description</th>
                    <th className="px-4 py-3 border-b text-center">UQC</th>
                    <th className="px-4 py-3 border-b text-center">Quantity</th>
                    <th className="px-4 py-3 border-b text-right">Taxable Value</th>
                    <th className="px-4 py-3 border-b text-center">Rate</th>
                    <th className="px-4 py-3 border-b text-right">CGST</th>
                    <th className="px-4 py-3 border-b text-right">SGST</th>
                    <th className="px-4 py-3 border-b text-right">IGST</th>
                    <th className="px-4 py-3 border-b text-right font-bold">Total Tax</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {hsnList.map((h, idx) => (
                    <tr key={idx} className="hover:bg-slate-50">
                      <td className="px-4 py-2.5 font-mono font-bold text-slate-900">{h.hsnCode}</td>
                      <td className="px-4 py-2.5 text-slate-700">{h.description || 'Footwear'}</td>
                      <td className="px-4 py-2.5 text-center font-mono text-xs text-slate-500">{h.uqc || 'PRS'}</td>
                      <td className="px-4 py-2.5 text-center font-semibold text-slate-800">{formatIndianNumber(h.totalQuantity)}</td>
                      <td className="px-4 py-2.5 text-right font-medium text-slate-800">{formatCurrency(h.taxableValue)}</td>
                      <td className="px-4 py-2.5 text-center font-mono text-xs">{h.rate}%</td>
                      <td className="px-4 py-2.5 text-right text-purple-700 font-mono text-xs">{formatCurrency(h.cgstAmount)}</td>
                      <td className="px-4 py-2.5 text-right text-purple-700 font-mono text-xs">{formatCurrency(h.sgstAmount)}</td>
                      <td className="px-4 py-2.5 text-right text-indigo-700 font-mono text-xs">{formatCurrency(h.igstAmount)}</td>
                      <td className="px-4 py-2.5 text-right font-bold text-blue-700 bg-blue-50/50">
                        {formatCurrency(h.totalTax)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
