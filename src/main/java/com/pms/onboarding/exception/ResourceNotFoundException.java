package com.pms.onboarding.exception;

public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String resource, String id) {
        super("NOT_FOUND", "%s not found with id: %s".formatted(resource, id));
    }
}
