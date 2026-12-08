package com.backend.cityfix.dto;

import org.springframework.data.domain.Page;
import java.util.List;

public record PageView<T>(List<T> content, int number, int size, int numberOfElements, long totalElements,
                          int totalPages, boolean first, boolean last, boolean empty) {
    public static <T> PageView<T> from(Page<T> page) {
        return new PageView<>(page.getContent(), page.getNumber(), page.getSize(), page.getNumberOfElements(),
                page.getTotalElements(), page.getTotalPages(), page.isFirst(), page.isLast(), page.isEmpty());
    }
}
