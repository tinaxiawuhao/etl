package com.nxin.framework.exception;

public class RecordsNotMatchException extends RuntimeException {
    public RecordsNotMatchException() {
        super();
    }

    public RecordsNotMatchException(String message) {
        super(message);
    }
}
