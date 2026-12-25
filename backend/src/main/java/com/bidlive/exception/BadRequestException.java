package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class BadRequestException extends BidLiveException {
    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
