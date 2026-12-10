# PHASE 10.3 REMEDIATION REPORT: SECURITY & FINANCIAL INTEGRITY

**Project:** Footwear Shop Management Multi-Tenant SaaS  
**Phase:** 10.3 – Manual UPI Payment Management (Remediation)  
**Date:** November 17, 2026  
**Commit Hash:** `692950ceb9c15a415d59bc53d7d9433e05d9497b`  
**Phase Status:** REMEDIATED, TESTED & VERIFIED  

---

## 1. Executive Summary

This remediation report addresses the six security, verification, and financial integrity findings identified during review of the Phase 10.3 implementation. All issues have been thoroughly resolved through schema hardening (Flyway migration `V13`), code enhancements, strict API authorization enforcement, and integration testing.

As strictly required, **Phase 10.4 (Paid License Key Generation & Activation) was NOT started**. Payment verification records immutable ledger transactions and marks requests `APPROVED`, without activating licenses, altering expiry dates, or generating keys.

---

## 2. Detailed Findings & Resolutions

### Finding 1: Resolve Payment Instructions Authentication & Role Scoping
- **Issue:** Documentation and tests had ambiguity regarding whether `/api/v1/license/payments/instructions` was public or authenticated.
- **Resolution:**
  - Enforced strict authorization: `@PreAuthorize("hasAnyRole('SHOP_OWNER', 'SUPER_ADMIN')")`.
  - Unauthenticated requests are blocked by Spring Security with `401 Unauthorized`.
  - `STAFF` users receive `403 Forbidden` (no payment submission or instruction access).
  - Authenticated `SHOP_OWNER` and `SUPER_ADMIN` receive payment instructions and the `canSubmitPayment` readiness flag.
  - Renamed backend DTO to `PaymentInstructionsDto` (with a deprecated subclass `PublicPaymentInstructionsDto` for backwards compatibility).
  - Added explicit tests for unauthenticated (401), staff (403), shop owner (200), and super admin (200) access.

### Finding 2: Actual Payment Verification Workflow
- **Issue:** Verification previously trusted the Shop Owner's submitted amount and UTR without requiring the Super Admin to manually verify and record actual credited details.
- **Resolution:**
  - Updated `VerifyPaymentRequestDto` to require:
    - `actualAmount`: Must be positive, verified against the active yearly plan price. If credited amount differs or is partial, the admin rejects the request.
    - `actualTransactionReference`: Must be between 6 and 100 characters, normalized case-insensitively, and checked for global uniqueness.
    - `actualPaymentDate`: Must be past or present (future dates rejected).
    - `notes`: Optional verification notes.
  - Added `verified_amount`, `verified_transaction_reference`, and `verification_notes` columns to `license_payment_requests`.
  - Created ledger entries in `license_payment_transactions` with the verified actual values.
  - Updated Super Admin frontend verification dialog to present editable inputs for actual amount, actual UTR, actual credit date, and verification notes with bank-check warnings.

### Finding 3: Global UTR Uniqueness Enforcement
- **Issue:** UTR collisions could potentially occur across tenants, case variations, or between pending requests and completed ledger transactions.
- **Resolution:**
  - Applied new Flyway migration `V13__payment_verification_integrity_and_global_utr.sql`:
    - Replaced the active request index with a case-insensitive, trimmed index: `CREATE UNIQUE INDEX uk_license_payment_req_active_tx_ref ON license_payment_requests (UPPER(TRIM(transaction_reference))) WHERE payment_request_status IN ('PENDING', 'APPROVED')`.
    - Added global unique index on all verified transactions: `CREATE UNIQUE INDEX uk_license_payment_tx_global_utr ON license_payment_transactions (UPPER(TRIM(transaction_reference)))`.
    - Added a PostgreSQL trigger `trg_license_payment_req_utr_check` executing `check_license_payment_utr_uniqueness()` before insert or update of payment requests to block references already verified in `license_payment_transactions` (for other requests).
  - Normalized UTRs with `.trim().toUpperCase()` in all submission and verification services.
  - Added integration tests covering cross-tenant collisions, case-insensitive collisions, ledger-already-verified collisions, and 5-thread concurrent duplicate submissions (where exactly 1 succeeds and 4 fail).

### Finding 4: Payment Transaction Ledger Immutability
- **Issue:** Verified transactions in `license_payment_transactions` must be permanently immutable and protected from destructive updates/deletions.
- **Resolution:**
  - Marked all fields in `LicensePaymentTransaction` entity with `updatable = false` at JPA level.
  - Verified no PUT, POST, or DELETE endpoints exist for payment transactions in any controller.
  - Proved verification idempotency: subsequent attempts to verify an already approved request return `400 Bad Request` and create zero additional ledger rows.
  - Kept test cleanup utilities (`TestAuditCleanupHelper`) strictly in `src/test/java`, completely separated from production code.

### Finding 5: Screenshot Storage Production Safety
- **Issue:** Screenshot upload path was hardcoded, requiring externalized configuration for containerized / Kubernetes persistent volumes.
- **Resolution:**
  - Replaced hardcoded path with configurable property: `app.license.payment-screenshots-dir: ${PAYMENT_SCREENSHOTS_DIR:uploads/payment-screenshots}` in `application.yml`.
  - Documented `PAYMENT_SCREENSHOTS_DIR=/var/data/footwear-saas/payment-screenshots` in `backend/.env.example`.
  - Preserved security constraints: outside web root, UUID filenames, 5MB limit, MIME whitelist, and `ImageIO` image-decoding validation.
  - Preserved IDOR checks: tenant users can only access their own screenshots; Super Admin can access all.

### Finding 6: Suspended & Revoked Tenant Restrictions
- **Issue:** Tenants with suspended accounts or suspended/revoked licenses must not be able to bypass restrictions by submitting payment requests.
- **Resolution:**
  - Enhanced `LicensePaymentService.submitPaymentRequest` to check both:
    1. Tenant account status: `if ("SUSPENDED".equalsIgnoreCase(tenant.getStatus())) -> 403 Forbidden`
    2. Tenant license status: `if (licenseStatus == SUSPENDED || licenseStatus == REVOKED) -> 403 Forbidden`
  - In `getPaymentInstructions`, set `canSubmitPayment = false` with explanatory warning for suspended/revoked licenses.
  - Confirmed that `EXPIRED` and `GRACE_PERIOD` tenants can legitimately view instructions and submit renewal payments.
  - Proved that payment approval for an `EXPIRED` tenant records the transaction without reactivating or altering the license state (`licenseStatus` remains `EXPIRED`, `paidExpiresAt` remains `null`).

---

## 3. Exact Source Files Created & Modified

### Backend Created
1. `backend/src/main/resources/db/migration/V13__payment_verification_integrity_and_global_utr.sql`
2. `backend/src/main/java/com/footwear/saas/modules/license/dto/PaymentInstructionsDto.java`

### Backend Modified
1. `backend/.env.example` (documented `PAYMENT_SCREENSHOTS_DIR`)
2. `backend/src/main/resources/application.yml` (added `app.license.payment-screenshots-dir`)
3. `backend/src/main/java/com/footwear/saas/modules/license/entity/LicensePaymentRequest.java` (added verification snapshot fields)
4. `backend/src/main/java/com/footwear/saas/modules/license/entity/LicensePaymentTransaction.java` (added paymentDate, notes, marked all columns `updatable = false`)
5. `backend/src/main/java/com/footwear/saas/modules/license/repository/LicensePaymentRequestRepository.java` (added case-insensitive queries)
6. `backend/src/main/java/com/footwear/saas/modules/license/repository/LicensePaymentTransactionRepository.java` (added case-insensitive queries)
7. `backend/src/main/java/com/footwear/saas/modules/license/dto/VerifyPaymentRequestDto.java` (added actualAmount, actualTransactionReference, actualPaymentDate)
8. `backend/src/main/java/com/footwear/saas/modules/license/dto/PaymentRequestDto.java` (added verification snapshot fields)
9. `backend/src/main/java/com/footwear/saas/modules/license/dto/PublicPaymentInstructionsDto.java` (extended PaymentInstructionsDto)
10. `backend/src/main/java/com/footwear/saas/modules/license/service/LicensePaymentService.java` (implemented all finding resolutions)
11. `backend/src/main/java/com/footwear/saas/modules/license/controller/LicensePaymentController.java` (updated instructions return type)
12. `backend/src/main/java/com/footwear/saas/modules/license/controller/SuperAdminLicensePaymentController.java` (enforced validated verify DTO)
13. `backend/src/test/java/com/footwear/saas/LicensePaymentIntegrationTest.java` (expanded to 20 comprehensive tests)

### Frontend Modified
1. `frontend/src/types/license.ts` (added VerifyPaymentRequestDto, PaymentInstructionsDto, verified fields)
2. `frontend/src/api/license.ts` (updated verifyPaymentRequest and getPaymentInstructions signatures)
3. `frontend/src/components/SuperAdminPaymentManagement.tsx` (enhanced verification modal and verified detail badges)

---

## 4. Flyway Migration Details (`V13`)

File: `backend/src/main/resources/db/migration/V13__payment_verification_integrity_and_global_utr.sql`

```sql
-- 1. Enhance license_payment_requests with verification snapshot fields
ALTER TABLE license_payment_requests
    ADD COLUMN IF NOT EXISTS verified_amount NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS verified_transaction_reference VARCHAR(100),
    ADD COLUMN IF NOT EXISTS verification_notes VARCHAR(500);

-- Strengthen case-insensitive, trimmed uniqueness on active/approved payment requests
DROP INDEX IF EXISTS uk_license_payment_req_active_tx_ref;
CREATE UNIQUE INDEX uk_license_payment_req_active_tx_ref 
    ON license_payment_requests (UPPER(TRIM(transaction_reference))) 
    WHERE payment_request_status IN ('PENDING', 'APPROVED');

-- 2. Enhance license_payment_transactions with actual payment date and notes
ALTER TABLE license_payment_transactions
    ADD COLUMN IF NOT EXISTS payment_date DATE,
    ADD COLUMN IF NOT EXISTS notes VARCHAR(500);

UPDATE license_payment_transactions
SET payment_date = CURRENT_DATE
WHERE payment_date IS NULL;

-- Strengthen global uniqueness across all verified transactions (case-insensitive & trimmed)
CREATE UNIQUE INDEX IF NOT EXISTS uk_license_payment_tx_global_utr
    ON license_payment_transactions (UPPER(TRIM(transaction_reference)));

-- 3. Cross-Table Trigger: Prevent inserting or updating payment requests with already-verified transaction references
CREATE OR REPLACE FUNCTION check_license_payment_utr_uniqueness()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.payment_request_status IN ('PENDING', 'APPROVED') THEN
        IF EXISTS (
            SELECT 1 FROM license_payment_transactions 
            WHERE UPPER(TRIM(transaction_reference)) = UPPER(TRIM(NEW.transaction_reference))
              AND (license_payment_request_id IS NULL OR license_payment_request_id <> NEW.id)
        ) THEN
            RAISE EXCEPTION 'Transaction reference % has already been verified into a permanent ledger transaction for another request', NEW.transaction_reference
            USING ERRCODE = 'unique_violation';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_license_payment_req_utr_check ON license_payment_requests;
CREATE TRIGGER trg_license_payment_req_utr_check
    BEFORE INSERT OR UPDATE OF transaction_reference, payment_request_status
    ON license_payment_requests
    FOR EACH ROW
    EXECUTE FUNCTION check_license_payment_utr_uniqueness();
```

---

## 5. Final API Authorization Matrix

| Endpoint | Method | Allowed Roles | Unauthenticated | Staff Member | Shop Owner | Super Admin |
|---|---|---|---|---|---|---|
| `/api/v1/license/payments/instructions` | `GET` | `SHOP_OWNER`, `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `200 OK` | `200 OK` |
| `/api/v1/license/payments/requests` | `POST` | `SHOP_OWNER` | `401 Unauthorized` | `403 Forbidden` | `201 Created` | `403 Forbidden` |
| `/api/v1/license/payments/requests` | `GET` | `SHOP_OWNER` | `401 Unauthorized` | `403 Forbidden` | `200 OK` | `403 Forbidden` |
| `/api/v1/license/payments/requests/{id}/screenshot` | `GET` | `SHOP_OWNER`, `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `200 OK` (Own only) | `200 OK` (Any) |
| `/api/v1/admin/license/payments/config` | `GET` | `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `200 OK` |
| `/api/v1/admin/license/payments/config` | `PUT` | `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `200 OK` |
| `/api/v1/admin/license/payments/requests` | `GET` | `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `200 OK` |
| `/api/v1/admin/license/payments/requests/{id}/verify` | `POST` | `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `200 OK` |
| `/api/v1/admin/license/payments/requests/{id}/reject` | `POST` | `SUPER_ADMIN` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `200 OK` |

---

## 6. Surefire XML Ground-Truth Test Counts

Extracted directly from `backend/target/surefire-reports/TEST-*.xml` after running `mvn test`:

| Test Suite Class | Tests | Failures | Errors | Skipped | Execution Time (s) |
|---|---|---|---|---|---|
| `com.footwear.saas.AuthIntegrationTest` | 6 | 0 | 0 | 0 | 26.39 |
| `com.footwear.saas.BillCustomizationIntegrationTest` | 9 | 0 | 0 | 0 | 10.76 |
| `com.footwear.saas.CatalogIntegrationTest` | 7 | 0 | 0 | 0 | 5.57 |
| `com.footwear.saas.FootwearSaasApplicationTests` | 1 | 0 | 0 | 0 | 3.74 |
| `com.footwear.saas.HealthCheckControllerTest` | 2 | 0 | 0 | 0 | 0.05 |
| `com.footwear.saas.InventoryIntegrationTest` | 7 | 0 | 0 | 0 | 5.86 |
| `com.footwear.saas.LicenseDatabaseIntegrationTest` | 10 | 0 | 0 | 0 | 0.30 |
| `com.footwear.saas.LicenseLifecycleIntegrationTest` | 11 | 0 | 0 | 0 | 6.33 |
| `com.footwear.saas.LicensePaymentIntegrationTest` | **20** | 0 | 0 | 0 | 3.40 |
| `com.footwear.saas.multitenancy.TenantContextTest` | 3 | 0 | 0 | 0 | 0.01 |
| `com.footwear.saas.MultiTenantSecurityTest` | 7 | 0 | 0 | 0 | 12.67 |
| `com.footwear.saas.PosIntegrationTest` | 16 | 0 | 0 | 0 | 14.97 |
| `com.footwear.saas.ReturnIntegrationTest` | 11 | 0 | 0 | 0 | 9.28 |
| `com.footwear.saas.TenantManagementIntegrationTest` | 9 | 0 | 0 | 0 | 10.13 |
| **TOTALS** | **119** | **0** | **0** | **0** | **1m 55s** |

- Hibernate `hibernate.ddl-auto: validate` passed across all 13 migrations.

---

## 7. Frontend Production Build Status

Executed `tsc -b && vite build` in `frontend/`:
```
vite v8.3.8 building client environment for production...
transforming...
✓ 2184 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.45 kB │ gzip:   0.29 kB
dist/assets/index-P2Bj1aBt.css   60.31 kB │ gzip:  10.59 kB
dist/assets/index-BSRO9910.js   639.71 kB │ gzip: 162.32 kB
✓ built in 1.71s
```
**0 TypeScript errors, 0 build warnings.**

---

## 8. Remaining Production Deployment Considerations

1. **Persistent Volume for Screenshots:**  
   In containerized production (Docker / Kubernetes), map an external persistent volume (PVC) to `PAYMENT_SCREENSHOTS_DIR` (e.g. `/var/data/footwear-saas/payment-screenshots`) to prevent container teardown from erasing uploaded payment receipts.
2. **Strict Phase 10.4 Boundary:**  
   Phase 10.3 handles payment recording and approval only. License key generation, signature hashing, activation, and license expiry date extension are entirely decoupled and reserved for Phase 10.4.
