package com.ablsoft.inventory.exception;

public class ResourceNotFoundException extends ApplicationException {

    public ResourceNotFoundException(String resource, Object id) {
        super(ErrorCode.RESOURCE_NOT_FOUND, "%s '%s' was not found.".formatted(resource, id));
    }
}
