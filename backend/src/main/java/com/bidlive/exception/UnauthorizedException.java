package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends BidLiveException {
    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
