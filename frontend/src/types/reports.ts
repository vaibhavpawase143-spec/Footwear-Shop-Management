export interface SalesOverviewDto {
  tenantId?: string
  periodStart?: string
  periodEnd?: string
  totalInvoices: number
  grossBillingAmount: number
  taxableSalesValue: number
  discountTotal: number
  outputTaxTotal: number
  totalRefunds: number
  additionalExchangesReceived: number
  netBillingValue: number
  actualCollections: number
  outstandingDueAmount: number
  averageInvoiceValue: number
  netBillingSemantics?: string
  cogsStatus?: string
  cogsMessage?: string
  profitStatus?: string
  profitMessage?: string
  totalCogs?: number
  grossProfit?: number
  totalExpenses?: number
  netProfit?: number
}

export interface SalesTrendItemDto {
  periodBucket: string
  invoiceCount: number
  grossBilling: number
  taxableAmount: number
  taxAmount: number
  paidAmount: number
  dueAmount: number
}

export interface HourlyRushItemDto {
  hourOfDay: number
  timeSlotLabel: string
  invoiceCount: number
  billingAmount: number
  unitsSold: number
}

export interface ProductSalesDto {
  productId: number
  articleNumber: string
  productName: string
  brandName?: string
  categoryName?: string
  unitsSold: number
  grossSalesAmount: number
  invoiceCount: number
}

export interface ProductVelocityDto {
  variantId: number
  productId: number
  sku: string
  productName: string
  articleNumber: string
  brandName?: string
  sizeValue?: string
  color?: string
  grossUnitsSold: number
  unitsReturned: number
  unitsExchangedIn: number
  netUnitsMoved: number
  currentStockQuantity: number
  velocityClassification: 'FAST_MOVING' | 'MODERATE' | 'SLOW_MOVING' | 'DEAD_STOCK'
}

export interface InventorySummaryDto {
  tenantId?: string
  totalVariantsCount: number
  totalPhysicalUnits: number
  lowStockVariantsCount: number
  outOfStockVariantsCount: number
  retailValuationSellingPriceBasis: number
  mrpValuation: number
  costValuationStatus: string
  costValuationMessage: string
  costValuationBasis?: number
}

export interface CustomerAgingDto {
  customerId: number
  customerName: string
  customerPhone?: string
  creditLimit: number
  totalOutstanding: number
  current0To30: number
  days31To60: number
  days61To90: number
  daysOver90: number
  unallocatedBalance: number
  unappliedAdvance: number
  reconciliationDiscrepancy: number
  oldestUnpaidDate?: string | null
  lastPaymentDate?: string | null
}

export interface CustomerUdhariSummaryDto {
  tenantId?: string
  totalCustomersWithDebt: number
  totalOutstandingBalance: number
  totalCreditLimitAssigned: number
  creditUtilizationPercentage: number
  agingCurrent0To30Days: number
  aging31To60Days: number
  aging61To90Days: number
  agingOver90Days: number
  agingUnallocatedBalance: number
  totalCustomerAdvance: number
  totalReconciliationDiscrepancy: number
  netPortfolioBalance: number
  topDebtors: CustomerAgingDto[]
}

export interface TenderCollectionSummary {
  paymentMethod: string
  posSaleAmount: number
  udhariSettlementAmount: number
  exchangeAdditionAmount: number
  refundDisbursedAmount: number
  netAmount?: number
  netRecordedMovement: number
  transactionCount: number
}

export interface RegisterEodDto {
  tenantId?: string
  periodStart?: string
  periodEnd?: string
  cashierStaffName?: string | null
  tenders: TenderCollectionSummary[]
  totalPosCollections: number
  totalUdhariSettlements: number
  totalExchangeAdditionalCollected: number
  totalGrossInflow: number
  totalCashRefundsDisbursed: number
  totalUpiRefundsDisbursed: number
  totalRefundsDisbursed: number
  totalRecordedReturnAmount: number
  netRecordedCashMovement: number
  netCashInDrawer?: number
  netUpiSettlement: number
  netTotalCollections: number
  cashDrawerTrackingStatus: string
  cashDrawerNotice: string
}

export interface GstAnalyticsDto {
  tenantId?: string
  periodStart?: string
  periodEnd?: string
  isGstRegistered: boolean
  registrationType?: string
  gstin?: string
  b2bInvoiceCount: number
  b2bTaxableValue: number
  b2bTaxAmount: number
  b2cInvoiceCount: number
  b2cTaxableValue: number
  b2cTaxAmount: number
  totalTaxableValue: number
  totalCgst: number
  totalSgst: number
  totalIgst: number
  totalOutputTax: number
  totalCreditNoteTaxable: number
  totalCreditNoteTax: number
  netOutputTaxLiability: number
  eligibleItc: number
  itcNotice?: string
}

export type ComparisonMode = 'PREVIOUS_PERIOD' | 'PREVIOUS_MONTH' | 'SAME_PERIOD_LAST_YEAR'

export type ComparativeMetricStatus = 'AVAILABLE' | 'NEW_ACTIVITY' | 'NO_CHANGE' | 'NOT_APPLICABLE'

export interface ComparativeMetricDto {
  currentValue: number
  comparisonValue: number
  absoluteDelta: number
  percentageChange?: number | null
  status: ComparativeMetricStatus
}

export interface ComparativeSalesOverviewDto {
  tenantId?: string
  comparisonMode: ComparisonMode
  currentPeriodStart?: string
  currentPeriodEnd?: string
  comparisonPeriodStart?: string
  comparisonPeriodEnd?: string
  grossBilling: ComparativeMetricDto
  invoiceCount: ComparativeMetricDto
  averageOrderValue: ComparativeMetricDto
  actualCollections: ComparativeMetricDto
  netBillingValue: ComparativeMetricDto
  currentTrend: SalesTrendItemDto[]
  comparisonTrend: SalesTrendItemDto[]
  netBillingSemantics?: string
}

export interface SalespersonPerformanceDto {
  staffId?: number | null
  staffName: string
  attributionType: 'ASSIGNED' | 'UNASSIGNED'
  completedInvoices: number
  grossBilling: number
  unitsSold: number
  averageOrderValue: number
  originReturnCount: number
  originReturnedUnits: number
  originRefundAmount: number
  returnRateUnits?: number | null
  returnRateStatus: 'AVAILABLE' | 'NO_SALES' | 'UNSUPPORTED_DATA_GAP'
  processedReturnCount: number
  processedRefundAmount: number
  processedExchangeAdditions: number
}

export interface StaffPerformanceReportDto {
  tenantId?: string
  periodStart?: string
  periodEnd?: string
  scope: 'TENANT_WIDE' | 'STAFF_SELF'
  totalAttributedSales?: number | null
  totalCompletedInvoices?: number | null
  totalUnitsSold?: number | null
  activeSalespersonCount?: number | null
  topPerformerName?: string | null
  topPerformerBilling?: number | null
  salespersons: SalespersonPerformanceDto[]
  salesOriginReturnSemantics?: string
  returnProcessingSemantics?: string
}

export interface PageResponse<T> {
  content: T[]
  totalPages: number
  totalElements: number
  size: number
  number: number
}

export interface TopSellingArticleDto {
  productId?: number | null
  articleNumber: string
  productName: string
  brandId?: number | null
  brandName?: string
  categoryId?: number | null
  categoryName?: string
  unitsSold: number
  grossSalesAmount: number
  discountAmount: number
  netItemSalesAmount: number
  invoiceCount: number
  returnedUnits: number
}

export interface BrandContributionDto {
  brandId?: number | null
  brandName: string
  grossSalesAmount: number
  discountAmount: number
  netItemSalesAmount: number
  unitsSold: number
  invoiceCount: number
  revenueSharePercentage?: number | null
  unitSharePercentage?: number | null
  returnedUnits: number
  returnedRefundAmount: number
  replacementUnits?: number
  replacementValue?: number
  topArticles?: TopSellingArticleDto[]
}

export interface CategoryContributionDto {
  categoryId?: number | null
  categoryName: string
  grossSalesAmount: number
  discountAmount: number
  netItemSalesAmount: number
  unitsSold: number
  invoiceCount: number
  revenueSharePercentage?: number | null
  unitSharePercentage?: number | null
  returnedUnits: number
  returnedRefundAmount: number
  replacementUnits?: number
  replacementValue?: number
}

export interface BrandCategoryContributionDto {
  startDate?: string
  endDate?: string
  totalGrossSales: number
  totalDiscountAmount: number
  totalNetSales: number
  totalUnitsSold: number
  totalInvoices: number
  brands: BrandContributionDto[]
  categories: CategoryContributionDto[]
  topArticles: TopSellingArticleDto[]
  metricSemantics: string
  revenueShareStatus: 'AVAILABLE' | 'ZERO_DENOMINATOR'
  unitShareStatus: 'AVAILABLE' | 'ZERO_DENOMINATOR'
}

export interface SupplierPayableAgingItemDto {
  supplierId: number
  supplierCode: string
  supplierName: string
  totalPayable: number
  bucket0To30: number
  bucket31To60: number
  bucket61To90: number
  bucket90Plus: number
}

export interface SupplierPayableAgingDto {
  tenantId: string
  totalPayable: number
  total0To30: number
  total31To60: number
  total61To90: number
  total90Plus: number
  suppliers: SupplierPayableAgingItemDto[]
}

export interface ExpenseCategoryItemDto {
  category: string
  entryCount: number
  totalAmount: number
  sharePercent: number
}

export interface ExpenseCategoryBreakdownDto {
  tenantId: string
  locationId?: number
  totalExpenses: number
  categories: ExpenseCategoryItemDto[]
}
