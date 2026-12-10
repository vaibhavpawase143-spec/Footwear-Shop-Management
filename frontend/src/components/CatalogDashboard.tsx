import { useState } from 'react'
import {
  ShoppingBag,
  Tag,
  FolderTree,
  Ruler,
  ScanBarcode,
  Printer
} from 'lucide-react'
import { ProductList } from './ProductList'
import { BrandManagement } from './BrandManagement'
import { CategoryManagement } from './CategoryManagement'
import { FootwearSizeMatrixView } from './FootwearSizeMatrixView'
import { BarcodeScannerSimulator } from './BarcodeScannerSimulator'
import { searchVariantsForTransfer } from '@/api/reports'
import { downloadVariantLabelsPdf, downloadVariantLabelsZpl } from '@/api/purchase'

export function CatalogDashboard() {
  const [activeTab, setActiveTab] = useState<'products' | 'brands' | 'categories' | 'sizes' | 'scanner'>('products')
  const [showLabelPrint, setShowLabelPrint] = useState(false)
  const [labelQuery, setLabelQuery] = useState('')
  const [labelVariants, setLabelVariants] = useState<{ id: number; sku: string; productName: string; sizeValue: string; color: string }[]>([])
  const [selectedLabelVariantId, setSelectedLabelVariantId] = useState<string>('')
  const [labelCopies, setLabelCopies] = useState<number>(3)

  const handleSearchForLabels = async () => {
    if (!labelQuery.trim()) return
    try {
      const res = await searchVariantsForTransfer(labelQuery.trim())
      setLabelVariants(res || [])
      if (res && res.length > 0) setSelectedLabelVariantId(String(res[0].id))
    } catch {
      setLabelVariants([])
    }
  }

  const handlePrintLabels = async () => {
    if (!selectedLabelVariantId) return
    const blob = await downloadVariantLabelsPdf([Number(selectedLabelVariantId)], labelCopies)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `barcode_labels_${selectedLabelVariantId}.pdf`
    a.click()
    URL.revokeObjectURL(url)
  }

  const handlePrintLabelsZpl = async () => {
    if (!selectedLabelVariantId) return
    const blob = await downloadVariantLabelsZpl([Number(selectedLabelVariantId)], labelCopies)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `barcode_labels_${selectedLabelVariantId}.zpl`
    a.click()
    URL.revokeObjectURL(url)
  }

  return (
    <div className="space-y-6">
      {/* Catalog Top Navigation Tabs */}
      <div className="flex flex-wrap items-center gap-1.5 p-1 bg-slate-100 rounded-lg border border-slate-200">
        <button
          onClick={() => setActiveTab('products')}
          className={`flex items-center gap-2 px-3 py-2 rounded-md text-xs font-semibold transition-all ${
            activeTab === 'products'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/50'
          }`}
        >
          <ShoppingBag className="w-4 h-4 text-primary" />
          Footwear Products &amp; Articles
        </button>

        <button
          onClick={() => setActiveTab('brands')}
          className={`flex items-center gap-2 px-3 py-2 rounded-md text-xs font-semibold transition-all ${
            activeTab === 'brands'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/50'
          }`}
        >
          <Tag className="w-4 h-4 text-primary" />
          Brands
        </button>

        <button
          onClick={() => setActiveTab('categories')}
          className={`flex items-center gap-2 px-3 py-2 rounded-md text-xs font-semibold transition-all ${
            activeTab === 'categories'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/50'
          }`}
        >
          <FolderTree className="w-4 h-4 text-primary" />
          Categories
        </button>

        <button
          onClick={() => setActiveTab('sizes')}
          className={`flex items-center gap-2 px-3 py-2 rounded-md text-xs font-semibold transition-all ${
            activeTab === 'sizes'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/50'
          }`}
        >
          <Ruler className="w-4 h-4 text-primary" />
          Size Systems &amp; Matrix
        </button>

        <button
          onClick={() => setActiveTab('scanner')}
          className={`flex items-center gap-2 px-3 py-2 rounded-md text-xs font-semibold transition-all ${
            activeTab === 'scanner'
              ? 'bg-white text-slate-900 shadow-sm'
              : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/50'
          }`}
        >
          <ScanBarcode className="w-4 h-4 text-primary" />
          SKU / Barcode Scanner
        </button>

        <button
          type="button"
          onClick={() => setShowLabelPrint(v => !v)}
          className="ml-auto flex items-center gap-1.5 px-3 py-2 rounded-md text-xs font-semibold bg-indigo-600 text-white hover:bg-indigo-700 cursor-pointer"
        >
          <Printer className="w-3.5 h-3.5" />
          Print Barcode Labels
        </button>
      </div>

      {showLabelPrint && (
        <div className="bg-white border border-indigo-200 rounded-xl p-4 flex flex-wrap items-center gap-3 text-xs">
          <input
            placeholder="Search SKU or product for labels..."
            value={labelQuery}
            onChange={e => setLabelQuery(e.target.value)}
            className="border rounded-md px-3 py-1.5 w-64"
          />
          <button
            type="button"
            onClick={handleSearchForLabels}
            className="px-3 py-1.5 rounded-md border border-slate-300 bg-slate-50 hover:bg-slate-100 font-semibold"
          >
            Find Variant
          </button>
          {labelVariants.length > 0 && (
            <>
              <select
                aria-label="Label Variant"
                value={selectedLabelVariantId}
                onChange={e => setSelectedLabelVariantId(e.target.value)}
                className="border rounded-md px-2.5 py-1.5 bg-white"
              >
                {labelVariants.map(v => (
                  <option key={v.id} value={v.id}>
                    {v.productName} ({v.sku} · Size {v.sizeValue})
                  </option>
                ))}
              </select>
              <input
                type="number"
                min={1}
                max={50}
                value={labelCopies}
                onChange={e => setLabelCopies(Number(e.target.value))}
                className="border rounded-md px-2 py-1.5 w-20"
              />
              <button
                type="button"
                onClick={handlePrintLabels}
                className="px-3 py-1.5 rounded-md bg-emerald-600 text-white font-semibold hover:bg-emerald-700"
              >
                Download Label PDF
              </button>
              <button
                type="button"
                onClick={handlePrintLabelsZpl}
                className="px-3 py-1.5 rounded-md bg-slate-800 text-white font-semibold hover:bg-slate-900"
              >
                Download ZPL Labels
              </button>
            </>
          )}
        </div>
      )}

      {/* Tab Panels */}
      <div>
        {activeTab === 'products' && <ProductList />}
        {activeTab === 'brands' && <BrandManagement />}
        {activeTab === 'categories' && <CategoryManagement />}
        {activeTab === 'sizes' && <FootwearSizeMatrixView />}
        {activeTab === 'scanner' && (
          <div className="max-w-2xl mx-auto py-4">
            <BarcodeScannerSimulator />
          </div>
        )}
      </div>
    </div>
  )
}
