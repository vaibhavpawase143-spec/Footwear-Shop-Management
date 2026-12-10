package com.footwear.saas.modules.purchase.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class PurchaseDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplierDto {
        private Long id;
        private String code;
        private String name;
        private String contactPerson;
        private String phone;
        private String email;
        private String gstin;
        private String address;
        private Boolean isActive;
        private BigDecimal currentPayableBalance;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveSupplierRequest {
        @NotBlank(message = "Supplier code is required")
        private String code;
        @NotBlank(message = "Supplier name is required")
        private String name;
        private String contactPerson;
        private String phone;
        private String email;
        private String gstin;
        private String address;
        private Boolean isActive;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PurchaseOrderItemDto {
        private Long id;
        private Long variantId;
        private String sku;
        private String productName;
        private String sizeValue;
        private String color;
        private Integer orderedQty;
        private Integer receivedQty;
        private BigDecimal unitCost;
        private BigDecimal gstRate;
        private BigDecimal lineTotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PurchaseOrderDto {
        private Long id;
        private String poNumber;
        private Long supplierId;
        private String supplierName;
        private Long locationId;
        private String locationName;
        private String status;
        private LocalDate orderDate;
        private LocalDate expectedDate;
        private BigDecimal subtotalAmount;
        private BigDecimal taxAmount;
        private BigDecimal totalAmount;
        private String notes;
        private String createdBy;
        private Instant createdAt;
        private List<PurchaseOrderItemDto> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreatePurchaseOrderItemRequest {
        @NotNull(message = "Variant ID is required")
        private Long variantId;
        @NotNull(message = "Ordered quantity is required")
        @Min(value = 1, message = "Ordered quantity must be at least 1")
        private Integer orderedQty;
        private BigDecimal unitCost;
        private BigDecimal gstRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreatePurchaseOrderRequest {
        @NotNull(message = "Supplier ID is required")
        private Long supplierId;
        private Long locationId;
        private String status; // DRAFT or ORDERED
        private LocalDate orderDate;
        private LocalDate expectedDate;
        private String notes;
        @NotEmpty(message = "At least one item is required")
        @Valid
        private List<CreatePurchaseOrderItemRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GrnItemDto {
        private Long id;
        private Long poItemId;
        private Long variantId;
        private String sku;
        private String productName;
        private Integer receivedQty;
        private BigDecimal unitCost;
        private BigDecimal lineTotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GrnDto {
        private Long id;
        private String grnNumber;
        private Long purchaseOrderId;
        private String poNumber;
        private Long supplierId;
        private String supplierName;
        private Long locationId;
        private String locationName;
        private String supplierInvoiceNumber;
        private LocalDate receivedDate;
        private BigDecimal totalAmount;
        private String notes;
        private String receivedBy;
        private Instant createdAt;
        private Long gstItcEntryId;
        private List<GrnItemDto> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReceiveGrnItemRequest {
        private Long poItemId;
        @NotNull(message = "Variant ID is required")
        private Long variantId;
        @NotNull(message = "Received quantity is required")
        @Min(value = 1, message = "Received quantity must be at least 1")
        private Integer receivedQty;
        private BigDecimal unitCost;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReceiveGrnRequest {
        private Long purchaseOrderId;
        private Long supplierId;
        private Long locationId;
        private String supplierInvoiceNumber;
        private LocalDate receivedDate;
        private String notes;
        private Boolean createDraftGstItc;
        @NotEmpty(message = "At least one GRN item is required")
        @Valid
        private List<ReceiveGrnItemRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplierLedgerEntryDto {
        private Long id;
        private Long supplierId;
        private Long grnId;
        private String entryType;
        private BigDecimal amount;
        private BigDecimal balanceBefore;
        private BigDecimal balanceAfter;
        private String paymentMethod;
        private String referenceNumber;
        private String notes;
        private String createdBy;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplierPaymentDto {
        private Long id;
        private String voucherNumber;
        private Long supplierId;
        private String supplierName;
        private Long grnId;
        private Long locationId;
        private BigDecimal amount;
        private String paymentMethod;
        private String transactionReference;
        private String notes;
        private String paidBy;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecordSupplierPaymentRequest {
        @NotNull(message = "Supplier ID is required")
        private Long supplierId;
        private Long grnId;
        private Long locationId;
        @NotNull(message = "Payment amount is required")
        private BigDecimal amount;
        @NotBlank(message = "Payment method is required")
        private String paymentMethod; // CASH, UPI, BANK_TRANSFER, CHEQUE
        private String transactionReference;
        private String notes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PurchaseReturnItemDto {
        private Long id;
        private Long variantId;
        private String sku;
        private String productName;
        private Integer returnQty;
        private BigDecimal unitCost;
        private BigDecimal lineTotal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PurchaseReturnDto {
        private Long id;
        private String returnNumber;
        private Long supplierId;
        private String supplierName;
        private Long grnId;
        private Long locationId;
        private String locationName;
        private LocalDate returnDate;
        private BigDecimal totalAmount;
        private String reason;
        private String createdBy;
        private Instant createdAt;
        private List<PurchaseReturnItemDto> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreatePurchaseReturnItemRequest {
        @NotNull(message = "Variant ID is required")
        private Long variantId;
        @NotNull(message = "Return quantity is required")
        @Min(value = 1, message = "Return quantity must be at least 1")
        private Integer returnQty;
        private BigDecimal unitCost;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreatePurchaseReturnRequest {
        @NotNull(message = "Supplier ID is required")
        private Long supplierId;
        private Long grnId;
        private Long locationId;
        private LocalDate returnDate;
        @NotBlank(message = "Return reason is required")
        private String reason;
        @NotEmpty(message = "At least one return item is required")
        @Valid
        private List<CreatePurchaseReturnItemRequest> items;
    }
}
