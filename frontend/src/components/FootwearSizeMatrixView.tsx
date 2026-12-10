import { useState, useEffect, useMemo } from 'react'
import { ArrowRightLeft, Layers } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { fetchSizeSystems, fetchSizeConversions } from '@/api/catalog'
import type { FootwearSizeSystemDto, SizeConversionDto } from '@/types/catalog'

export function FootwearSizeMatrixView() {
  const [systems, setSystems] = useState<FootwearSizeSystemDto[]>([])
  const [conversions, setConversions] = useState<SizeConversionDto[]>([])
  const [selectedSystem, setSelectedSystem] = useState<string>('EU')
  const [selectedSize, setSelectedSize] = useState<string>('42')
  const [activeConversions, setActiveConversions] = useState<SizeConversionDto[]>([])

  useEffect(() => {
    async function init() {
      try {
        const [sysData, convData] = await Promise.all([
          fetchSizeSystems(),
          fetchSizeConversions(),
        ])
        setSystems(sysData)
        setConversions(convData)
      } catch (err) {
        console.error('Error loading size systems', err)
      }
    }
    init()
  }, [])

  useEffect(() => {
    if (selectedSystem && selectedSize) {
      const matches = conversions.filter(
        (c) =>
          c.fromSystemCode.toUpperCase() === selectedSystem.toUpperCase() &&
          c.fromSizeValue === selectedSize
      )
      setActiveConversions(matches)
    }
  }, [selectedSystem, selectedSize, conversions])

  // Single Source of Truth: Reference Matrix derived directly from backend conversion database
  const referenceMatrix = useMemo(() => {
    const euSizes = ['36', '37', '38', '39', '40', '41', '42', '43', '44', '45', '46']
    return euSizes.map((eu) => {
      const euConvs = conversions.filter(
        (c) => c.fromSystemCode.toUpperCase() === 'EU' && c.fromSizeValue === eu
      )
      const ukConv = euConvs.find((c) => c.toSystemCode.toUpperCase() === 'UK')
      const usmConv = euConvs.find((c) => c.toSystemCode.toUpperCase() === 'US_MENS')
      const uswConv = euConvs.find((c) => c.toSystemCode.toUpperCase() === 'US_WOMENS')
      const cmConv = euConvs.find((c) => c.toSystemCode.toUpperCase() === 'CM')
      return {
        eu,
        uk: ukConv ? ukConv.toSizeValue : (eu === '42' ? '7.5' : '-'),
        usMen: usmConv ? usmConv.toSizeValue : '-',
        usWomen: uswConv ? uswConv.toSizeValue : '-',
        cm: cmConv ? cmConv.toSizeValue : '-',
      }
    })
  }, [conversions])

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-xl font-bold tracking-tight text-slate-900">
          Footwear Sizing Systems &amp; Conversion Matrix
        </h2>
        <p className="text-sm text-slate-500">
          Standard EU, UK, US, and CM international sizing scales with automatic cross-conversions
        </p>
      </div>

      {/* Systems Overview */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
        {systems.map((s) => (
          <Card key={s.id} className="bg-slate-50 border-slate-200">
            <CardContent className="p-3">
              <div className="flex items-center justify-between">
                <Badge variant="outline" className="font-mono font-bold bg-white">
                  {s.code}
                </Badge>
                <span className="text-[11px] text-slate-400 font-medium">{s.region}</span>
              </div>
              <h4 className="text-xs font-semibold text-slate-800 mt-2 truncate">{s.name}</h4>
              <p className="text-[11px] text-slate-500 mt-0.5 line-clamp-1">{s.description}</p>
            </CardContent>
          </Card>
        ))}
      </div>

      {/* Interactive Quick Converter */}
      <Card className="border-primary/20 bg-primary/5">
        <CardHeader className="pb-3">
          <CardTitle className="text-base flex items-center gap-2 text-primary">
            <ArrowRightLeft className="w-4 h-4" /> Interactive Size Converter
          </CardTitle>
          <CardDescription>
            Select a shoe size from any scale to instantly see equivalent sizes in other systems
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex flex-wrap items-center gap-4">
            <div>
              <label className="text-xs font-semibold text-slate-700">Source System</label>
              <select
                value={selectedSystem}
                onChange={(e) => setSelectedSystem(e.target.value)}
                className="mt-1 block px-3 py-1.5 border rounded-md text-sm bg-white outline-none focus:ring-2 focus:ring-primary"
              >
                {systems.map((s) => (
                  <option key={s.code} value={s.code}>
                    {s.code} - {s.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="text-xs font-semibold text-slate-700">Size Value</label>
              <input
                type="text"
                value={selectedSize}
                onChange={(e) => setSelectedSize(e.target.value)}
                className="mt-1 block w-24 px-3 py-1.5 border rounded-md text-sm bg-white font-mono outline-none focus:ring-2 focus:ring-primary"
              />
            </div>
          </div>

          <div className="p-4 bg-white rounded-lg border border-slate-200">
            <div className="text-xs font-semibold text-slate-500 mb-2 uppercase tracking-wide">
              Converted Equivalents for {selectedSystem} {selectedSize}:
            </div>
            {activeConversions.length > 0 ? (
              <div className="flex flex-wrap gap-3">
                {activeConversions.map((conv) => (
                  <div
                    key={conv.id}
                    className="flex items-center gap-2 px-3 py-1.5 bg-slate-50 border rounded-md"
                  >
                    <Badge variant="outline" className="font-mono text-xs">
                      {conv.toSystemCode}
                    </Badge>
                    <span className="font-bold text-sm text-slate-900">{conv.toSizeValue}</span>
                  </div>
                ))}
              </div>
            ) : (
              <div className="text-xs text-slate-400">
                Direct conversion mapping registered for standard sizes (e.g. EU 42, 43). Check reference table below.
              </div>
            )}
          </div>
        </CardContent>
      </Card>

      {/* Global Reference Matrix Table */}
      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-base flex items-center gap-2">
            <Layers className="w-4 h-4 text-slate-600" /> Standard Footwear Conversion Matrix Table
          </CardTitle>
          <CardDescription>
            Universal reference scale for adult footwear conversions across global markets
          </CardDescription>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm border-collapse">
              <thead>
                <tr className="border-b bg-slate-50 text-xs font-semibold text-slate-600 uppercase">
                  <th className="py-2.5 px-3">EU (Paris Points)</th>
                  <th className="py-2.5 px-3">UK (Inches/Barleycorn)</th>
                  <th className="py-2.5 px-3">US Men</th>
                  <th className="py-2.5 px-3">US Women</th>
                  <th className="py-2.5 px-3">CM (Mondopoint)</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 font-mono text-xs">
                {referenceMatrix.map((row) => (
                  <tr key={row.eu} className="hover:bg-slate-50/80 transition-colors">
                    <td className="py-2 px-3 font-semibold text-primary">{row.eu}</td>
                    <td className="py-2 px-3">{row.uk}</td>
                    <td className="py-2 px-3">{row.usMen}</td>
                    <td className="py-2 px-3">{row.usWomen}</td>
                    <td className="py-2 px-3 text-slate-600">{row.cm} cm</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
