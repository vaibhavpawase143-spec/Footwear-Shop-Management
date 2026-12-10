import { useState, useEffect } from 'react'
import {
  Package,
  Zap,
  TrendingDown,
  Search,
  Filter,
  Layers,
  ArrowRightLeft,
  RotateCcw,
  AlertCircle,
  FileSpreadsheet,
  FileText
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import {
  getProductVelocity,
  getProductSales,
  getCatalogContribution,
  exportContributionExcel,
  exportContributionPdf
} from '@/api/reports'
import type { 
  ProductVelocityDto, 
  ProductSalesDto, 
  BrandCategoryContributionDto, 
  TopSellingArticleDto 
} from '@/types/reports'
import { formatCurrency, formatIndianNumber, downloadReportBlob } from './reportDateUtils'

interface ProductCatalogAnalyticsViewProps {
  startDate?: string
  endDate?: string
  locationId?: number
  lang?: 'en' | 'mr'
}

export function getVelocityBadge(
  classification: string,
  grossUnitsSold: number = 0,
  netUnitsMoved: number = 0
) {
  switch (classification) {
    case 'FAST_MOVING':
      return <Badge className="bg-emerald-600 hover:bg-emerald-700">Fast Moving</Badge>
    case 'MODERATE':
      return <Badge className="bg-blue-600 hover:bg-blue-700">Moderate</Badge>
    case 'SLOW_MOVING':
      return <Badge className="bg-amber-500 hover:bg-amber-600">Slow Moving</Badge>
    case 'DEAD_STOCK':
    default:
      if (grossUnitsSold > 0 && netUnitsMoved <= 0) {
        return <Badge variant="destructive">No Net Movement in Selected Period</Badge>
      }
      if (grossUnitsSold === 0) {
        return <Badge variant="destructive">No Sales in Selected Period</Badge>
      }
      return <Badge variant="outline">{classification}</Badge>
  }
}

export function ProductCatalogAnalyticsView({ startDate, endDate, locationId, lang = 'en' }: ProductCatalogAnalyticsViewProps) {
  const [velocityList, setVelocityList] = useState<ProductVelocityDto[]>([])
  const [topProducts, setTopProducts] = useState<ProductSalesDto[]>([])
  const [contributionData, setContributionData] = useState<BrandCategoryContributionDto | null>(null)
  const [loading, setLoading] = useState<boolean>(true)
  const [error, setError] = useState<string | null>(null)
  const [activeTab, setActiveTab] = useState<'velocity' | 'products' | 'brands' | 'categories'>('velocity')
  const [searchTerm, setSearchTerm] = useState<string>('')
  const [velocityFilter, setVelocityFilter] = useState<string>('ALL')
  const [sortBy, setSortBy] = useState<'revenue' | 'units'>('revenue')
  const [selectedBrandName, setSelectedBrandName] = useState<string | null>(null)

  useEffect(() => {
    loadData()
  }, [startDate, endDate, locationId])

  const loadData = async () => {
    setLoading(true)
    setError(null)
    try {
      const [velData, salesPage] = await Promise.all([
        getProductVelocity(startDate, endDate),
        getProductSales(startDate, endDate, 0, 50, locationId)
      ])
      setVelocityList(velData || [])
      setTopProducts(salesPage?.content || [])
    } catch (err: any) {
      setError(err?.response?.data?.message || 'Failed to load product analytics data')
    }

    try {
      const contribData = await getCatalogContribution(startDate, endDate, locationId)
      setContributionData(contribData || null)
    } catch {
      // Graceful fallback if contribution data is unavailable or not mocked
    } finally {
      setLoading(false)
    }
  }

  const filteredVelocity = velocityList.filter(item => {
    const matchesSearch = 
      item.productName.toLowerCase().includes(searchTerm.toLowerCase()) ||
      item.articleNumber.toLowerCase().includes(searchTerm.toLowerCase()) ||
      (item.sku && item.sku.toLowerCase().includes(searchTerm.toLowerCase())) ||
      (item.brandName && item.brandName.toLowerCase().includes(searchTerm.toLowerCase()))
    
    if (velocityFilter === 'ALL') return matchesSearch
    return matchesSearch && item.velocityClassification === velocityFilter
  })

  const filteredProducts = topProducts.filter(item => {
    return (
      item.productName.toLowerCase().includes(searchTerm.toLowerCase()) ||
      item.articleNumber.toLowerCase().includes(searchTerm.toLowerCase()) ||
      (item.brandName && item.brandName.toLowerCase().includes(searchTerm.toLowerCase())) ||
      (item.categoryName && item.categoryName.toLowerCase().includes(searchTerm.toLowerCase()))
    )
  })

  // Filtered & sorted brands
  const brandsList = (contributionData?.brands || []).filter(b => {
    return b.brandName.toLowerCase().includes(searchTerm.toLowerCase())
  }).sort((a, b) => {
    if (sortBy === 'revenue') {
      return b.netItemSalesAmount - a.netItemSalesAmount
    }
    return b.unitsSold - a.unitsSold
  })

  // Filtered & sorted categories
  const categoriesList = (contributionData?.categories || []).filter(c => {
    return c.categoryName.toLowerCase().includes(searchTerm.toLowerCase())
  }).sort((a, b) => {
    if (sortBy === 'revenue') {
      return b.netItemSalesAmount - a.netItemSalesAmount
    }
    return b.unitsSold - a.unitsSold
  })

  const selectedBrandArticles: TopSellingArticleDto[] = selectedBrandName
    ? (contributionData?.brands || []).find(b => b.brandName === selectedBrandName)?.topArticles || []
    : []

  const fastCount = velocityList.filter(v => v.velocityClassification === 'FAST_MOVING').length
  const modCount = velocityList.filter(v => v.velocityClassification === 'MODERATE').length
  const slowCount = velocityList.filter(v => v.velocityClassification === 'SLOW_MOVING').length
  const deadCount = velocityList.filter(v => v.velocityClassification === 'DEAD_STOCK').length

  if (loading) {
    return (
      <Card>
        <CardContent className="p-12 text-center text-slate-500">
          <div className="inline-block animate-spin w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full mb-2"></div>
          <div>{lang === 'en' ? 'Loading product velocity and catalog analytics...' : 'उत्पादन गती लोड होत आहे...'}</div>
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

  const handleExportContribution = async (format: 'excel' | 'pdf') => {
    try {
      const blob = format === 'excel'
        ? await exportContributionExcel(startDate, endDate)
        : await exportContributionPdf(startDate, endDate)
      downloadReportBlob(blob, `brand_category_contribution.${format === 'excel' ? 'xlsx' : 'pdf'}`)
    } catch (err: any) {
      setError(err?.response?.data?.message || `Failed to export ${format.toUpperCase()}`)
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex justify-end gap-2">
        <Button size="sm" variant="outline" onClick={() => handleExportContribution('excel')} className="gap-1.5">
          <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-600" />
          {lang === 'en' ? 'Export Contribution Excel' : 'ब्रँड/श्रेणी एक्सेल'}
        </Button>
        <Button size="sm" variant="outline" onClick={() => handleExportContribution('pdf')} className="gap-1.5">
          <FileText className="w-3.5 h-3.5 text-rose-600" />
          {lang === 'en' ? 'Export Contribution PDF' : 'ब्रँड/श्रेणी पीडीएफ'}
        </Button>
      </div>
      {/* Velocity Summary Pills */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
        <div className="bg-white p-3.5 rounded-xl border shadow-xs border-emerald-100 bg-emerald-50/20">
          <div className="flex justify-between items-center">
            <span className="text-xs font-semibold text-emerald-800 uppercase flex items-center gap-1">
              <Zap className="w-3.5 h-3.5 text-emerald-600" />
              {lang === 'en' ? 'Fast Moving' : 'जलद खपणारा माल'}
            </span>
            <Badge className="bg-emerald-600">{fastCount}</Badge>
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{fastCount} Variants</div>
          <div className="text-[11px] text-slate-500 mt-0.5">High sales velocity in period</div>
        </div>

        <div className="bg-white p-3.5 rounded-xl border shadow-xs border-blue-100 bg-blue-50/20">
          <div className="flex justify-between items-center">
            <span className="text-xs font-semibold text-blue-800 uppercase flex items-center gap-1">
              <Layers className="w-3.5 h-3.5 text-blue-600" />
              {lang === 'en' ? 'Moderate Movement' : 'मध्यम गती'}
            </span>
            <Badge className="bg-blue-600">{modCount}</Badge>
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{modCount} Variants</div>
          <div className="text-[11px] text-slate-500 mt-0.5">Steady daily turnover</div>
        </div>

        <div className="bg-white p-3.5 rounded-xl border shadow-xs border-amber-100 bg-amber-50/20">
          <div className="flex justify-between items-center">
            <span className="text-xs font-semibold text-amber-800 uppercase flex items-center gap-1">
              <TrendingDown className="w-3.5 h-3.5 text-amber-600" />
              {lang === 'en' ? 'Slow Moving' : 'मंद गती साठा'}
            </span>
            <Badge className="bg-amber-500">{slowCount}</Badge>
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{slowCount} Variants</div>
          <div className="text-[11px] text-slate-500 mt-0.5">Low turnover; review discounts</div>
        </div>

        <div className="bg-white p-3.5 rounded-xl border shadow-xs border-rose-100 bg-rose-50/20">
          <div className="flex justify-between items-center">
            <span className="text-xs font-semibold text-rose-800 uppercase flex items-center gap-1">
              <AlertCircle className="w-3.5 h-3.5 text-rose-600" />
              {lang === 'en' ? 'No Sales in Period' : 'कालावधीत विक्री नाही'}
            </span>
            <Badge variant="destructive">{deadCount}</Badge>
          </div>
          <div className="text-2xl font-bold text-slate-900 mt-2">{deadCount} Variants</div>
          <div className="text-[11px] text-slate-500 mt-0.5">Zero sales in selected window</div>
        </div>
      </div>

      {/* Main Tabs and Filter Header */}
      <Card>
        <CardHeader className="pb-3">
          <div className="flex flex-col md:flex-row justify-between md:items-center gap-3">
            <div>
              <CardTitle className="text-lg flex items-center gap-2">
                <Package className="w-5 h-5 text-blue-600" />
                {lang === 'en' ? 'Product & Catalog Analytics' : 'उत्पादन आणि कॅटलॉग विश्लेषण'}
              </CardTitle>
              <CardDescription>
                {lang === 'en'
                  ? 'Real-time sales velocity, top articles, and brand/category revenue contributions.'
                  : 'उत्पादन विक्री गती, सर्वाधिक विकणारी आर्टिकल्स आणि ब्रँड/श्रेणीनुसार महसूल योगदान.'}
              </CardDescription>
            </div>
            <div className="flex items-center gap-2">
              <div className="flex bg-slate-100 p-1 rounded-lg">
                <button
                  type="button"
                  onClick={() => setActiveTab('velocity')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    activeTab === 'velocity' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {lang === 'en' ? 'Sales Velocity' : 'विक्री वेग (जलद/मंद)'}
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab('products')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    activeTab === 'products' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {lang === 'en' ? 'Top Selling Articles' : 'सर्वाधिक विक्री आर्टिकल'}
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab('brands')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    activeTab === 'brands' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {lang === 'en' ? 'Brand Contribution' : 'ब्रँड योगदान'}
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab('categories')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    activeTab === 'categories' ? 'bg-white shadow-xs text-blue-700' : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {lang === 'en' ? 'Category Contribution' : 'श्रेणी योगदान'}
                </button>
              </div>
            </div>
          </div>

          {/* Search & Filter Toolbar */}
          <div className="flex flex-wrap items-center gap-3 pt-3">
            <div className="relative flex-1 min-w-[200px]">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
              <input
                type="text"
                placeholder={lang === 'en' ? 'Search by product name, article, brand, SKU...' : 'नाव किंवा आर्टिकल शोधा...'}
                value={searchTerm}
                onChange={e => setSearchTerm(e.target.value)}
                className="w-full pl-9 pr-3 py-1.5 text-xs border rounded-lg bg-white"
              />
            </div>

            {activeTab === 'velocity' && (
              <div className="flex items-center gap-1.5">
                <Filter className="w-3.5 h-3.5 text-slate-400" />
                <select
                  value={velocityFilter}
                  onChange={e => setVelocityFilter(e.target.value)}
                  className="px-2.5 py-1.5 text-xs border rounded-lg bg-white text-slate-700"
                >
                  <option value="ALL">All Classifications</option>
                  <option value="FAST_MOVING">Fast Moving Only</option>
                  <option value="MODERATE">Moderate Only</option>
                  <option value="SLOW_MOVING">Slow Moving Only</option>
                  <option value="DEAD_STOCK">No Sales in Period Only</option>
                </select>
              </div>
            )}

            {(activeTab === 'brands' || activeTab === 'categories') && (
              <div className="flex items-center gap-1.5">
                <span className="text-xs text-slate-500 font-medium">{lang === 'en' ? 'Sort by:' : 'क्रमवारी:'}</span>
                <select
                  value={sortBy}
                  onChange={e => setSortBy(e.target.value as 'revenue' | 'units')}
                  className="px-2.5 py-1.5 text-xs border rounded-lg bg-white text-slate-700"
                >
                  <option value="revenue">{lang === 'en' ? 'Revenue (Net Sales)' : 'महसूल (निव्वळ विक्री)'}</option>
                  <option value="units">{lang === 'en' ? 'Units Sold' : 'विक्री युनिट्स'}</option>
                </select>
              </div>
            )}
          </div>
        </CardHeader>

        <CardContent>
          {activeTab === 'velocity' && (
            <div className="space-y-4">
              {filteredVelocity.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  {lang === 'en' ? 'No product velocity records matching the current criteria.' : 'कोणतीही नोंद आढळली नाही.'}
                </div>
              ) : (
                <div className="border rounded-lg overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                      <tr>
                        <th className="px-4 py-3 border-b">Article & Name</th>
                        <th className="px-4 py-3 border-b">Brand</th>
                        <th className="px-4 py-3 border-b text-center">Size / Color</th>
                        <th className="px-4 py-3 border-b text-center">Classification</th>
                        <th className="px-4 py-3 border-b text-center">Gross Sold</th>
                        <th className="px-4 py-3 border-b text-center">Returned</th>
                        <th className="px-4 py-3 border-b text-center">Exchanged</th>
                        <th className="px-4 py-3 border-b text-center font-bold">Net Moved</th>
                        <th className="px-4 py-3 border-b text-center">Current Stock</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {filteredVelocity.map(item => (
                        <tr key={item.variantId} className="hover:bg-slate-50">
                          <td className="px-4 py-2.5">
                            <div className="font-semibold text-slate-900">{item.productName}</div>
                            <div className="text-xs text-slate-500 font-mono">
                              Art: {item.articleNumber} {item.sku && `• SKU: ${item.sku}`}
                            </div>
                          </td>
                          <td className="px-4 py-2.5 text-slate-700">{item.brandName || '-'}</td>
                          <td className="px-4 py-2.5 text-center">
                            <span className="font-mono bg-slate-100 px-1.5 py-0.5 rounded text-xs">
                              {item.sizeValue || '-'}
                            </span>
                            {item.color && (
                              <span className="text-xs text-slate-500 ml-1">({item.color})</span>
                            )}
                          </td>
                          <td className="px-4 py-2.5 text-center">
                            {getVelocityBadge(item.velocityClassification, item.grossUnitsSold, item.netUnitsMoved)}
                          </td>
                          <td className="px-4 py-2.5 text-center text-slate-800">
                            {formatIndianNumber(item.grossUnitsSold)}
                          </td>
                          <td className="px-4 py-2.5 text-center text-rose-600">
                            {item.unitsReturned > 0 ? (
                              <span className="flex items-center justify-center gap-0.5">
                                <RotateCcw className="w-3 h-3" />
                                {item.unitsReturned}
                              </span>
                            ) : '-'}
                          </td>
                          <td className="px-4 py-2.5 text-center text-teal-600">
                            {item.unitsExchangedIn > 0 ? (
                              <span className="flex items-center justify-center gap-0.5">
                                <ArrowRightLeft className="w-3 h-3" />
                                {item.unitsExchangedIn}
                              </span>
                            ) : '-'}
                          </td>
                          <td className="px-4 py-2.5 text-center font-bold text-blue-700 bg-blue-50/50">
                            {formatIndianNumber(item.netUnitsMoved)}
                          </td>
                          <td className="px-4 py-2.5 text-center">
                            <span className={`font-semibold ${item.currentStockQuantity <= 2 ? 'text-rose-600' : 'text-slate-800'}`}>
                              {formatIndianNumber(item.currentStockQuantity)}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {activeTab === 'products' && (
            <div className="space-y-4">
              {filteredProducts.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  {lang === 'en' ? 'No product sales recorded in this period.' : 'कोणतीही उत्पादन विक्री नोंद आढळली नाही.'}
                </div>
              ) : (
                <div className="border rounded-lg overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                      <tr>
                        <th className="px-4 py-3 border-b">Article Number</th>
                        <th className="px-4 py-3 border-b">Product Name</th>
                        <th className="px-4 py-3 border-b">Brand</th>
                        <th className="px-4 py-3 border-b">Category</th>
                        <th className="px-4 py-3 border-b text-center">Units Sold</th>
                        <th className="px-4 py-3 border-b text-right">Gross Sales (₹)</th>
                        <th className="px-4 py-3 border-b text-center">Invoice Count</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {filteredProducts.map(p => (
                        <tr key={p.productId} className="hover:bg-slate-50">
                          <td className="px-4 py-2.5 font-mono font-semibold text-slate-900">{p.articleNumber}</td>
                          <td className="px-4 py-2.5 font-medium text-slate-800">{p.productName}</td>
                          <td className="px-4 py-2.5 text-slate-700">{p.brandName || '-'}</td>
                          <td className="px-4 py-2.5 text-slate-700">{p.categoryName || '-'}</td>
                          <td className="px-4 py-2.5 text-center font-bold text-blue-700">{formatIndianNumber(p.unitsSold)}</td>
                          <td className="px-4 py-2.5 text-right font-semibold text-slate-900">{formatCurrency(p.grossSalesAmount)}</td>
                          <td className="px-4 py-2.5 text-center text-slate-600">{p.invoiceCount}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {/* BRAND CONTRIBUTION TAB */}
          {activeTab === 'brands' && (
            <div className="space-y-6">
              {/* Financial Semantics Disclosure */}
              <div className="bg-blue-50 border border-blue-200 rounded-lg p-3 text-xs text-blue-800 flex items-center justify-between">
                <span>
                  <strong>{lang === 'en' ? 'Contribution Basis:' : 'योगदान आधार:'}</strong>{' '}
                  {lang === 'en'
                    ? 'Direct POS Sales Contribution (gross minus line discounts). Return Activity reflects refunds & returned units. Exchange Replacements reflect outgoing replacement merchandise value. Schema requires non-null brand & category; "Unbranded/General" serve as defensive database guards.'
                    : 'थेट POS विक्री योगदान (सूट वजा करून), परतावा तपशील आणि एक्सचेंज बदललेले साहित्य. डेटाबेसमध्ये ब्रँड व श्रेणी अनिवार्य आहे.'}
                </span>
                <Badge variant="outline" className="bg-white text-blue-700 border-blue-300">
                  {contributionData?.revenueShareStatus === 'AVAILABLE' ? '100% Attributed' : 'No Sales'}
                </Badge>
              </div>

              {/* Brands Table */}
              {brandsList.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  {lang === 'en' ? 'No brand sales recorded in this period.' : 'कोणतीही ब्रँड विक्री नोंद आढळली नाही.'}
                </div>
              ) : (
                <div className="border rounded-lg overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                      <tr>
                        <th className="px-4 py-3 border-b text-center">Rank</th>
                        <th className="px-4 py-3 border-b">Brand</th>
                        <th className="px-4 py-3 border-b text-right">Net Sales (₹)</th>
                        <th className="px-4 py-3 border-b text-center">Revenue Share</th>
                        <th className="px-4 py-3 border-b text-center">Units Sold</th>
                        <th className="px-4 py-3 border-b text-center">Unit Share</th>
                        <th className="px-4 py-3 border-b text-center">Invoices</th>
                        <th className="px-4 py-3 border-b text-center">Returns</th>
                        <th className="px-4 py-3 border-b text-center">Replacements</th>
                        <th className="px-4 py-3 border-b text-center">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {brandsList.map((brand, idx) => (
                        <tr key={brand.brandName} className={`hover:bg-slate-50 ${selectedBrandName === brand.brandName ? 'bg-blue-50/40' : ''}`}>
                          <td className="px-4 py-3 text-center font-bold text-slate-500">#{idx + 1}</td>
                          <td className="px-4 py-3">
                            <span className="font-semibold text-slate-900">{brand.brandName}</span>
                            {brand.brandId === null && (
                              <span className="ml-2 text-[10px] bg-slate-100 text-slate-600 px-1.5 py-0.5 rounded">Fallback</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-right font-bold text-slate-900">
                            {formatCurrency(brand.netItemSalesAmount)}
                          </td>
                          <td className="px-4 py-3 text-center">
                            {brand.revenueSharePercentage != null ? (
                              <div className="inline-flex flex-col items-center">
                                <span className="font-semibold text-blue-700">{brand.revenueSharePercentage}%</span>
                                <div className="w-16 bg-slate-200 h-1.5 rounded-full overflow-hidden mt-1">
                                  <div
                                    className="bg-blue-600 h-full rounded-full"
                                    style={{ width: `${Math.min(brand.revenueSharePercentage, 100)}%` }}
                                  />
                                </div>
                              </div>
                            ) : (
                              <span className="text-slate-400">N/A</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center font-semibold text-slate-800">
                            {formatIndianNumber(brand.unitsSold)}
                          </td>
                          <td className="px-4 py-3 text-center">
                            {brand.unitSharePercentage != null ? (
                              <div className="inline-flex flex-col items-center">
                                <span className="font-semibold text-emerald-700">{brand.unitSharePercentage}%</span>
                                <div className="w-16 bg-slate-200 h-1.5 rounded-full overflow-hidden mt-1">
                                  <div
                                    className="bg-emerald-600 h-full rounded-full"
                                    style={{ width: `${Math.min(brand.unitSharePercentage, 100)}%` }}
                                  />
                                </div>
                              </div>
                            ) : (
                              <span className="text-slate-400">N/A</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center text-slate-600">{brand.invoiceCount}</td>
                          <td className="px-4 py-3 text-center text-rose-600 font-medium">
                            {brand.returnedUnits > 0 ? (
                              <span>{brand.returnedUnits} pairs ({formatCurrency(brand.returnedRefundAmount)})</span>
                            ) : (
                              <span className="text-slate-400">0</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center text-teal-700 font-medium">
                            {(brand.replacementUnits || 0) > 0 ? (
                              <span>{brand.replacementUnits} pairs ({formatCurrency(brand.replacementValue || 0)})</span>
                            ) : (
                              <span className="text-slate-400">0</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center">
                            <button
                              type="button"
                              onClick={() => setSelectedBrandName(selectedBrandName === brand.brandName ? null : brand.brandName)}
                              className={`text-xs px-2.5 py-1 rounded font-medium transition-colors ${
                                selectedBrandName === brand.brandName
                                  ? 'bg-blue-600 text-white'
                                  : 'bg-slate-100 hover:bg-slate-200 text-slate-700'
                              }`}
                            >
                              {selectedBrandName === brand.brandName ? 'Hide Articles' : 'Top Articles'}
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              {/* Selected Brand Articles Drilldown */}
              {selectedBrandName && (
                <Card className="border-blue-200 bg-blue-50/20">
                  <CardHeader className="pb-2">
                    <CardTitle className="text-sm font-semibold flex items-center justify-between text-blue-900">
                      <span>Top Articles for Brand: <span className="underline">{selectedBrandName}</span></span>
                      <button
                        type="button"
                        onClick={() => setSelectedBrandName(null)}
                        className="text-xs text-blue-600 hover:text-blue-800 font-normal"
                      >
                        Close
                      </button>
                    </CardTitle>
                  </CardHeader>
                  <CardContent>
                    {selectedBrandArticles.length === 0 ? (
                      <div className="text-center py-4 text-slate-500 text-xs">No article breakdown found for this brand.</div>
                    ) : (
                      <div className="border rounded bg-white overflow-x-auto">
                        <table className="w-full text-xs text-left">
                          <thead className="bg-slate-100 text-slate-700 font-semibold uppercase">
                            <tr>
                              <th className="px-3 py-2 border-b">Article</th>
                              <th className="px-3 py-2 border-b">Product Name</th>
                              <th className="px-3 py-2 border-b">Category</th>
                              <th className="px-3 py-2 border-b text-center">Units Sold</th>
                              <th className="px-3 py-2 border-b text-right">Net Sales (₹)</th>
                              <th className="px-3 py-2 border-b text-center">Invoices</th>
                              <th className="px-3 py-2 border-b text-center">Returned</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-slate-100">
                            {selectedBrandArticles.map(art => (
                              <tr key={art.articleNumber} className="hover:bg-slate-50">
                                <td className="px-3 py-2 font-mono font-semibold">{art.articleNumber}</td>
                                <td className="px-3 py-2 font-medium">{art.productName}</td>
                                <td className="px-3 py-2 text-slate-600">{art.categoryName || 'General'}</td>
                                <td className="px-3 py-2 text-center font-bold text-blue-700">{art.unitsSold}</td>
                                <td className="px-3 py-2 text-right font-semibold">{formatCurrency(art.netItemSalesAmount)}</td>
                                <td className="px-3 py-2 text-center text-slate-600">{art.invoiceCount}</td>
                                <td className="px-3 py-2 text-center text-rose-600">{art.returnedUnits}</td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </CardContent>
                </Card>
              )}
            </div>
          )}

          {/* CATEGORY CONTRIBUTION TAB */}
          {activeTab === 'categories' && (
            <div className="space-y-6">
              {/* Financial Semantics Disclosure */}
              <div className="bg-blue-50 border border-blue-200 rounded-lg p-3 text-xs text-blue-800 flex items-center justify-between">
                <span>
                  <strong>{lang === 'en' ? 'Contribution Basis:' : 'योगदान आधार:'}</strong>{' '}
                  {lang === 'en'
                    ? 'Direct POS Sales Contribution (gross minus line discounts), return activity, and exchange replacement merchandise issued. Revenue/unit shares are computed against storewide eligible sales.'
                    : 'श्रेणी थेट POS विक्री योगदान (सूट वजा करून), परतावा तपशील आणि एक्सचेंज बदललेले साहित्य.'}
                </span>
                <Badge variant="outline" className="bg-white text-blue-700 border-blue-300">
                  {contributionData?.revenueShareStatus === 'AVAILABLE' ? '100% Attributed' : 'No Sales'}
                </Badge>
              </div>

              {/* Categories Table */}
              {categoriesList.length === 0 ? (
                <div className="text-center py-8 text-slate-400">
                  {lang === 'en' ? 'No category sales recorded in this period.' : 'कोणतीही श्रेणी विक्री नोंद आढळली नाही.'}
                </div>
              ) : (
                <div className="border rounded-lg overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="bg-slate-100 text-slate-700 text-xs uppercase font-semibold">
                      <tr>
                        <th className="px-4 py-3 border-b text-center">Rank</th>
                        <th className="px-4 py-3 border-b">Category</th>
                        <th className="px-4 py-3 border-b text-right">Net Sales (₹)</th>
                        <th className="px-4 py-3 border-b text-center">Revenue Share</th>
                        <th className="px-4 py-3 border-b text-center">Units Sold</th>
                        <th className="px-4 py-3 border-b text-center">Unit Share</th>
                        <th className="px-4 py-3 border-b text-center">Invoices</th>
                        <th className="px-4 py-3 border-b text-center">Returns</th>
                        <th className="px-4 py-3 border-b text-center">Replacements</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {categoriesList.map((cat, idx) => (
                        <tr key={cat.categoryName} className="hover:bg-slate-50">
                          <td className="px-4 py-3 text-center font-bold text-slate-500">#{idx + 1}</td>
                          <td className="px-4 py-3">
                            <span className="font-semibold text-slate-900">{cat.categoryName}</span>
                            {cat.categoryId === null && (
                              <span className="ml-2 text-[10px] bg-slate-100 text-slate-600 px-1.5 py-0.5 rounded">Fallback</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-right font-bold text-slate-900">
                            {formatCurrency(cat.netItemSalesAmount)}
                          </td>
                          <td className="px-4 py-3 text-center">
                            {cat.revenueSharePercentage != null ? (
                              <div className="inline-flex flex-col items-center">
                                <span className="font-semibold text-blue-700">{cat.revenueSharePercentage}%</span>
                                <div className="w-16 bg-slate-200 h-1.5 rounded-full overflow-hidden mt-1">
                                  <div
                                    className="bg-blue-600 h-full rounded-full"
                                    style={{ width: `${Math.min(cat.revenueSharePercentage, 100)}%` }}
                                  />
                                </div>
                              </div>
                            ) : (
                              <span className="text-slate-400">N/A</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center font-semibold text-slate-800">
                            {formatIndianNumber(cat.unitsSold)}
                          </td>
                          <td className="px-4 py-3 text-center">
                            {cat.unitSharePercentage != null ? (
                              <div className="inline-flex flex-col items-center">
                                <span className="font-semibold text-emerald-700">{cat.unitSharePercentage}%</span>
                                <div className="w-16 bg-slate-200 h-1.5 rounded-full overflow-hidden mt-1">
                                  <div
                                    className="bg-emerald-600 h-full rounded-full"
                                    style={{ width: `${Math.min(cat.unitSharePercentage, 100)}%` }}
                                  />
                                </div>
                              </div>
                            ) : (
                              <span className="text-slate-400">N/A</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center text-slate-600">{cat.invoiceCount}</td>
                          <td className="px-4 py-3 text-center text-rose-600 font-medium">
                            {cat.returnedUnits > 0 ? (
                              <span>{cat.returnedUnits} pairs ({formatCurrency(cat.returnedRefundAmount)})</span>
                            ) : (
                              <span className="text-slate-400">0</span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-center text-indigo-600 font-medium">
                            {(cat.replacementUnits || 0) > 0 ? (
                              <span>{cat.replacementUnits} pairs ({formatCurrency(cat.replacementValue || 0)})</span>
                            ) : (
                              <span className="text-slate-400">0</span>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  )
}
