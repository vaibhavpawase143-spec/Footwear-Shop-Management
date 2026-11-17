export type PaymentRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';

export interface LicenseStatusDto {
  tenantId: string;
  licenseStatus: 'TRIAL_ACTIVE' | 'GRACE_PERIOD' | 'PAID_ACTIVE' | 'ACTIVE' | 'EXPIRED' | 'SUSPENDED' | 'REVOKED';
  planCode: string;
  planName: string;
  trialExpiresAt: string | null;
  gracePeriodEndsAt: string | null;
  paidExpiresAt: string | null;
  paidActivatedAt?: string | null;
  inTrial: boolean;
  inGracePeriod: boolean;
  writeOperationsAllowed: boolean;
  remainingDays: number;
}

export interface PlatformPaymentConfigDto {
  id?: number;
  upiId: string;
  accountHolderName: string;
  bankAccountNumber?: string;
  ifscCode?: string;
  bankName?: string;
  paymentInstructions?: string;
  isActive?: boolean;
  yearlyPlanPrice?: number;
  updatedAt?: string;
}

export interface PaymentInstructionsDto {
  upiId: string | null;
  accountHolderName: string | null;
  bankAccountNumber: string | null;
  ifscCode: string | null;
  bankName: string | null;
  paymentInstructions: string | null;
  currentLicenseStatus: string;
  currentPlanCode: string;
  yearlyPrice: number | null;
  currency: string;
  licenseExpiresAt: string | null;
  canSubmitPayment: boolean;
  statusMessage: string;
}

export type PublicPaymentInstructionsDto = PaymentInstructionsDto;

export interface PaymentRequestDto {
  id: number;
  tenantId: string;
  shopName?: string;
  tenantLicenseId: number;
  requestedPlanId: number;
  planCode: string;
  planName: string;
  amount: number;
  planPriceSnapshot?: number;
  currency: string;
  paymentMethod: string;
  paymentApp: string;
  transactionReference: string;
  paymentDate: string;
  paymentRequestStatus: PaymentRequestStatus;
  remarks?: string;
  hasScreenshot: boolean;
  screenshotContentType?: string;
  submittedAt: string;
  reviewedBy?: string;
  reviewedAt?: string;
  rejectionReason?: string;
  verifiedAmount?: number;
  verifiedTransactionReference?: string;
  verificationNotes?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreatePaymentRequestForm {
  amount: number;
  transactionReference: string;
  paymentDate: string;
  paymentApp: string;
  paymentMethod?: string;
  remarks?: string;
  screenshot?: File;
}

export interface VerifyPaymentRequestDto {
  actualAmount: number;
  actualTransactionReference: string;
  actualPaymentDate: string;
  notes?: string;
}

// ============================================================================
// Phase 10.4: License Key, Activation, Export & Incidents Types
// ============================================================================

export interface LicenseKeyConfirmationDto {
  shopName: string;
  tenantId: string;
  paymentRequestId: number;
  verifiedPaymentAmount: number;
  planCode: string;
  planName: string;
  validityMonths: number;
  activationDeadlineDays: number;
}

export interface GeneratedLicenseKeyResponseDto {
  id: number;
  tenantId: string;
  shopName: string;
  planCode: string;
  amount: number;
  rawKey?: string; // Only displayed once on generation
  keyMask: string;
  status: string;
  expiresAt: string;
  validityMonths: number;
  generatedAt: string;
}

export interface AdminLicenseKeyDetailDto {
  id: number;
  tenantId: string;
  shopName: string;
  maskedKey: string;
  status: string;
  generatedBy: string;
  generatedAt: string;
  expiresAt?: string;
  activatedAt?: string;
  paymentAmount?: number;
  paymentStatus?: string;
  paymentRequestId?: number;
}

export interface ActivationSuccessResponseDto {
  licenseId: number;
  tenantId: string;
  licensePlan: string;
  activationDate: string;
  expiryDate: string;
  licenseStatus: string;
  maskedLicenseKey: string;
}

export interface ActivationLockDto {
  id: number;
  shopName: string;
  tenantId: string;
  lockedIp: string;
  failedAttempts: number;
  lockStartTime: string;
  unlockTime: string;
  isActive: boolean;
  unlockedBy?: string;
  unlockReason?: string;
}

export interface LicenseNotificationDto {
  id: number;
  tenantId: string;
  type: string;
  channel: string;
  title: string;
  message: string;
  status: string;
  sentAt?: string;
  readAt?: string;
  createdAt: string;
}

export interface HistoricalExportResponseDto {
  id: number;
  tenantId: string;
  shopName: string;
  exportCategory: string;
  fileFormat: string;
  startDate?: string;
  endDate?: string;
  downloadToken: string;
  tokenExpiresAt: string;
  status: string;
  fileSizeBytes?: number;
  recordCount?: number;
  checksumSha256?: string;
  errorMessage?: string;
  createdAt: string;
}

export interface CreateHistoricalExportForm {
  exportCategory: string;
  fileFormat: string;
  startDate?: string;
  endDate?: string;
}

export interface IncidentResponseDto {
  id: number;
  incidentCode: string;
  severity: string;
  title: string;
  description: string;
  status: string;
  affectedTenants?: string;
  rootCauseAnalysis?: string;
  solution?: string;
  technicalChanges?: string;
  testingEvidence?: string;
  rollbackDetails?: string;
  reportedBy: string;
  assignedTo?: string;
  resolvedBy?: string;
  resolutionApprovedBy?: string;
  slaDeadline: string;
  escalatedAt?: string;
  reportedAt: string;
  resolvedAt?: string;
  evidences?: Array<{
    id: number;
    fileName: string;
    fileSizeBytes: number;
    contentType: string;
    checksumSha256: string;
    uploadedBy: string;
    uploadedAt: string;
  }>;
}
