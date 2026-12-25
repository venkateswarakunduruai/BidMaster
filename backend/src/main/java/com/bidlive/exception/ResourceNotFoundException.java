package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BidLiveException {
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
