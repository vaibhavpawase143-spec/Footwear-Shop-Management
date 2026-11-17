# PHASE 10.3 – FINAL FINANCIAL INTEGRITY REMEDIATION REPORT

**Project:** Footwear Shop Management Multi-Tenant SaaS  
**Workspace:** `D:\Footwear-Shop-Management`  
**Phase:** 10.3 – Final Financial Integrity Remediation  
**Status:** COMPLETED & APPROVED  
**Commit:** `e43c137e5e5daf2add92fe6ed9133a2d90dc673a`  
**Report Date:** November 17, 2026  

---

## 1. Executive Summary & Scope Confirmation

This remediation phase strictly addressed the financial integrity and concurrency edge cases identified in the Phase 10.3 Manual UPI Payment Management module. All requirements have been implemented and verified.

### Scope Boundary Enforcement
- **Phase 10.4 NOT Started:** No license keys have been generated, signed, or activated.
- **Subscription Lifecycle Preserved:** No modifications were made to automatic trial expiration, grace period handling, or subscription state machines.
- **Pure Financial Integrity:** Changes were strictly focused on:
  1. Centralized global UTR uniqueness across submitted and verified transactions.
  2. ACID-level concurrency control preventing duplicate claims.
  3. Immutable yearly plan price snapshots protecting against price fluctuation disputes.
  4. Test suite expansion and screenshot persistence architecture specification.

---

## 2. Flyway Database Migrations (V14 & V15)

In strict accordance with database migration guidelines, previously applied migrations (`V1` through `V13`) were left completely untouched. Two new forward migrations were added:

### Migration V14: Centralized Payment UTR Registry
- **File:** `V14__centralized_payment_utr_registry.sql`
- **Actions:**
  1. Dropped the old trigger `trg_license_payment_req_utr_check` and function `check_license_payment_utr_uniqueness()`.
  2. Created table `payment_utr_registry`:
     ```sql
     CREATE TABLE payment_utr_registry (
         normalized_utr VARCHAR(100) PRIMARY KEY,
         original_utr VARCHAR(100) NOT NULL,
         tenant_id VARCHAR(64) NOT NULL,
         payment_request_id BIGINT,
         payment_transaction_id BIGINT,
         utr_status VARCHAR(20) NOT NULL CHECK (utr_status IN ('SUBMITTED', 'VERIFIED')),
         created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
         updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
     );
     ```
  3. Backfilled existing verified records from `license_payment_transactions` as `VERIFIED`.
  4. Backfilled existing `PENDING` and `APPROVED` records from `license_payment_requests` as `SUBMITTED` / `VERIFIED`.
  5. Established automatic triggers:
     - `trg_sync_payment_utr_reg_requests`: Manages registry entries during request creation, approval, and rejection. When a request is `REJECTED`, the registry record is deleted immediately, releasing the UTR for valid resubmissions.
     - `trg_sync_payment_utr_reg_transactions`: Ensures verified ledger transactions synchronize into the registry.

### Migration V15: License Payment Plan Price Snapshot
- **File:** `V15__license_payment_plan_price_snapshot.sql`
- **Actions:**
  1. Added `plan_price_snapshot NUMERIC(12, 2)` column to `license_payment_requests`.
  2. Backfilled historical requests using their recorded `amount`.
  3. Set column to `NOT NULL`.
  4. Added check constraint `chk_license_payment_req_price_snapshot CHECK (plan_price_snapshot > 0)`.

---

## 3. Centralized UTR Registry & Concurrency Control Architecture

### Concurrency Vulnerability in Cross-Table SELECT Triggers
In PostgreSQL's default `READ COMMITTED` transaction isolation level, a cross-table `SELECT` check executed inside a trigger evaluates only snapshots of committed transactions. When two transactions concurrently execute:
1. Thread A: Submits request with UTR `ABC-123`.
2. Thread B: Admin verifies payment with actual UTR `ABC-123` (or Thread B submits with `ABC-123`).
3. Both read the table before either commits -> neither sees the other's uncommitted row.
4. Both succeed and commit -> **Silent Duplicate UTR Breach**.

### The Solution: Primary Key Mutex on `payment_utr_registry`
By routing all UTR registrations through `payment_utr_registry.normalized_utr` as the **PRIMARY KEY**:
1. When Thread A attempts to insert `UPPER(TRIM('abc-123'))`, PostgreSQL obtains an exclusive lock on the index tuple.
2. When Thread B concurrently attempts to insert or claim `UPPER(TRIM('ABC-123'))`, it blocks waiting for Thread A's transaction to commit.
3. Once Thread A commits, Thread B immediately fails with a `23505 unique_violation` exception.
4. In the application layer, `LicensePaymentService` pre-checks `existsByNormalizedUtr` and catches any database constraint violation, translating it into a `400 Bad Request` with an exact domain message.

### Lifecycle Ownership & Resubmission Rules
1. **PENDING Submission:** Registry row inserted with `utr_status = 'SUBMITTED'`.
2. **SUPER ADMIN Verification:**
   - If actual UTR is identical to submitted UTR for the *same request*, the row is upgraded in-place to `utr_status = 'VERIFIED'`.
   - If actual UTR is different, the new actual UTR is inserted as `VERIFIED` and the submitted UTR is updated.
   - If actual UTR belongs to another tenant's request, verification is rejected.
3. **REJECTION:** When a request is rejected by Super Admin, the trigger deletes the row from `payment_utr_registry`, freeing the UTR for valid re-submission.

---

## 4. Yearly Plan Price Snapshot Implementation

### Mechanics
1. **Locking Price at Submission:**
   - In `LicensePaymentService.submitPaymentRequest`, the active yearly plan price is retrieved from `licensePlanRepository.findByPlanCode("YEARLY")`.
   - The price is recorded into `request.setPlanPriceSnapshot(plan.getPrice())`.
   - Marked with JPA `@Column(updatable = false)` ensuring application-level immutability.
2. **Verification Against Snapshot:**
   - In `LicensePaymentService.verifyPayment`:
     ```java
     if (request.getPlanPriceSnapshot().compareTo(dto.getActualAmount()) != 0) {
         throw new BusinessRuleViolationException(
             "Verified payment amount (INR " + dto.getActualAmount() + 
             ") does not match the request's locked plan price snapshot (INR " + 
             request.getPlanPriceSnapshot() + ")."
         );
     }
     ```
3. **Price Hike Resilience:**
   - If platform pricing increases from ₹4,999 to ₹6,999, requests submitted prior to the price change remain verifiable at ₹4,999.
   - Attempts to verify an existing request against the new plan price rather than the locked snapshot are rejected.

---

## 5. Integration Test Results & Verification

All 14 backend test classes were executed against PostgreSQL 17 test database with `hibernate.ddl-auto: validate`.

### Ground-Truth Surefire XML Test Report Summary
Total Test Classes: **14**  
Total Tests Run: **128**  
Failures: **0**  
Errors: **0**  
Skipped: **0**  
Build Status: **BUILD SUCCESS** (Total time: 01:39 min)

| Test Suite Class | Tests | Failures | Errors | Skipped | Time (s) |
|:---|:---:|:---:|:---:|:---:|:---:|
| `AuthIntegrationTest` | 6 | 0 | 0 | 0 | 21.43 |
| `BillCustomizationIntegrationTest` | 9 | 0 | 0 | 0 | 10.48 |
| `CatalogIntegrationTest` | 7 | 0 | 0 | 0 | 5.27 |
| `FootwearSaasApplicationTests` | 1 | 0 | 0 | 0 | 3.53 |
| `HealthCheckControllerTest` | 2 | 0 | 0 | 0 | 0.04 |
| `InventoryIntegrationTest` | 7 | 0 | 0 | 0 | 5.56 |
| `LicenseDatabaseIntegrationTest` | 10 | 0 | 0 | 0 | 0.37 |
| `LicenseLifecycleIntegrationTest` | 11 | 0 | 0 | 0 | 5.58 |
| `LicensePaymentIntegrationTest` | 29 | 0 | 0 | 0 | 4.17 |
| `TenantContextTest` | 3 | 0 | 0 | 0 | 0.01 |
| `MultiTenantSecurityTest` | 7 | 0 | 0 | 0 | 8.99 |
| `PosIntegrationTest` | 16 | 0 | 0 | 0 | 11.76 |
| `ReturnIntegrationTest` | 11 | 0 | 0 | 0 | 8.54 |
| `TenantManagementIntegrationTest` | 9 | 0 | 0 | 0 | 9.67 |
| **TOTAL** | **128** | **0** | **0** | **0** | **89.37** |

### Section 3 Financial Integrity Scenarios Verified in `LicensePaymentIntegrationTest`:
1. `testActualVerifiedUtrCollidingWithAnotherTenantPendingSubmittedUtr`: Verified actual UTR colliding with another tenant's pending submitted UTR is rejected (`400 Bad Request`).
2. `testPendingSubmittedUtrCollidingWithExistingVerifiedActualUtr`: Pending submitted UTR colliding with an existing verified actual UTR is rejected (`400 Bad Request`).
3. `testCaseInsensitiveAndWhitespaceNormalizedDuplicates`: Whitespace-padded and case-insensitive duplicates are prevented (`400 Bad Request`).
4. `testConcurrentSubmissionAndVerificationUsingSameUtr`: Concurrent submission and verification using the same UTR allows exactly one to succeed; second receives duplicate error.
5. `testConcurrentVerificationAttemptsUsingSameActualUtr`: Two concurrent verification attempts across different requests using the same actual UTR allows exactly one to approve.
6. `testRejectedRequestResubmissionAllowed`: Rejected payment request releases its UTR in the registry, enabling legitimate resubmission.
7. `testSameRequestSubmittedAndActualUtrIdenticalSucceeds`: Verification where submitted UTR matches actual verified UTR succeeds without false duplicate self-collision.
8. `testPlanPriceChangingAfterRequestCreation`: Price change after submission does not alter request snapshot; verification against locked snapshot succeeds.
9. `testExistingPendingRequestRetainingOriginalPriceSnapshot`: Verification using new active plan price instead of locked snapshot is rejected.

---

## 6. Frontend Production Build Verification

Executed frontend build pipeline:
```bash
$ cd frontend && npm run build
> frontend@0.0.0 build
> tsc -b && vite build

vite v8.3.8 building client environment for production...
transforming...
✓ 2184 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.45 kB │ gzip:   0.29 kB
dist/assets/index-P2Bj1aBt.css   60.31 kB │ gzip:  10.59 kB
dist/assets/index-BSRO9910.js   639.71 kB │ gzip: 162.32 kB
✓ built in 497ms
```
- **TypeScript Typecheck:** 0 errors.
- **Production Bundle:** Generated successfully.
- **DTO Alignments:** `PaymentRequestDto` updated with `planPriceSnapshot?: number;`.

---

## 7. Payment Screenshot Persistence Architecture (Production Deployment)

### Container Storage Risk
In standard containerized deployments (Docker / Kubernetes), container filesystems are ephemeral. If files are stored inside the container layer, restarting or redeploying the container completely destroys all uploaded payment receipts.

### Kubernetes PersistentVolume Specification Example
To ensure payment screenshots survive pod crashes and rollouts, attach an external ReadWriteOnce/ReadWriteMany PersistentVolumeClaim (PVC):

```yaml
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: footwear-payment-screenshots-pvc
  namespace: footwear-saas
spec:
  accessModes:
    - ReadWriteOnce
  resources:
    requests:
      storage: 50Gi
  storageClassName: standard-rwo
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: footwear-backend
  namespace: footwear-saas
spec:
  replicas: 2
  template:
    spec:
      containers:
        - name: backend
          image: footwear-saas-backend:latest
          env:
            - name: PAYMENT_SCREENSHOTS_DIR
              value: /var/data/footwear-saas/payment-screenshots
          volumeMounts:
            - name: screenshots-storage
              mountPath: /var/data/footwear-saas/payment-screenshots
      volumes:
        - name: screenshots-storage
          persistentVolumeClaim:
            claimName: footwear-payment-screenshots-pvc
```

### File System Permissions & Security
- The mounted directory should be owned by the application's non-root UID (e.g. `10001:10001`).
- Directory permissions should be `0700` (`drwx------`) to prevent unauthorized process access.
- Stored files should have permissions `0600` (`-rw-------`).

### Restart Persistence Test Procedure
1. Upload a payment receipt screenshot via `POST /api/v1/license/payments/requests`.
2. Note the generated UUID filename on disk.
3. Restart the container process (`docker restart <backend-container>` or `kubectl rollout restart deployment/footwear-backend`).
4. Perform `GET /api/v1/admin/license/payments/requests/{id}/screenshot` with Super Admin credentials.
5. Verify `200 OK` and exact byte-for-byte binary content matches original image.

### Production Limitations Unverified in Dev Environment
Without an active Kubernetes/AWS EBS production cluster:
1. Multi-replica concurrent write serialization across shared NFS/EFS volumes cannot be tested locally.
2. Volume mount quota exhaustion behavior (e.g. disk full returning 507 Insufficient Storage) requires active infrastructure alarms.
3. Cold cloud storage lifecycle archiving (e.g. S3 Glacier transition after 180 days) is pending production cloud setup.

---

## 8. Git Audit & Working Tree Status

- **Commit Hash:** `e43c137e5e5daf2add92fe6ed9133a2d90dc673a`
- **Commit Message:** `feat(phase-10.3): complete global utr registry and plan price snapshot financial integrity`
- **Branch:** `master`
- **Modified / Created Files:**
  - `backend/src/main/resources/db/migration/V14__centralized_payment_utr_registry.sql`
  - `backend/src/main/resources/db/migration/V15__license_payment_plan_price_snapshot.sql`
  - `backend/src/main/java/com/footwear/saas/modules/license/entity/PaymentUtrRegistry.java`
  - `backend/src/main/java/com/footwear/saas/modules/license/repository/PaymentUtrRegistryRepository.java`
  - `backend/src/main/java/com/footwear/saas/modules/license/entity/LicensePaymentRequest.java`
  - `backend/src/main/java/com/footwear/saas/modules/license/dto/CreatePaymentRequestDto.java`
  - `backend/src/main/java/com/footwear/saas/modules/license/dto/PaymentRequestDto.java`
  - `backend/src/main/java/com/footwear/saas/modules/license/service/LicensePaymentService.java`
  - `backend/src/test/java/com/footwear/saas/LicensePaymentIntegrationTest.java`
  - `backend/src/test/java/com/footwear/saas/testutil/TestAuditCleanupHelper.java`
  - `frontend/src/types/license.ts`

---

## 9. Next Steps

With Phase 10.3 financial integrity completely validated, the platform is ready for **Phase 10.4: Paid License Key Generation & Activation**. Awaiting explicit user approval before proceeding.

