import { useState } from 'react'
import {
  ShoppingBag,
  Tag,
  FolderTree,
  Ruler,
  ScanBarcode
} from 'lucide-react'
import { ProductList } from './ProductList'
import { BrandManagement } from './BrandManagement'
import { CategoryManagement } from './CategoryManagement'
import { FootwearSizeMatrixView } from './FootwearSizeMatrixView'
import { BarcodeScannerSimulator } from './BarcodeScannerSimulator'

export function CatalogDashboard() {
  const [activeTab, setActiveTab] = useState<'products' | 'brands' | 'categories' | 'sizes' | 'scanner'>('products')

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
      </div>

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
