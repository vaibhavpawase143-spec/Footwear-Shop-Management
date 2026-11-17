export interface BusinessPerformanceScoreDto {
  totalScore: number
  salesScore: number
  profitScore: number
  inventoryScore: number
  customerScore: number
  expenseScore: number
  previousScore?: number
  scoreChange?: number
  scoreDate: string
  alert5PercentDrop: boolean
  metricsSnapshot?: string
}

export interface CategoryReportDto {
  category: string
  period: string
  generatedAt: string
  summaryMetrics: Record<string, any>
  chartLabels: string[]
  chartSeries: Array<{ name: string; data: any[] }>
  tableHeaders: string[]
  tableRows: Array<Record<string, any>>
}

export interface CustomReportQueryDto {
  name?: string
  category?: string
  dimensions: string[]
  metrics: string[]
  dateRange: string
  startDate?: string
  endDate?: string
  filters?: Record<string, any>
  chartType: string
}

export interface CustomReportResultDto {
  name: string
  chartType: string
  headers: string[]
  rows: Array<Record<string, any>>
  chartLabels: string[]
  chartSeries: Array<{ name: string; data: any[] }>
  generatedAt: string
}

export interface SavedReportDto {
  id: number
  name: string
  description?: string
  category: string
  queryConfig: string
  chartType: string
  isOwnerTemplate: boolean
  isGlobalTemplate: boolean
  createdBy: string
  createdAt: string
}

export interface ScheduledReportDto {
  id: number
  reportName: string
  frequency: string
  deliveryTimeIst: string
  recipientEmail: string
  exportFormat: string
  isActive: boolean
  lastRunAt?: string
  nextRunAt?: string
  lastStatus: string
  lastError?: string
}

export interface StaffReportPermissionDto {
  userId: number
  username: string
  fullName?: string
  canViewSales: boolean
  canViewProfit: boolean
  canViewExpenses: boolean
  canViewPurchases: boolean
  canViewCollections: boolean
  canExport: boolean
  canCreateCustom: boolean
}

// Import Types
export interface ImportDraftDto {
  id: number
  draftName: string
  fileName: string
  fileSizeBytes: number
  status: string
  currentEditorUsername?: string
  lockAcquiredAt?: string
  expiresAt: string
  recoveryUntil: string
  createdBy: string
  createdAt: string
  totalProducts: number
  totalVariants: number
  locked: boolean
  dataJson?: string
}

export interface ImportSummaryDto {
  id: number
  importNumber: string
  fileName: string
  importedBy: string
  status: string
  totalProducts: number
  totalVariants: number
  newProducts: number
  newVariants: number
  updatedProducts: number
  skippedRecords: number
  failedRecords: number
  errorDetailsJson?: string
  createdAt: string
}

export interface ImportCommitRequestDto {
  draftId: number
  duplicateDecision: 'SKIP' | 'UPDATE' | 'NEW_SKU'
  itemDecisions?: Record<string, string>
}

// Backup Types
export interface BackupEntitlementDto {
  status: string
  planCode?: string
  planName?: string
  storageLimitBytes: number
  storageUsedBytes: number
  freeRestoresRemaining: number
  expiresAt?: string
  canBackup: boolean
  canRestore: boolean
  lastPaymentStatus?: string
}

export interface BackupPricingPlanDto {
  id: number
  planCode: string
  planName: string
  priceInr: number
  billingCycle: string
  storageLimitBytes: number
  freeRestoresCount: number
  extraRestorePriceInr: number
  retentionDays: number
  isActive: boolean
}

export interface BackupPaymentRequestDto {
  id: number
  plan?: BackupPricingPlanDto
  amount: number
  paymentMethod: string
  transactionReference: string
  verifiedTransactionReference?: string
  paymentDate: string
  screenshotPath?: string
  status: string
  verifiedBy?: string
  verifiedAt?: string
  rejectionReason?: string
  createdAt: string
}

export interface BackupRecordDto {
  id: number
  backupNumber: string
  backupType: string
  dataCategories: string[]
  fileName: string
  fileSizeBytes: number
  storageProvider: string
  encryptionAlgorithm: string
  checksumSha256: string
  status: string
  retryCount: number
  errorMessage?: string
  isCloud: boolean
  isTestRestorePassed: boolean
  createdBy: string
  createdAt: string
  downloadUrl?: string
  tokenExpiresAt?: string
}

export interface BackupRestoreLogDto {
  id: number
  restoreMode: string
  selectedCategories: string
  status: string
  progressPercent: number
  recordsRestored: number
  isTestRestore: boolean
  initiatedBy: string
  errorMessage?: string
  createdAt: string
  completedAt?: string
}

export interface StaffBackupPermissionDto {
  userId: number
  username: string
  fullName?: string
  canViewHistory: boolean
  canManualBackup: boolean
  canDownload: boolean
  canRestore: boolean
  canDelete: boolean
  canReceiveNotifications: boolean
}

// Maintenance Types
export interface SmartCleanupResultDto {
  cleanupType: string
  recordsCleaned: number
  storageFreedBytes: number
  details: string
  status: string
  timestamp: string
}

export interface HardResetResultDto {
  status: string
  preResetBackupNumber: string
  deletedSummary: string
  wizardReady: boolean
  timestamp: string
}
