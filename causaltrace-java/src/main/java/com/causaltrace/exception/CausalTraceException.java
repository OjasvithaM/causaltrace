package com.causaltrace.exception;

public class CausalTraceException extends RuntimeException {
    public CausalTraceException(String message) {
        super(message);
    }

    public CausalTraceException(String message, Throwable cause) {
        super(message, cause);
    }
}
