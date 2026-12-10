package com.footwear.saas.modules.locations.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

public class LocationDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationDto {
        private Long id;
        private String tenantId;
        private String code;
        private String name;
        private String locationType;
        private String address;
        private String city;
        private String state;
        private Boolean isDefault;
        private Boolean isActive;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateLocationRequest {
        @NotBlank(message = "Location code is required")
        private String code;

        @NotBlank(message = "Location name is required")
        private String name;

        @NotBlank(message = "Location type (STORE or WAREHOUSE) is required")
        private String locationType;

        private String address;
        private String city;
        private String state;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockTransferItemDto {
        private Long id;
        private Long variantId;
        private String sku;
        private String productName;
        private String sizeValue;
        private String color;
        private Integer quantity;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockTransferDto {
        private Long id;
        private String transferNumber;
        private Long sourceLocationId;
        private String sourceLocationName;
        private Long destinationLocationId;
        private String destinationLocationName;
        private String status;
        private String notes;
        private String createdBy;
        private Instant dispatchedAt;
        private Instant receivedAt;
        private Instant cancelledAt;
        private Instant createdAt;
        private List<StockTransferItemDto> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateStockTransferItemRequest {
        @NotNull(message = "Variant ID is required")
        private Long variantId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        private Integer quantity;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateStockTransferRequest {
        @NotNull(message = "Source location ID is required")
        private Long sourceLocationId;

        @NotNull(message = "Destination location ID is required")
        private Long destinationLocationId;

        private String notes;

        @NotEmpty(message = "At least one transfer item is required")
        @Valid
        private List<CreateStockTransferItemRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StaffLocationPermissionDto {
        private Long userId;
        private String username;
        private Long locationId;
        private String locationName;
        private Boolean canSell;
        private Boolean canManageInventory;
        private Boolean canViewReports;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockTransferSummaryDto {
        private String tenantId;
        private Long locationId;
        private long totalTransfers;
        private long pendingCount;
        private long inTransitCount;
        private long receivedCount;
        private long cancelledCount;
        private long pendingUnits;
        private long inTransitUnits;
        private long receivedUnits;
    }
}
