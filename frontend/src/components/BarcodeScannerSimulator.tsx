import { useState } from 'react'
import { ScanBarcode, Search, AlertCircle, CheckCircle2 } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { lookupVariant } from '@/api/catalog'
import type { ProductVariantDto } from '@/types/catalog'

export function BarcodeScannerSimulator() {
  const [query, setQuery] = useState<string>('')
  const [lookupType, setLookupType] = useState<'barcode' | 'sku'>('barcode')
  const [loading, setLoading] = useState<boolean>(false)
  const [result, setResult] = useState<ProductVariantDto | null>(null)
  const [error, setError] = useState<string | null>(null)

  const handleLookup = async (e?: React.FormEvent) => {
    if (e) e.preventDefault()
    if (!query.trim()) {
      setError('Please provide a barcode or SKU to lookup')
      return
    }

    setLoading(true)
    setError(null)
    setResult(null)

    try {
      const data =
        lookupType === 'barcode'
          ? await lookupVariant({ barcode: query.trim() })
          : await lookupVariant({ sku: query.trim() })
      setResult(data)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'No matching product variant found')
    } finally {
      setLoading(false)
    }
  }

  return (
    <Card className="border-slate-200 shadow-sm">
      <CardHeader className="pb-3">
        <div className="flex items-center gap-2">
          <ScanBarcode className="w-5 h-5 text-primary" />
          <div>
            <CardTitle className="text-base">SKU &amp; Barcode Scanner Simulator</CardTitle>
            <CardDescription className="text-xs">
              Simulate POS scanner or manual barcode/SKU verification to lookup footwear variants instantly
            </CardDescription>
          </div>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        <form onSubmit={handleLookup} className="flex flex-col sm:flex-row gap-2">
          <div className="flex rounded-md border bg-white overflow-hidden">
            <button
              type="button"
              onClick={() => setLookupType('barcode')}
              className={`px-3 py-1.5 text-xs font-semibold ${
                lookupType === 'barcode' ? 'bg-primary text-white' : 'text-slate-600 hover:bg-slate-50'
              }`}
            >
              Barcode
            </button>
            <button
              type="button"
              onClick={() => setLookupType('sku')}
              className={`px-3 py-1.5 text-xs font-semibold border-l ${
                lookupType === 'sku' ? 'bg-primary text-white' : 'text-slate-600 hover:bg-slate-50'
              }`}
            >
              SKU
            </button>
          </div>

          <div className="relative flex-1">
            <input
              type="text"
              placeholder={lookupType === 'barcode' ? 'Scan or enter Barcode (e.g. 890123...)' : 'Enter SKU (e.g. NK-AM90-BLK-42)'}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              className="w-full px-3 py-2 text-sm border rounded-md font-mono outline-none focus:ring-2 focus:ring-primary"
            />
          </div>

          <Button type="submit" disabled={loading} className="flex items-center gap-1.5">
            <Search className="w-4 h-4" /> {loading ? 'Looking up...' : 'Lookup'}
          </Button>
        </form>

        {error && (
          <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-md text-xs flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {result && (
          <div className="p-4 bg-emerald-50/50 border border-emerald-200 rounded-lg">
            <div className="flex items-start justify-between">
              <div>
                <div className="flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                  <span className="font-bold text-slate-900 text-sm">{result.productName}</span>
                  <Badge variant="outline" className="font-mono text-xs">
                    {result.articleNumber}
                  </Badge>
                  {result.brandName && (
                    <Badge variant="secondary" className="text-xs">
                      {result.brandName}
                    </Badge>
                  )}
                </div>
                <div className="mt-2 grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs">
                  <div>
                    <span className="text-slate-400">Size:</span>{' '}
                    <span className="font-bold text-slate-800">
                      {result.sizeSystemCode} {result.sizeValue}
                    </span>
                  </div>
                  <div>
                    <span className="text-slate-400">Color:</span>{' '}
                    <span className="font-semibold text-slate-800">{result.color}</span>
                  </div>
                  <div>
                    <span className="text-slate-400">SKU:</span>{' '}
                    <span className="font-mono font-bold text-slate-900">{result.sku}</span>
                  </div>
                  <div>
                    <span className="text-slate-400">Barcode:</span>{' '}
                    <span className="font-mono text-slate-600">{result.barcode || 'None'}</span>
                  </div>
                </div>
              </div>

              <div className="text-right">
                <div className="text-xs text-slate-400">Selling Price</div>
                <div className="text-lg font-black text-emerald-600">
                  ${result.sellingPrice.toFixed(2)}
                </div>
                <div className="text-xs text-slate-400 line-through">
                  MRP ${result.mrp.toFixed(2)}
                </div>
              </div>
            </div>
          </div>
        )}
      </CardContent>
    </Card>
  )
}
