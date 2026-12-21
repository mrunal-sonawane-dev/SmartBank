package com.smartbank.web;

/** An error that is safe to show to the user, with the HTTP status to return. */
public class BankException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public final int status;

    public BankException(int status, String message) {
        super(message);
        this.status = status;
    }

    public BankException(String message) {
        this(400, message);
    }
}
