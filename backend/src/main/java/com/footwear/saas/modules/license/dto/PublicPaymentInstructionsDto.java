package com.footwear.saas.modules.license.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * @deprecated Use {@link PaymentInstructionsDto} instead. Retained for backwards compatibility.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@Deprecated
public class PublicPaymentInstructionsDto extends PaymentInstructionsDto {
}
