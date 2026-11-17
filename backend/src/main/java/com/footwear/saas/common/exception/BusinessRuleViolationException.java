package com.footwear.saas.common.exception;

public class BusinessRuleViolationException extends IllegalArgumentException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }

    public BusinessRuleViolationException(String message, Throwable cause) {
        super(message, cause);
    }
}

