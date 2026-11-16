# PHASE 10.3 IMPLEMENTATION REPORT: MANUAL UPI PAYMENT MANAGEMENT

**Project:** Footwear Shop Management Multi-Tenant SaaS  
**Date:** November 16, 2026  
**Commit Hash:** `b87d92118add8375d9d4ca8c25fd37f33655e504`  
**Phase Status:** COMPLETED & VERIFIED  

---

## 1. Executive Summary

Phase 10.3 establishes a secure, robust manual payment management workflow for subscription renewals in the Footwear Shop Management SaaS platform. It enables shop owners to view platform UPI/bank transfer instructions, submit payment requests with unique transaction references (UTR) and optional payment screenshots, and allows the platform Super Admin to inspect, verify, or reject submissions.

Crucially, in accordance with the project roadmap, **Phase 10.3 strictly separates payment verification from license activation**:
- Super Admin verification atomically creates an immutable ledger transaction record (`LicensePaymentTransaction`) and marks the request as `APPROVED`.
- Super Admin verification does **NOT** generate license keys, does **NOT** activate the license, and does **NOT** alter the tenant license expiry date (reserved strictly for Phase 10.4).
- Shop owners of expired or grace-period shops retain authenticated access to payment instructions and submission endpoints to renew their subscriptions.

---

## 2. Architecture Inspected & Maintained

Prior to development, the existing multi-tenant architecture was inspected:
- **Authentication & RBAC:** `JwtAuthenticationFilter`, `TenantContextHolder`, `TenantSuspensionFilter`, and Spring Security `@PreAuthorize` rules.
- **Tenant Isolation:** Tenant-scoped repositories, filter context, and database foreign keys enforcing separation across all tenant tables.
- **License Engine:** `TenantLicense`, `LicensePlan`, `LicenseAuditLog`, and `LicenseService` lifecycle state machine.
- **Database Schema:** Flyway migrations `V1` through `V11` with Hibernate configured in strict `ddl-auto: validate` mode.

---

## 3. Database Migration Details (`V12`)

Migration file: `backend/src/main/resources/db/migration/V12__license_manual_payment_management.sql`

### 3.1. Platform Payment Configurations Table (`platform_payment_configs`)
Stores the platform owner's payment instructions and UPI configuration:
```sql
CREATE TABLE platform_payment_configs (
    id UUID PRIMARY KEY,
    upi_id VARCHAR(100) NOT NULL,
    account_holder_name VARCHAR(100) NOT NULL,
    bank_account_number VARCHAR(50),
    ifsc_code VARCHAR(20),
    bank_name VARCHAR(100),
    payment_instructions TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 3.2. Schema Enhancements to `license_payment_requests`
Altered `license_payment_requests` to support manual UPI workflows:
- `payment_app VARCHAR(50) NOT NULL DEFAULT 'OTHER'`
- `payment_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
- `screenshot_path VARCHAR(500)`
- `remarks VARCHAR(500)`
- Added check constraint `chk_license_payment_req_app` restricting values to:
  `'GPAY', 'PHONEPE', 'PAYTM', 'BHIM', 'BANK_TRANSFER', 'OTHER'`.
- Added partial unique index `uk_license_payment_req_active_tx_ref`:
  ```sql
  CREATE UNIQUE INDEX uk_license_payment_req_active_tx_ref
      ON license_payment_requests (transaction_reference)
      WHERE payment_request_status IN ('PENDING', 'APPROVED');
  ```
  This guarantees that duplicate UTRs cannot be submitted while a request is active or approved, while allowing resubmission if a request was previously rejected.

---

## 4. REST API Endpoints & RBAC Matrix

| Endpoint | Method | Security / Role | Purpose |
|---|---|---|---|
| `/api/v1/license/payments/instructions` | `GET` | Authenticated (Any Role) | Public platform UPI details, yearly subscription fee, instructions, and `canSubmitPayment` readiness flag |
| `/api/v1/license/payments/requests` | `POST` | `SHOP_OWNER` only | Submit payment request (supports JSON and Multipart form with file upload) |
| `/api/v1/license/payments/requests` | `GET` | `SHOP_OWNER` only | List tenant's own historical payment requests |
| `/api/v1/license/payments/requests/{id}/screenshot` | `GET` | `SHOP_OWNER`, `SUPER_ADMIN` | Stream payment screenshot (secured with tenant IDOR check) |
| `/api/v1/admin/license/payments/config` | `GET` | `SUPER_ADMIN` only | Retrieve platform payment settings and yearly price |
| `/api/v1/admin/license/payments/config` | `PUT` | `SUPER_ADMIN` only | Update platform payment settings and yearly subscription price |
| `/api/v1/admin/license/payments/requests` | `GET` | `SUPER_ADMIN` only | Search and filter payment requests across all tenants |
| `/api/v1/admin/license/payments/requests/{id}/verify` | `POST` | `SUPER_ADMIN` only | Verify payment: marks request `APPROVED`, writes immutable ledger transaction, logs audit |
| `/api/v1/admin/license/payments/requests/{id}/reject` | `POST` | `SUPER_ADMIN` only | Reject payment: marks request `REJECTED` with mandatory rejection reason, logs audit |

---

## 5. Security & File Storage Implementation

### 5.1. File Storage Location
Screenshots are stored outside the public web root in `uploads/payment-screenshots` (configurable via `app.upload.dir`).

### 5.2. File Validation & Anti-Tampering
- **Filename Sanitization:** Files are stored with random UUIDs (`UUID.randomUUID().toString() + extension`), discarding user-supplied file names to eliminate directory traversal attacks.
- **MIME & Extension Whitelisting:** Only `image/jpeg`, `image/png`, and `image/webp` (with extensions `.jpg`, `.jpeg`, `.png`, `.webp`) are accepted.
- **File Size Limit:** Capped at 5 MB.
- **Magic Bytes / Image Decoding:** The backend validates file integrity using `ImageIO.read(...)`. Corrupted files, HTML polyglots, or disguised executables are rejected with `400 Bad Request`.

### 5.3. IDOR Prevention on Screenshot Retrieval
The screenshot streaming endpoint enforces:
- `SUPER_ADMIN`: Authorized to view any tenant screenshot.
- `SHOP_OWNER`: Strictly limited to requests belonging to `TenantContextHolder.getTenantId()`. Any cross-tenant attempt receives `403 Forbidden`.

---

## 6. Shop Owner & Super Admin Workflows

### 6.1. Shop Owner Payment Submission
1. Navigates to **Subscription & Payments** tab on the dashboard.
2. Views the platform's UPI ID (`footwear-saas@upi`), Account Holder Name, Bank Account, IFSC, and current yearly fee.
3. Convenient one-click copy buttons copy UPI ID and Bank Details to the clipboard.
4. If the Super Admin has not set the yearly plan price (`price == null || price <= 0`), the submission form is cleanly disabled with a message: *"Subscription pricing is currently being configured by the platform administrator. Please check back shortly."*
5. Fills in: Payment App (`GPAY`, `PHONEPE`, `PAYTM`, `BANK_TRANSFER`, etc.), UTR / Transaction Reference (min 6 characters), Payment Date/Time, Remarks, and an optional screenshot.
6. The system checks for duplicate UTRs across pending/approved requests and completed ledger transactions.
7. Displays real-time submission status, badge (`PENDING`, `APPROVED`, `REJECTED`), and review notes.

### 6.2. Super Admin Payment Verification & Ledger Recording
1. Navigates to **License Payments & Pricing** tab on the Super Admin dashboard.
2. Filter requests by status (`ALL`, `PENDING`, `APPROVED`, `REJECTED`) or search by Shop Name, Tenant ID, or UTR.
3. Inspects the payment date, amount, app, UTR, remarks, and clicks to inspect the uploaded screenshot modal.
4. **Verification Action:**
   - Super Admin clicks **Verify Payment** and enters optional verification notes.
   - Atomically updates `LicensePaymentRequest` status to `APPROVED`, setting `verifiedByUserId` and `verifiedAt`.
   - Creates a new record in `license_payment_transactions` recording `transactionReference`, `amount`, `paymentMethod: UPI`, and `status: SUCCESS`.
   - Records an immutable audit log entry in `license_audit_logs` (`action = PAYMENT_APPROVED`).
   - **Crucial Rule:** Does NOT activate license, does NOT generate keys, does NOT alter license expiry date.
5. **Rejection Action:**
   - Super Admin clicks **Reject Payment** and provides a mandatory rejection reason.
   - Updates `LicensePaymentRequest` status to `REJECTED` with `rejectionReason`.
   - Records an immutable audit log entry (`action = PAYMENT_REJECTED`).
   - The shop owner is immediately able to view the rejection reason and re-submit with the corrected details or new UTR.

---

## 7. License Lifecycle & Tenant Isolation Guarantees

1. **Renewal Access for Expired Tenants:**
   - Tenants in `GRACE_PERIOD` or `EXPIRED` status can log in and reach `/api/v1/license/payments/*`.
   - POS, Inventory, and Sales endpoints remain blocked by `TenantSuspensionFilter`, while license payment endpoints are explicitly accessible.
2. **Strict Tenant Scoping:**
   - `TenantContextHolder` is populated on every request.
   - All payment queries made by shop owners automatically scope to the authenticated `tenant_id`.
   - Duplicate reference validation checks both tenant scope and cross-tenant uniqueness on active UTRs.

---

## 8. Automated Test Suite Results

### 8.1. Phase 10.3 Integration Tests (`LicensePaymentIntegrationTest`)
A comprehensive test suite with 9 scenarios was added:
1. `testPublicPaymentInstructions`: Confirms public UPI instructions and pricing availability without authentication.
2. `testShopOwnerSubmitPaymentRequest_Json`: Validates JSON payment submission, default status `PENDING`, and plan details.
3. `testShopOwnerSubmitPaymentRequest_MultipartWithImage`: Validates multipart file upload, storage, and image validation.
4. `testStaffCannotSubmitPaymentRequest`: Ensures `STAFF` role receives `403 Forbidden`.
5. `testDuplicateTransactionReferenceRejected`: Ensures duplicate active UTR is rejected with `400 Bad Request`.
6. `testExpiredTenantCanSubmitRenewalPayment`: Validates that expired tenants can submit renewal requests.
7. `testSuperAdminUpdatePaymentConfig`: Verifies Super Admin can update platform UPI and yearly subscription price.
8. `testSuperAdminVerifyPayment`: Verifies atomic request approval, ledger transaction creation, audit log writing, and confirms license state remains untouched.
9. `testSuperAdminRejectPayment`: Verifies rejection with mandatory reason and audit recording.

### 8.2. Full Test Suite Execution Summary
Running `mvn test` in `D:\Footwear-Shop-Management\backend`:
```
[INFO] Results:
[INFO]
[INFO] Tests run: 108, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:23 min
```

Breakdown of tests:
- `LicensePaymentIntegrationTest`: 9 tests
- `LicenseLifecycleIntegrationTest`: 11 tests
- `LicenseDatabaseIntegrationTest`: 8 tests
- `LicenseAuditLogImmutabilityTest`: 5 tests
- Existing Phases 1–9 Tests (Auth, Tenant, Product, POS, Returns, Invoices, Print Templates): 75 tests
- **Total:** **108 tests passing (100% success rate)**.

---

## 9. Frontend Production Build Verification

Executed `npm run build` (`tsc -b && vite build`) in `D:\Footwear-Shop-Management\frontend`:
```
vite v6.2.0 building for production...
transforming...
✓ 1989 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.89 kB │ gzip:   0.44 kB
dist/assets/index-D7U6v6hB.css   40.23 kB │ gzip:   7.51 kB
dist/assets/index-BMtJb12x.js   563.85 kB │ gzip: 167.32 kB
✓ built in 653ms
```
**0 TypeScript errors, 0 build warnings, 0 failed modules.**

---

## 10. Files Created and Modified

### Backend Created
1. `backend/src/main/resources/db/migration/V12__license_manual_payment_management.sql`
2. `backend/src/main/java/com/footwear/saas/modules/license/entity/PlatformPaymentConfig.java`
3. `backend/src/main/java/com/footwear/saas/modules/license/repository/PlatformPaymentConfigRepository.java`
4. `backend/src/main/java/com/footwear/saas/modules/license/dto/PlatformPaymentConfigDto.java`
5. `backend/src/main/java/com/footwear/saas/modules/license/dto/PublicPaymentInstructionsDto.java`
6. `backend/src/main/java/com/footwear/saas/modules/license/dto/CreatePaymentRequestDto.java`
7. `backend/src/main/java/com/footwear/saas/modules/license/dto/PaymentRequestDto.java`
8. `backend/src/main/java/com/footwear/saas/modules/license/dto/VerifyPaymentRequestDto.java`
9. `backend/src/main/java/com/footwear/saas/modules/license/dto/RejectPaymentRequestDto.java`
10. `backend/src/main/java/com/footwear/saas/modules/license/service/LicensePaymentService.java`
11. `backend/src/main/java/com/footwear/saas/modules/license/controller/LicensePaymentController.java`
12. `backend/src/main/java/com/footwear/saas/modules/license/controller/SuperAdminLicensePaymentController.java`
13. `backend/src/test/java/com/footwear/saas/LicensePaymentIntegrationTest.java`

### Backend Modified
1. `backend/src/main/java/com/footwear/saas/modules/license/entity/LicensePaymentRequest.java` (added UPI fields and audit columns)
2. `backend/src/main/java/com/footwear/saas/modules/license/repository/LicensePaymentRequestRepository.java` (added existence queries & specification execution)
3. `backend/src/main/java/com/footwear/saas/modules/license/repository/LicensePaymentTransactionRepository.java` (added lookup by request ID)
4. `backend/src/test/java/com/footwear/saas/LicenseLifecycleIntegrationTest.java` (added payment teardown cleanup)
5. `backend/src/test/java/com/footwear/saas/testutil/TestAuditCleanupHelper.java` (added test payment cleanup helper)
6. `.gitignore` (added `uploads/` and `backend/uploads/`)

### Frontend Created
1. `frontend/src/types/license.ts` (TypeScript interfaces for payment requests and configs)
2. `frontend/src/api/license.ts` (API client integration)
3. `frontend/src/components/ShopOwnerLicensePayment.tsx` (Shop Owner subscription & payment UI)
4. `frontend/src/components/SuperAdminPaymentManagement.tsx` (Super Admin payment inspection & config UI)

### Frontend Modified
1. `frontend/src/types/index.ts` (re-exported license types)
2. `frontend/src/components/ShopOwnerDashboard.tsx` (added Subscription & Payments navigation tab)
3. `frontend/src/components/SuperAdminDashboard.tsx` (added License Payments & Pricing sub-tab)

---

## 11. Strict Separation Confirmation for Phase 10.4

As strictly requested in the project plan:
- **Phase 10.4 (Manual Paid License Key Generation & Activation)** is **NOT STARTED**.
- Payment verification in Phase 10.3 only records ledger transactions and approves the payment request.
- No license keys are generated or activated in this phase.
- All code is committed to Git (`b87d92118add8375d9d4ca8c25fd37f33655e504`) and ready for user review.
