package com.backend.cityfix.demo;

import com.backend.cityfix.config.ApiError;

final class DemoFailure extends RuntimeException {
    final ApiError error;
    final Long retryAfter;

    DemoFailure(ApiError error) {
        this(error, null);
    }

    DemoFailure(ApiError error, Long retryAfter) {
        super(error.name());
        this.error = error;
        this.retryAfter = retryAfter;
    }
}
