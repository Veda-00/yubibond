package com.yubi.bond.domain;

/** Thrown for any invalid or unsupported bond / pricing input. Maps to HTTP 400 in the API layer. */
public class InvalidBondException extends IllegalArgumentException {
    public InvalidBondException(String message) {
        super(message);
    }
}
