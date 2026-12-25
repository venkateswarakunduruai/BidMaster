package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends BidLiveException {
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
