export interface BillCustomization {
  id: number;
  tenantId: string;
  templateName: string;
  logoUrl?: string | null;
  logoPosition: 'LEFT' | 'CENTER' | 'RIGHT';
  logoSize: 'SMALL' | 'MEDIUM' | 'LARGE';
  primaryColor: string;
  fontStyle: 'MODERN' | 'CLASSIC' | 'MONOSPACE';
  fontSize: 'SMALL' | 'MEDIUM' | 'LARGE';
  textAlignment: 'LEFT' | 'CENTER';
  headerMessage?: string | null;
  footerMessage?: string | null;
  thankYouMessage?: string | null;
  returnPolicyText?: string | null;
  showBrand: boolean;
  showArticleNumber: boolean;
  showSku: boolean;
  showSize: boolean;
  showColor: boolean;
  showCustomerDetails: boolean;
  showTaxBreakdown: boolean;
  showMrp: boolean;
  showDiscount: boolean;
  showReturnPolicy: boolean;
  qrPosition: 'TOP_RIGHT' | 'BOTTOM_CENTER' | 'BOTTOM_LEFT' | 'BOTTOM_RIGHT';
  qrSize: 'SMALL' | 'MEDIUM' | 'LARGE';
  qrCustomText?: string | null;
  defaultPaperSize: '58MM' | '80MM' | 'A4';
  updatedAt?: string;
}

export interface UpdateBillCustomizationRequest {
  templateName?: string;
  logoUrl?: string | null;
  logoPosition?: 'LEFT' | 'CENTER' | 'RIGHT';
  logoSize?: 'SMALL' | 'MEDIUM' | 'LARGE';
  primaryColor?: string;
  fontStyle?: 'MODERN' | 'CLASSIC' | 'MONOSPACE';
  fontSize?: 'SMALL' | 'MEDIUM' | 'LARGE';
  textAlignment?: 'LEFT' | 'CENTER';
  headerMessage?: string | null;
  footerMessage?: string | null;
  thankYouMessage?: string | null;
  returnPolicyText?: string | null;
  showBrand?: boolean;
  showArticleNumber?: boolean;
  showSku?: boolean;
  showSize?: boolean;
  showColor?: boolean;
  showCustomerDetails?: boolean;
  showTaxBreakdown?: boolean;
  showMrp?: boolean;
  showDiscount?: boolean;
  showReturnPolicy?: boolean;
  qrPosition?: 'TOP_RIGHT' | 'BOTTOM_CENTER' | 'BOTTOM_LEFT' | 'BOTTOM_RIGHT';
  qrSize?: 'SMALL' | 'MEDIUM' | 'LARGE';
  qrCustomText?: string | null;
  defaultPaperSize?: '58MM' | '80MM' | 'A4';
}

export interface LogoUploadResponse {
  logoUrl: string;
  fileName: string;
  fileSize: number;
  contentType: string;
}

