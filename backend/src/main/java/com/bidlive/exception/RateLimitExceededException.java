package com.bidlive.exception;

import org.springframework.http.HttpStatus;

public class RateLimitExceededException extends BidLiveException {
    public RateLimitExceededException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
