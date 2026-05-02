package com.ble.commons.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Canonical paginated response envelope.
 *
 * Wire shape:
 *   { "items":[...], "page":0, "size":20, "total":137, "total_pages":7 }
 *
 * Replaces the divergent shapes observed across the fleet pre-Sprint-gamma.
 * page is zero-based. total_pages = ceilDiv(total, size), 0 when total == 0.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PagedResponse<T>(
        List<T> items,
        int page,
        int size,
        long total,
        @JsonProperty("total_pages") int totalPages
) {

    public static <T> PagedResponse<T> of(List<T> items, int page, int size, long total) {
        int totalPages = (size <= 0 || total <= 0) ? 0 : (int) ((total + size - 1) / size);
        return new PagedResponse<>(items, page, size, total, totalPages);
    }

    public static <T> PagedResponse<T> empty(int page, int size) {
        return new PagedResponse<>(List.of(), page, size, 0L, 0);
    }
}
