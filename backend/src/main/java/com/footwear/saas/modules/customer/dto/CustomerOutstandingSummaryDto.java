package com.footwear.saas.modules.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerOutstandingSummaryDto {
    private long totalCustomers;
    private long customersWithOutstanding;
    private BigDecimal totalOutstandingBalance;
    private List<CustomerDto> topDebtors;
}

