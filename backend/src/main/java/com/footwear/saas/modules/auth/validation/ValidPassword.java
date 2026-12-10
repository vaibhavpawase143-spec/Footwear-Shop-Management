package com.footwear.saas.modules.auth.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = PasswordConstraintValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {

    String message() default "Password does not satisfy complexity requirements (minimum 8 characters, uppercase, lowercase, number, and special character)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}

