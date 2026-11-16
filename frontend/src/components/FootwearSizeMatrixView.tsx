import { useState, useEffect } from 'react'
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

  const referenceMatrix = [
    { eu: '36', uk: '3.5', usMen: '4.0', usWomen: '5.5', cm: '22.5' },
    { eu: '37', uk: '4.5', usMen: '5.0', usWomen: '6.5', cm: '23.5' },
    { eu: '38', uk: '5.5', usMen: '6.0', usWomen: '7.5', cm: '24.0' },
    { eu: '39', uk: '6.5', usMen: '7.0', usWomen: '8.5', cm: '24.5' },
    { eu: '40', uk: '7.0', usMen: '7.5', usWomen: '9.0', cm: '25.0' },
    { eu: '41', uk: '7.5', usMen: '8.0', usWomen: '9.5', cm: '25.5' },
    { eu: '42', uk: '8.0', usMen: '8.5', usWomen: '10.0', cm: '26.5' },
    { eu: '43', uk: '8.5', usMen: '9.0', usWomen: '10.5', cm: '27.0' },
    { eu: '44', uk: '9.5', usMen: '10.0', usWomen: '11.5', cm: '28.0' },
    { eu: '45', uk: '10.5', usMen: '11.0', usWomen: '12.5', cm: '28.5' },
    { eu: '46', uk: '11.5', usMen: '12.0', usWomen: '13.5', cm: '29.5' },
  ]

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
