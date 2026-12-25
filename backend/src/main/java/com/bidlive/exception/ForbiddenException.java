package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenException extends BidLiveException {
    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
