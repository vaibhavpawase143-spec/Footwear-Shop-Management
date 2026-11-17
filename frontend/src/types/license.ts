export type PaymentRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';

export interface LicenseStatusDto {
  tenantId: string;
  licenseStatus: 'TRIAL_ACTIVE' | 'GRACE_PERIOD' | 'PAID_ACTIVE' | 'EXPIRED' | 'SUSPENDED' | 'REVOKED';
  planCode: string;
  planName: string;
  trialExpiresAt: string | null;
  gracePeriodEndsAt: string | null;
  paidExpiresAt: string | null;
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
