package com.footwear.saas.modules.expense.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class ExpenseDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StoreExpenseDto {
        private Long id;
        private Long locationId;
        private String locationName;
        private String expenseNumber;
        private String category;
        private BigDecimal amount;
        private LocalDate expenseDate;
        private String paymentMethod;
        private String description;
        private String referenceNumber;
        private String recordedBy;
        private Instant createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateExpenseRequest {
        private Long locationId;
        @NotBlank(message = "Expense category is required")
        private String category; // RENT, UTILITIES, SALARIES, FREIGHT, MARKETING, MAINTENANCE, OTHER
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be positive")
        private BigDecimal amount;
        private LocalDate expenseDate;
        private String paymentMethod;
        @NotBlank(message = "Description is required")
        private String description;
        private String referenceNumber;
    }
}
