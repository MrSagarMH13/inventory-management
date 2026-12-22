package com.ablsoft.inventory.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Stable, framework independent paging envelope (Spring's Page JSON is not a contract). */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        String sortBy,
        String direction) {

    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> mapper, String sortBy, String direction) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), sortBy, direction);
    }
}
