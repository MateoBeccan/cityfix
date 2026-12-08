package com.backend.cityfix.config;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class PageLimits {
    private PageLimits() {}

    public static PageRequest page(int page, int size, Sort sort) {
        if (page < 0 || page > 1000 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Paginación inválida");
        }
        return PageRequest.of(page, size, sort);
    }
}
