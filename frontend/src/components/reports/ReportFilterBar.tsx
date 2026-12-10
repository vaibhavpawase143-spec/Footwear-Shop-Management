import { useState } from 'react'
import { Calendar, RefreshCw, FileSpreadsheet, FileText, Loader2, RotateCcw } from 'lucide-react'
import { Button } from '@/components/ui/button'
import {
  type DatePreset,
  type DateRangeResult,
  computePresetRange,
  getNowInIst,
  formatYmd
} from './reportDateUtils'

interface ReportFilterBarProps {
  preset: DatePreset
  startYmd: string
  endYmd: string
  onFilterChange: (result: DateRangeResult) => void
  onRefresh: () => void
  onExportExcel?: () => void
  onExportPdf?: () => void
  loading?: boolean
  exporting?: 'excel' | 'pdf' | null
  showExport?: boolean
  lang?: 'en' | 'mr'
  locations?: { id: number; name: string; locationType: string }[]
  selectedLocationId?: number
  onLocationChange?: (locationId?: number) => void
}

export function ReportFilterBar({
  preset,
  startYmd,
  endYmd,
  onFilterChange,
  onRefresh,
  onExportExcel,
  onExportPdf,
  loading = false,
  exporting = null,
  showExport = true,
  lang = 'en',
  locations,
  selectedLocationId,
  onLocationChange
}: ReportFilterBarProps) {
  const [selectedPreset, setSelectedPreset] = useState<DatePreset>(preset)
  const [customStart, setCustomStart] = useState<string>(startYmd)
  const [customEnd, setCustomEnd] = useState<string>(endYmd)

  const handlePresetSelect = (newPreset: DatePreset) => {
    setSelectedPreset(newPreset)
    if (newPreset !== 'CUSTOM') {
      const result = computePresetRange(newPreset)
      onFilterChange(result)
    }
  }

  const handleApplyCustom = () => {
    if (!customStart || !customEnd) return
    const result = computePresetRange('CUSTOM', customStart, customEnd)
    onFilterChange(result)
  }

  const handleReset = () => {
    setSelectedPreset('THIS_MONTH')
    const { year, month, day } = getNowInIst()
    const todayYmd = formatYmd(year, month, day)
    setCustomStart(formatYmd(year, month, 1))
    setCustomEnd(todayYmd)
    const result = computePresetRange('THIS_MONTH')
    onFilterChange(result)
  }

  return (
    <div className="bg-white p-4 rounded-xl border shadow-sm space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-3">
        {/* Presets and Controls */}
        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center gap-1.5 text-xs font-semibold text-slate-500 uppercase mr-1">
            <Calendar className="w-4 h-4 text-blue-600" />
            <span>{lang === 'en' ? 'Period (IST):' : 'कालावधी (IST):'}</span>
          </div>

          <div className="flex flex-wrap gap-1 bg-slate-100 p-1 rounded-lg">
            {(
              [
                { id: 'TODAY', labelEn: 'Today', labelMr: 'आज' },
                { id: 'YESTERDAY', labelEn: 'Yesterday', labelMr: 'काल' },
                { id: 'LAST_7_DAYS', labelEn: '7 Days', labelMr: '७ दिवस' },
                { id: 'LAST_30_DAYS', labelEn: '30 Days', labelMr: '३० दिवस' },
                { id: 'THIS_MONTH', labelEn: 'This Month', labelMr: 'हा महिना' },
                { id: 'PREVIOUS_MONTH', labelEn: 'Prev Month', labelMr: 'मागील महिना' },
                { id: 'CUSTOM', labelEn: 'Custom', labelMr: 'सानुकूल' }
              ] as const
            ).map(p => (
              <button
                key={p.id}
                type="button"
                onClick={() => handlePresetSelect(p.id)}
                className={`px-2.5 py-1 text-xs font-medium rounded-md transition-colors ${
                  selectedPreset === p.id
                    ? 'bg-blue-600 text-white shadow-xs font-semibold'
                    : 'text-slate-700 hover:bg-slate-200'
                }`}
              >
                {lang === 'en' ? p.labelEn : p.labelMr}
              </button>
            ))}
          </div>

          {selectedPreset === 'CUSTOM' && (
            <div className="flex items-center gap-2 pl-2">
              <input
                type="date"
                value={customStart}
                onChange={e => setCustomStart(e.target.value)}
                className="px-2 py-1 text-xs border rounded-md bg-white text-slate-800"
              />
              <span className="text-xs text-slate-400">to</span>
              <input
                type="date"
                value={customEnd}
                onChange={e => setCustomEnd(e.target.value)}
                className="px-2 py-1 text-xs border rounded-md bg-white text-slate-800"
              />
              <Button size="sm" variant="default" onClick={handleApplyCustom} className="h-7 text-xs px-2.5">
                {lang === 'en' ? 'Apply' : 'लागू करा'}
              </Button>
            </div>
          )}

          <Button
            size="sm"
            variant="ghost"
            onClick={handleReset}
            className="h-7 text-xs px-2 text-slate-500 hover:text-slate-800"
            title="Reset to default"
          >
            <RotateCcw className="w-3.5 h-3.5 mr-1" />
            {lang === 'en' ? 'Reset' : 'रीसेट'}
          </Button>

          <Button
            size="sm"
            variant="outline"
            onClick={onRefresh}
            disabled={loading}
            className="h-7 text-xs px-2.5"
          >
            <RefreshCw className={`w-3.5 h-3.5 mr-1.5 ${loading ? 'animate-spin text-blue-600' : 'text-slate-600'}`} />
            {lang === 'en' ? 'Refresh' : 'ताजे करा'}
          </Button>
        </div>

        {/* Export Buttons */}
        {showExport && (
          <div className="flex items-center gap-2">
            {onExportExcel && (
              <Button
                variant="outline"
                size="sm"
                disabled={exporting !== null || loading}
                onClick={onExportExcel}
                className="h-8 text-xs text-emerald-700 hover:text-emerald-800 hover:bg-emerald-50 border-emerald-200"
              >
                {exporting === 'excel' ? (
                  <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                ) : (
                  <FileSpreadsheet className="w-3.5 h-3.5 mr-1.5 text-emerald-600" />
                )}
                {lang === 'en' ? 'Excel (.xlsx)' : 'एक्सेल'}
              </Button>
            )}

            {onExportPdf && (
              <Button
                variant="outline"
                size="sm"
                disabled={exporting !== null || loading}
                onClick={onExportPdf}
                className="h-8 text-xs text-red-700 hover:text-red-800 hover:bg-red-50 border-red-200"
              >
                {exporting === 'pdf' ? (
                  <Loader2 className="w-3.5 h-3.5 mr-1.5 animate-spin" />
                ) : (
                  <FileText className="w-3.5 h-3.5 mr-1.5 text-red-600" />
                )}
                {lang === 'en' ? 'PDF' : 'पीडीएफ'}
              </Button>
            )}
          </div>
        )}
      </div>

      {/* Active Range Pill Display & Optional Location Selector */}
      <div className="text-xs text-slate-500 flex flex-wrap items-center justify-between gap-2 font-mono">
        <div className="flex items-center gap-2">
          <span className="inline-block w-2 h-2 rounded-full bg-emerald-500"></span>
          <span>
            {lang === 'en' ? 'Active Range:' : 'सक्रिय श्रेणी:'} {startYmd} &rarr; {endYmd} (Asia/Kolkata)
          </span>
        </div>
        {locations && locations.length > 0 && onLocationChange && (
          <select
            aria-label="Filter report by location"
            value={selectedLocationId ?? ''}
            onChange={e => onLocationChange(e.target.value ? Number(e.target.value) : undefined)}
            className="h-7 rounded-md border border-slate-300 bg-white px-2 text-xs font-sans text-slate-700"
          >
            <option value="">{lang === 'en' ? 'All Locations' : 'सर्व शाखा'}</option>
            {locations.map(loc => (
              <option key={loc.id} value={loc.id}>
                {loc.name} ({loc.locationType})
              </option>
            ))}
          </select>
        )}
      </div>
    </div>
  )
}
