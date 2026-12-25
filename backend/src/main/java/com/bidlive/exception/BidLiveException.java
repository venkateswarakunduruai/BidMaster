package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class BidLiveException extends RuntimeException {
    private final HttpStatus status;

    public BidLiveException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
