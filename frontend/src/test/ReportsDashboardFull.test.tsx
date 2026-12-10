import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, waitFor, fireEvent } from '@testing-library/react'
import { ReportsDashboard } from '@/components/reports/ReportsDashboard'
import * as reportsApi from '@/api/reports'
import * as authApi from '@/api/auth'
import { gstApi } from '@/api/gst'

vi.mock('@/api/auth', () => ({
  getCurrentUser: vi.fn(),
  login: vi.fn(),
  register: vi.fn(),
  refreshToken: vi.fn(),
  logout: vi.fn(),
  forgotPassword: vi.fn(),
  resetPassword: vi.fn()
}))

vi.mock('@/api/reports', () => ({
  getPerformanceScore: vi.fn(),
  getCategoryReport: vi.fn(),
  runCustomReport: vi.fn(),
  exportCustomReport: vi.fn(),
  getStaffReportPermissions: vi.fn(),
  saveStaffReportPermission: vi.fn(),
  exportReportExcel: vi.fn(),
  exportReportPdf: vi.fn(),
  getSalesOverview: vi.fn(),
  getSalesTrend: vi.fn(),
  getHourlyRush: vi.fn(),
  getProductSales: vi.fn(),
  getProductVelocity: vi.fn(),
  getInventorySummary: vi.fn(),
  getCustomerUdhariSummary: vi.fn(),
  getRegisterEod: vi.fn(),
  getGstOverview: vi.fn(),
  exportSalesOverviewExcel: vi.fn(),
  exportSalesOverviewPdf: vi.fn(),
  exportInventoryReportExcel: vi.fn(),
  exportInventoryReportPdf: vi.fn(),
  exportUdhariReportExcel: vi.fn(),
  exportUdhariReportPdf: vi.fn(),
  exportRegisterEodExcel: vi.fn(),
  exportRegisterEodPdf: vi.fn(),
  exportGstReportExcel: vi.fn(),
  exportGstReportPdf: vi.fn()
}))

vi.mock('@/api/gst', () => ({
  gstApi: {
    getHsnSummary: vi.fn(),
    getSummaryReport: vi.fn()
  }
}))

describe('ReportsDashboard Full Phase 4 Enterprise Test Suite', () => {
  const defaultOwner = {
    id: 1,
    tenantId: 'shop-test',
    username: 'owner',
    email: 'owner@test.com',
    roles: ['ROLE_SHOP_OWNER']
  }

  beforeEach(() => {
    vi.clearAllMocks()

    global.URL.createObjectURL = vi.fn(() => 'blob:mock-url')
    global.URL.revokeObjectURL = vi.fn()
    window.alert = vi.fn()

    vi.mocked(authApi.getCurrentUser).mockResolvedValue(defaultOwner as any)

    vi.mocked(reportsApi.getPerformanceScore).mockResolvedValue({
      scoreDate: '2026-11-26',
      totalScore: 92,
      salesScore: 24,
      profitScore: 19,
      inventoryScore: 23,
      customerScore: 18,
      expenseScore: 8,
      scoreChange: 4,
      alert5PercentDrop: false,
    } as any)

    vi.mocked(reportsApi.getCategoryReport).mockResolvedValue({
      category: 'SALES',
      period: 'All Time',
      generatedAt: '2026-11-26T10:00:00Z',
      summaryMetrics: { 'Total Transactions': 12, 'Revenue': '₹18,500' },
      tableHeaders: ['Sale Number', 'Customer', 'Total'],
      tableRows: [{ 'Sale Number': 'POS-001', 'Customer': 'Walk-in', 'Total': '₹1,500' }]
    } as any)

    vi.mocked(reportsApi.getSalesOverview).mockResolvedValue({
      totalInvoices: 12,
      grossBillingAmount: 18500,
      taxableSalesValue: 15677.97,
      discountTotal: 500,
      outputTaxTotal: 2822.03,
      totalRefunds: 800,
      additionalExchangesReceived: 300,
      netBillingValue: 18000,
      actualCollections: 14000,
      outstandingDueAmount: 4500,
      averageInvoiceValue: 1541.67,
      netBillingSemantics: 'TRANSACTION_PERIOD_NET_BILLING_ACTIVITY',
      cogsStatus: 'UNSUPPORTED_DATA_GAP',
      cogsMessage: 'Purchase cost is not tracked in the current database schema.',
      profitStatus: 'UNSUPPORTED_DATA_GAP',
      profitMessage: 'Cost of Goods Sold and Store Expenses are not tracked; profit cannot be calculated.'
    } as any)

    vi.mocked(reportsApi.getSalesTrend).mockResolvedValue([
      {
        periodBucket: '2026-11-24',
        invoiceCount: 8,
        grossBilling: 12000,
        taxableAmount: 10169.49,
        taxAmount: 1830.51,
        paidAmount: 9000,
        dueAmount: 3000
      },
      {
        periodBucket: '2026-11-25',
        invoiceCount: 4,
        grossBilling: 6500,
        taxableAmount: 5508.47,
        taxAmount: 991.53,
        paidAmount: 5000,
        dueAmount: 1500
      }
    ] as any)

    vi.mocked(reportsApi.getHourlyRush).mockResolvedValue([
      {
        hourOfDay: 17,
        timeSlotLabel: '17:00 - 18:00',
        invoiceCount: 5,
        billingAmount: 7500,
        unitsSold: 9
      },
      {
        hourOfDay: 18,
        timeSlotLabel: '18:00 - 19:00',
        invoiceCount: 4,
        billingAmount: 6000,
        unitsSold: 7
      }
    ] as any)

    vi.mocked(reportsApi.getProductVelocity).mockResolvedValue([
      {
        variantId: 101,
        productId: 1,
        sku: 'RUN-BLU-08',
        productName: 'Air Cushion Runner',
        articleNumber: 'ART-8801',
        brandName: 'Nike',
        sizeValue: '8',
        color: 'Blue',
        grossUnitsSold: 15,
        unitsReturned: 1,
        unitsExchangedIn: 2,
        netUnitsMoved: 16,
        currentStockQuantity: 12,
        velocityClassification: 'FAST_MOVING'
      },
      {
        variantId: 102,
        productId: 2,
        sku: 'CAS-BRN-09',
        productName: 'Leather Loafer',
        articleNumber: 'ART-9902',
        brandName: 'Bata',
        sizeValue: '9',
        color: 'Brown',
        grossUnitsSold: 2,
        unitsReturned: 0,
        unitsExchangedIn: 0,
        netUnitsMoved: 2,
        currentStockQuantity: 1,
        velocityClassification: 'SLOW_MOVING'
      }
    ] as any)

    vi.mocked(reportsApi.getProductSales).mockResolvedValue({
      content: [
        {
          productId: 1,
          articleNumber: 'ART-8801',
          productName: 'Air Cushion Runner',
          brandName: 'Nike',
          categoryName: 'Running Shoes',
          unitsSold: 15,
          grossSalesAmount: 22500,
          invoiceCount: 10
        }
      ],
      totalPages: 1,
      totalElements: 1,
      size: 50,
      number: 0
    } as any)

    vi.mocked(reportsApi.getInventorySummary).mockResolvedValue({
      totalVariantsCount: 45,
      totalPhysicalUnits: 320,
      lowStockVariantsCount: 4,
      outOfStockVariantsCount: 2,
      retailValuationSellingPriceBasis: 480000,
      mrpValuation: 640000,
      costValuationStatus: 'UNSUPPORTED_DATA_GAP',
      costValuationMessage: 'Unit cost_price is not tracked in the database schema.'
    } as any)

    vi.mocked(reportsApi.getCustomerUdhariSummary).mockResolvedValue({
      totalCustomersWithDebt: 3,
      totalOutstandingBalance: 12500,
      totalCreditLimitAssigned: 50000,
      creditUtilizationPercentage: 25.0,
      agingCurrent0To30Days: 7000,
      aging31To60Days: 3500,
      aging61To90Days: 1500,
      agingOver90Days: 500,
      agingUnallocatedBalance: 0,
      totalCustomerAdvance: 1000,
      totalReconciliationDiscrepancy: 0,
      netPortfolioBalance: 11500,
      topDebtors: [
        {
          customerId: 201,
          customerName: 'Ramesh Patil',
          customerPhone: '9876543210',
          creditLimit: 20000,
          totalOutstanding: 6000,
          current0To30: 4000,
          days31To60: 2000,
          days61To90: 0,
          daysOver90: 0,
          unallocatedBalance: 0,
          unappliedAdvance: 0,
          reconciliationDiscrepancy: 0
        }
      ]
    } as any)

    vi.mocked(reportsApi.getRegisterEod).mockResolvedValue({
      totalPosCollections: 14000,
      totalUdhariSettlements: 2500,
      totalExchangeAdditionalCollected: 500,
      totalGrossInflow: 17000,
      totalCashRefundsDisbursed: 600,
      totalUpiRefundsDisbursed: 200,
      totalRefundsDisbursed: 800,
      totalRecordedReturnAmount: 1200,
      netRecordedCashMovement: 8900,
      netUpiSettlement: 7300,
      netTotalCollections: 16200,
      cashDrawerTrackingStatus: 'RECORDED_MOVEMENTS_ONLY',
      cashDrawerNotice: 'Calculated net cash represents recorded POS collections, Udhari settlements, and refund disbursements.',
      tenders: [
        {
          paymentMethod: 'CASH',
          posSaleAmount: 7000,
          udhariSettlementAmount: 2000,
          exchangeAdditionAmount: 500,
          refundDisbursedAmount: 600,
          netRecordedMovement: 8900,
          transactionCount: 8
        },
        {
          paymentMethod: 'UPI',
          posSaleAmount: 7000,
          udhariSettlementAmount: 500,
          exchangeAdditionAmount: 0,
          refundDisbursedAmount: 200,
          netRecordedMovement: 7300,
          transactionCount: 6
        }
      ]
    } as any)

    vi.mocked(reportsApi.getGstOverview).mockResolvedValue({
      isGstRegistered: true,
      registrationType: 'REGULAR',
      gstin: '27AABCS1429B1ZB',
      b2bInvoiceCount: 2,
      b2bTaxableValue: 4000,
      b2bTaxAmount: 720,
      b2cInvoiceCount: 10,
      b2cTaxableValue: 11677.97,
      b2cTaxAmount: 2102.03,
      totalTaxableValue: 15677.97,
      totalCgst: 1411.02,
      totalSgst: 1411.02,
      totalIgst: 0,
      totalOutputTax: 2822.03,
      totalCreditNoteTaxable: 0,
      totalCreditNoteTax: 0,
      netOutputTaxLiability: 2822.03,
      eligibleItc: 1200,
      itcNotice: 'Input tax credit claimed from verified supplier purchase invoices.'
    } as any)

    vi.mocked(gstApi.getHsnSummary).mockResolvedValue([
      {
        hsnCode: '6404',
        description: 'Footwear with outer soles of rubber/plastics',
        uqc: 'PRS',
        totalQuantity: 12,
        totalValue: 18500,
        taxableValue: 15677.97,
        rate: 18,
        cgstAmount: 1411.02,
        sgstAmount: 1411.02,
        igstAmount: 0,
        totalTax: 2822.03
      }
    ] as any)
  })

  it('renders complete dashboard header and all domain navigation tabs', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    expect(screen.getByText('Enterprise Reports & Analytics')).toBeInTheDocument()
    expect(screen.getByText('12 Categories')).toBeInTheDocument()
    expect(screen.getByText('Sales Analytics')).toBeInTheDocument()
    expect(screen.getByText('Products & Velocity')).toBeInTheDocument()
    expect(screen.getByText('Inventory Valuation')).toBeInTheDocument()
    expect(screen.getByText('Customer Udhari')).toBeInTheDocument()
    expect(screen.getByText('Register EOD')).toBeInTheDocument()
    expect(screen.getByText('GST Compliance')).toBeInTheDocument()
    expect(screen.getByText('Custom Builder')).toBeInTheDocument()
    expect(screen.getByText('Staff Permissions')).toBeInTheDocument()
  })

  it('navigates to Sales Analytics view and renders 11 KPIs and Net Billing semantics', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    const salesTab = screen.getByText('Sales Analytics')
    fireEvent.click(salesTab)

    await waitFor(() => {
      expect(reportsApi.getSalesOverview).toHaveBeenCalled()
      expect(screen.getAllByText('Gross Billing').length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Discounts/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Taxable Sales/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/GST Collected/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Collections/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Customer Due/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Refunds Disbursed/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Exchanges Extra/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/Avg Order/).length).toBeGreaterThanOrEqual(1)
      expect(screen.getByText('Net Billing Value')).toBeInTheDocument()
      expect(screen.getByText('Transaction-Period Net Billing Activity')).toBeInTheDocument()
    })
  })

  it('renders Hourly Rush view and displays peak time slots', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('Sales Analytics'))

    await waitFor(() => {
      expect(reportsApi.getHourlyRush).toHaveBeenCalled()
      expect(screen.getByText('Hourly Rush Hours')).toBeInTheDocument()
    })

    fireEvent.click(screen.getByText('Hourly Rush Hours'))

    await waitFor(() => {
      expect(screen.getAllByText('17:00 - 18:00').length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText(/9 units/).length).toBeGreaterThanOrEqual(1)
    })
  })

  it('navigates to Products & Velocity view and renders velocity cards and search', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('Products & Velocity'))

    await waitFor(() => {
      expect(reportsApi.getProductVelocity).toHaveBeenCalled()
      expect(screen.getByText('Air Cushion Runner')).toBeInTheDocument()
      expect(screen.getAllByText('Fast Moving').length).toBeGreaterThanOrEqual(1)
      expect(screen.getByText('Leather Loafer')).toBeInTheDocument()
      expect(screen.getAllByText('Slow Moving').length).toBeGreaterThanOrEqual(1)
    })
  })

  it('navigates to Inventory Valuation view and verifies Retail vs MRP vs Unsupported Cost notice', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('Inventory Valuation'))

    await waitFor(() => {
      expect(reportsApi.getInventorySummary).toHaveBeenCalled()
      expect(screen.getByText('Retail Valuation')).toBeInTheDocument()
      expect(screen.getByText('Selling Price Basis')).toBeInTheDocument()
      expect(screen.getByText('MRP Valuation')).toBeInTheDocument()
      expect(screen.getByText('Purchase Cost Valuation')).toBeInTheDocument()
      expect(screen.getByText('UNSUPPORTED_DATA_GAP')).toBeInTheDocument()
    })
  })

  it('enforces RBAC for Customer Udhari and locks screen for non-owner staff', async () => {
    const staffUser = {
      id: 2,
      tenantId: 'shop-test',
      username: 'staff',
      email: 'staff@test.com',
      roles: ['ROLE_STAFF']
    }

    render(<ReportsDashboard currentUser={staffUser} />)

    fireEvent.click(screen.getByText('Customer Udhari'))

    await waitFor(() => {
      expect(screen.getByText('Owner Authorization Required')).toBeInTheDocument()
      expect(reportsApi.getCustomerUdhariSummary).not.toHaveBeenCalled()
    })
  })

  it('renders Customer Udhari view for owner with formula identity B = D - A + U + Delta', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('Customer Udhari'))

    await waitFor(() => {
      expect(reportsApi.getCustomerUdhariSummary).toHaveBeenCalled()
      expect(screen.getByText('Gross Receivables (D)')).toBeInTheDocument()
      expect(screen.getByText('Customer Advances (A)')).toBeInTheDocument()
      expect(screen.getByText('Net Portfolio (B)')).toBeInTheDocument()
      expect(screen.getByText('Strict FIFO Reconciliation')).toBeInTheDocument()
      expect(screen.getByText('Ramesh Patil')).toBeInTheDocument()
      // Masked phone check
      expect(screen.getByText('98*****210')).toBeInTheDocument()
    })
  })

  it('navigates to Register EOD view and verifies RECORDED_MOVEMENTS_ONLY notice and tenders', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('Register EOD'))

    await waitFor(() => {
      expect(reportsApi.getRegisterEod).toHaveBeenCalled()
      expect(screen.getByText('RECORDED_MOVEMENTS_ONLY')).toBeInTheDocument()
      expect(screen.getByText('POS Collections')).toBeInTheDocument()
      expect(screen.getAllByText('Udhari Collected').length).toBeGreaterThanOrEqual(1)
      expect(screen.getByText('Net Recorded Cash Movement')).toBeInTheDocument()
      expect(screen.getByText('Net UPI Collections')).toBeInTheDocument()
      expect(screen.getAllByText('CASH').length).toBeGreaterThanOrEqual(1)
      expect(screen.getAllByText('UPI').length).toBeGreaterThanOrEqual(1)
    })
  })

  it('navigates to Register EOD view as restricted staff cashier and renders Cashier badge', async () => {
    vi.mocked(reportsApi.getRegisterEod).mockResolvedValueOnce({
      totalPosCollections: 5000,
      totalUdhariSettlements: 1500,
      totalExchangeAdditionalCollected: 150,
      totalGrossInflow: 6650,
      totalCashRefundsDisbursed: 300,
      totalUpiRefundsDisbursed: 200,
      totalRefundsDisbursed: 500,
      totalRecordedReturnAmount: 1500,
      netRecordedCashMovement: 3800,
      netCashInDrawer: 3800,
      netUpiSettlement: 2350,
      netTotalCollections: 6150,
      cashDrawerTrackingStatus: 'RECORDED_MOVEMENTS_ONLY',
      cashDrawerNotice: 'Notice text',
      cashierStaffName: 'cashier_jane',
      tenders: [
        {
          paymentMethod: 'CASH',
          posSaleAmount: 3000,
          udhariSettlementAmount: 1000,
          exchangeAdditionAmount: 100,
          refundDisbursedAmount: 300,
          netRecordedMovement: 3800,
          netAmount: 3800,
          transactionCount: 4
        }
      ]
    })

    const staffCashier = {
      id: 5,
      tenantId: 'shop-test',
      username: 'cashier_jane',
      email: 'jane@test.com',
      roles: ['ROLE_STAFF']
    }

    render(<ReportsDashboard currentUser={staffCashier} />)
    fireEvent.click(screen.getByText('Register EOD'))

    await waitFor(() => {
      expect(screen.getByText('Cashier: cashier_jane')).toBeInTheDocument()
      expect(screen.getByText('RECORDED_MOVEMENTS_ONLY')).toBeInTheDocument()
      expect(screen.getByText('Net Recorded Cash Movement')).toBeInTheDocument()
    })
  })

  it('navigates to GST Compliance view and displays Taxable, CGST, SGST, and HSN Table', async () => {
    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('GST Compliance'))

    await waitFor(() => {
      expect(reportsApi.getGstOverview).toHaveBeenCalled()
      expect(gstApi.getHsnSummary).toHaveBeenCalled()
      expect(screen.getByText('27AABCS1429B1ZB')).toBeInTheDocument()
      expect(screen.getByText('Taxable Supplies')).toBeInTheDocument()
      expect(screen.getByText('CGST (Central)')).toBeInTheDocument()
      expect(screen.getByText('SGST (State)')).toBeInTheDocument()
      expect(screen.getByText('HSN / SAC Summary (GSTR-1 Table 12)')).toBeInTheDocument()
      expect(screen.getByText('6404')).toBeInTheDocument()
    })
  })

  it('triggers domain Excel export with date parameters', async () => {
    const mockBlob = new Blob(['mock excel'], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    vi.mocked(reportsApi.exportSalesOverviewExcel).mockResolvedValue(mockBlob)

    render(<ReportsDashboard currentUser={defaultOwner} />)

    fireEvent.click(screen.getByText('Sales Analytics'))

    await waitFor(() => {
      expect(screen.getByText('Excel (.xlsx)')).toBeInTheDocument()
    })

    const excelBtn = screen.getByText('Excel (.xlsx)')
    fireEvent.click(excelBtn)

    await waitFor(() => {
      expect(reportsApi.exportSalesOverviewExcel).toHaveBeenCalled()
      expect(global.URL.createObjectURL).toHaveBeenCalledWith(mockBlob)
      expect(global.URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock-url')
    })
  })
})
