package com.footwear.saas.common.exception;

public class ResourceConflictException extends IllegalArgumentException {
    public ResourceConflictException(String message) {
        super(message);
    }
}
