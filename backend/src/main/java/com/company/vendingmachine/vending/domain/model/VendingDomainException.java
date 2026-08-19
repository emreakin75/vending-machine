package com.company.vendingmachine.vending.domain.model;

import java.util.Objects;

public final class VendingDomainException extends RuntimeException {

    private final VendingErrorCode code;

    public VendingDomainException(VendingErrorCode code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "Error code cannot be null");
    }

    public VendingErrorCode code() {
        return code;
    }
}
