package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.dto.GstCalculationItemRequestDto;
import com.footwear.saas.modules.gst.dto.GstCalculationResultDto;
import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class GstCalculationService {

    private final GstRateManagementService rateManagementService;
    private final GstSettingsService settingsService;

    public GstCalculationResultDto calculateInvoiceGst(
            String tenantId,
            String buyerStateCode,
            List<GstCalculationItemRequestDto> items
    ) {
        ShopGstSetting shopSetting = settingsService.getEntityByTenantId(tenantId);
        String regType = shopSetting.getRegistrationType() != null ? shopSetting.getRegistrationType() : "UNREGISTERED";
        String shopState = shopSetting.getStateCode() != null ? shopSetting.getStateCode() : "27";

        String pos = (buyerStateCode != null && !buyerStateCode.isBlank()) ? buyerStateCode.trim() : shopState;
        boolean isInterState = !shopState.equalsIgnoreCase(pos);

        String invoiceType;
        if ("REGULAR".equalsIgnoreCase(regType)) {
            invoiceType = "TAX_INVOICE";
        } else if ("COMPOSITION".equalsIgnoreCase(regType)) {
            invoiceType = "BILL_OF_SUPPLY";
        } else {
            invoiceType = "NON_GST_INVOICE";
        }

        BigDecimal totalTaxable = BigDecimal.ZERO;
        BigDecimal totalCgst = BigDecimal.ZERO;
        BigDecimal totalSgst = BigDecimal.ZERO;
        BigDecimal totalIgst = BigDecimal.ZERO;
        BigDecimal totalTax = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;
        BigDecimal grandTotal = BigDecimal.ZERO;

        List<GstCalculationResultDto.ItemCalculation> calculatedItems = new ArrayList<>();

        if (items != null) {
            for (GstCalculationItemRequestDto item : items) {
                int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 1;
                BigDecimal unitPrice = item.getUnitPrice() != null ? item.getUnitPrice() : BigDecimal.ZERO;
                BigDecimal discount = item.getDiscountAmount() != null ? item.getDiscountAmount() : BigDecimal.ZERO;

                BigDecimal ratePercent;
                String hsnCode;

                if ("REGULAR".equalsIgnoreCase(regType)) {
                    ratePercent = rateManagementService.resolveEffectiveRate(tenantId, item.getProductId(), item.getCategoryId());
                    hsnCode = rateManagementService.resolveEffectiveHsn(tenantId, item.getProductId(), item.getCategoryId());
                } else {
                    ratePercent = BigDecimal.ZERO;
                    hsnCode = rateManagementService.resolveEffectiveHsn(tenantId, item.getProductId(), item.getCategoryId());
                }

                String calcMode = item.getCalculationModeOverride();
                if (calcMode == null || calcMode.isBlank()) {
                    calcMode = shopSetting.getTaxCalculationMode() != null ? shopSetting.getTaxCalculationMode() : "EXCLUSIVE";
                }

                BigDecimal gross = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal discountedGross = gross.subtract(discount).max(BigDecimal.ZERO);

                BigDecimal taxableValue;
                BigDecimal itemTax;
                BigDecimal lineTotal;

                if ("REGULAR".equalsIgnoreCase(regType) && ratePercent.compareTo(BigDecimal.ZERO) > 0) {
                    if ("INCLUSIVE".equalsIgnoreCase(calcMode)) {
                        BigDecimal divisor = BigDecimal.ONE.add(ratePercent.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
                        taxableValue = discountedGross.divide(divisor, 2, RoundingMode.HALF_UP);
                        itemTax = discountedGross.subtract(taxableValue).setScale(2, RoundingMode.HALF_UP);
                        lineTotal = discountedGross;
                    } else {
                        taxableValue = discountedGross.setScale(2, RoundingMode.HALF_UP);
                        itemTax = taxableValue.multiply(ratePercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                        lineTotal = taxableValue.add(itemTax).setScale(2, RoundingMode.HALF_UP);
                    }
                } else {
                    taxableValue = discountedGross.setScale(2, RoundingMode.HALF_UP);
                    itemTax = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    lineTotal = taxableValue;
                }

                BigDecimal cgstRate = BigDecimal.ZERO;
                BigDecimal cgstAmt = BigDecimal.ZERO;
                BigDecimal sgstRate = BigDecimal.ZERO;
                BigDecimal sgstAmt = BigDecimal.ZERO;
                BigDecimal igstRate = BigDecimal.ZERO;
                BigDecimal igstAmt = BigDecimal.ZERO;

                if (itemTax.compareTo(BigDecimal.ZERO) > 0) {
                    if (isInterState) {
                        igstRate = ratePercent;
                        igstAmt = itemTax;
                    } else {
                        cgstRate = ratePercent.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                        sgstRate = ratePercent.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                        cgstAmt = itemTax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                        sgstAmt = itemTax.subtract(cgstAmt);
                    }
                }

                calculatedItems.add(GstCalculationResultDto.ItemCalculation.builder()
                        .productId(item.getProductId())
                        .productName(item.getProductName())
                        .hsnCode(hsnCode)
                        .quantity(qty)
                        .unitPrice(unitPrice)
                        .discountAmount(discount)
                        .calculationMode(calcMode)
                        .ratePercentage(ratePercent)
                        .taxableValue(taxableValue)
                        .cgstRate(cgstRate)
                        .cgstAmount(cgstAmt)
                        .sgstRate(sgstRate)
                        .sgstAmount(sgstAmt)
                        .igstRate(igstRate)
                        .igstAmount(igstAmt)
                        .totalTax(itemTax)
                        .lineTotal(lineTotal)
                        .build());

                totalTaxable = totalTaxable.add(taxableValue);
                totalCgst = totalCgst.add(cgstAmt);
                totalSgst = totalSgst.add(sgstAmt);
                totalIgst = totalIgst.add(igstAmt);
                totalTax = totalTax.add(itemTax);
                totalDiscount = totalDiscount.add(discount);
                grandTotal = grandTotal.add(lineTotal);
            }
        }

        return GstCalculationResultDto.builder()
                .shopRegistrationType(regType)
                .invoiceType(invoiceType)
                .shopStateCode(shopState)
                .placeOfSupply(pos)
                .isInterState(isInterState)
                .isCompositionScheme("COMPOSITION".equalsIgnoreCase(regType))
                .compositionRate(shopSetting.getCompositionTaxRate())
                .totalTaxableAmount(totalTaxable.setScale(2, RoundingMode.HALF_UP))
                .totalCgstAmount(totalCgst.setScale(2, RoundingMode.HALF_UP))
                .totalSgstAmount(totalSgst.setScale(2, RoundingMode.HALF_UP))
                .totalIgstAmount(totalIgst.setScale(2, RoundingMode.HALF_UP))
                .totalTaxAmount(totalTax.setScale(2, RoundingMode.HALF_UP))
                .totalDiscountAmount(totalDiscount.setScale(2, RoundingMode.HALF_UP))
                .grandTotal(grandTotal.setScale(2, RoundingMode.HALF_UP))
                .items(calculatedItems)
                .build();
    }
}
