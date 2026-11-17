package com.footwear.saas.common.exception;

public class ActivationLockoutException extends RuntimeException {

    public ActivationLockoutException(String message) {
        super(message);
    }
}

