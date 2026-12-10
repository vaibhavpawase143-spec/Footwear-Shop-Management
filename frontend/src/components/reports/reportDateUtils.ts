/**
 * Asia/Kolkata (IST = UTC+05:30) Date Utility Functions
 * Enforces half-open boundary semantics: [startDate, endDate)
 */

const IST_OFFSET_MS = (5 * 60 + 30) * 60 * 1000 // +05:30 in ms

/**
 * Returns current date components in Asia/Kolkata timezone
 */
export function getNowInIst(): { year: number; month: number; day: number } {
  const now = new Date()
  // Adjust to IST
  const istTime = new Date(now.getTime() + (330 + now.getTimezoneOffset()) * 60000)
  return {
    year: istTime.getFullYear(),
    month: istTime.getMonth() + 1, // 1-indexed
    day: istTime.getDate()
  }
}

/**
 * Converts an IST calendar date (YYYY-MM-DD) at midnight 00:00:00 IST to UTC ISO string
 */
export function istDateToUtcIso(year: number, month: number, day: number): string {
  // Midnight IST in UTC: UTC timestamp = UTC(year, month-1, day, 0, 0, 0) - IST_OFFSET_MS
  const utcMs = Date.UTC(year, month - 1, day, 0, 0, 0) - IST_OFFSET_MS
  return new Date(utcMs).toISOString()
}

/**
 * Format year, month, day to YYYY-MM-DD
 */
export function formatYmd(year: number, month: number, day: number): string {
  const mm = String(month).padStart(2, '0')
  const dd = String(day).padStart(2, '0')
  return `${year}-${mm}-${dd}`
}

export type DatePreset = 
  | 'TODAY' 
  | 'YESTERDAY' 
  | 'LAST_7_DAYS' 
  | 'LAST_30_DAYS' 
  | 'THIS_MONTH' 
  | 'PREVIOUS_MONTH' 
  | 'CUSTOM'

export interface DateRangeResult {
  preset: DatePreset
  startIso?: string // ISO 8601 UTC string for backend Instant
  endIso?: string   // ISO 8601 UTC string for backend Instant
  startYmd: string  // IST display string
  endYmd: string    // IST display string
}

export function computePresetRange(preset: DatePreset, customStart?: string, customEnd?: string): DateRangeResult {
  const { year, month, day } = getNowInIst()
  
  if (preset === 'TODAY') {
    const startIso = istDateToUtcIso(year, month, day)
    // Next day midnight IST
    const nextDay = new Date(Date.UTC(year, month - 1, day + 1))
    const endIso = istDateToUtcIso(nextDay.getUTCFullYear(), nextDay.getUTCMonth() + 1, nextDay.getUTCDate())
    const ymd = formatYmd(year, month, day)
    return { preset, startIso, endIso, startYmd: ymd, endYmd: ymd }
  }

  if (preset === 'YESTERDAY') {
    const prevDay = new Date(Date.UTC(year, month - 1, day - 1))
    const py = prevDay.getUTCFullYear()
    const pm = prevDay.getUTCMonth() + 1
    const pd = prevDay.getUTCDate()
    const startIso = istDateToUtcIso(py, pm, pd)
    const endIso = istDateToUtcIso(year, month, day)
    const ymd = formatYmd(py, pm, pd)
    return { preset, startIso, endIso, startYmd: ymd, endYmd: ymd }
  }

  if (preset === 'LAST_7_DAYS') {
    const startDay = new Date(Date.UTC(year, month - 1, day - 6))
    const nextDay = new Date(Date.UTC(year, month - 1, day + 1))
    const startIso = istDateToUtcIso(startDay.getUTCFullYear(), startDay.getUTCMonth() + 1, startDay.getUTCDate())
    const endIso = istDateToUtcIso(nextDay.getUTCFullYear(), nextDay.getUTCMonth() + 1, nextDay.getUTCDate())
    return {
      preset,
      startIso,
      endIso,
      startYmd: formatYmd(startDay.getUTCFullYear(), startDay.getUTCMonth() + 1, startDay.getUTCDate()),
      endYmd: formatYmd(year, month, day)
    }
  }

  if (preset === 'LAST_30_DAYS') {
    const startDay = new Date(Date.UTC(year, month - 1, day - 29))
    const nextDay = new Date(Date.UTC(year, month - 1, day + 1))
    const startIso = istDateToUtcIso(startDay.getUTCFullYear(), startDay.getUTCMonth() + 1, startDay.getUTCDate())
    const endIso = istDateToUtcIso(nextDay.getUTCFullYear(), nextDay.getUTCMonth() + 1, nextDay.getUTCDate())
    return {
      preset,
      startIso,
      endIso,
      startYmd: formatYmd(startDay.getUTCFullYear(), startDay.getUTCMonth() + 1, startDay.getUTCDate()),
      endYmd: formatYmd(year, month, day)
    }
  }

  if (preset === 'THIS_MONTH') {
    const startIso = istDateToUtcIso(year, month, 1)
    const nextMonth = new Date(Date.UTC(year, month, 1))
    const endIso = istDateToUtcIso(nextMonth.getUTCFullYear(), nextMonth.getUTCMonth() + 1, 1)
    return {
      preset,
      startIso,
      endIso,
      startYmd: formatYmd(year, month, 1),
      endYmd: formatYmd(year, month, day)
    }
  }

  if (preset === 'PREVIOUS_MONTH') {
    const prevMonthDate = new Date(Date.UTC(year, month - 2, 1))
    const pYear = prevMonthDate.getUTCFullYear()
    const pMonth = prevMonthDate.getUTCMonth() + 1
    const lastDayOfPrevMonth = new Date(Date.UTC(year, month - 1, 0)).getUTCDate()
    const startIso = istDateToUtcIso(pYear, pMonth, 1)
    const endIso = istDateToUtcIso(year, month, 1)
    return {
      preset,
      startIso,
      endIso,
      startYmd: formatYmd(pYear, pMonth, 1),
      endYmd: formatYmd(pYear, pMonth, lastDayOfPrevMonth)
    }
  }

  // CUSTOM
  if (customStart && customEnd) {
    const [sy, sm, sd] = customStart.split('-').map(Number)
    const [ey, em, ed] = customEnd.split('-').map(Number)
    const startIso = istDateToUtcIso(sy, sm, sd)
    // Half-open: end date + 1 day midnight
    const nextEndDay = new Date(Date.UTC(ey, em - 1, ed + 1))
    const endIso = istDateToUtcIso(nextEndDay.getUTCFullYear(), nextEndDay.getUTCMonth() + 1, nextEndDay.getUTCDate())
    return { preset, startIso, endIso, startYmd: customStart, endYmd: customEnd }
  }

  const ymd = formatYmd(year, month, day)
  return { preset: 'TODAY', startIso: istDateToUtcIso(year, month, day), endIso: undefined, startYmd: ymd, endYmd: ymd }
}

export function formatCurrency(amount?: number | null): string {
  if (amount === undefined || amount === null) return '₹0.00'
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
    minimumFractionDigits: 2
  }).format(amount)
}

export function formatIndianNumber(value?: number | null): string {
  if (value === undefined || value === null) return '0'
  return new Intl.NumberFormat('en-IN').format(value)
}

export function maskPhoneNumber(phone?: string | null): string {
  if (!phone) return '-'
  const cleaned = phone.trim()
  if (cleaned.length <= 4) return '****'
  return cleaned.substring(0, 2) + '*****' + cleaned.substring(cleaned.length - 3)
}

export function downloadReportBlob(blob: Blob, filename: string): void {
  const url = window.URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  window.URL.revokeObjectURL(url)
}
