package com.ble.commons.api;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PagedResponseTest {

    @Test
    void empty_hasZeroTotalAndZeroPages() {
        PagedResponse<String> r = PagedResponse.empty(0, 20);

        assertThat(r.items()).isEmpty();
        assertThat(r.page()).isZero();
        assertThat(r.size()).isEqualTo(20);
        assertThat(r.total()).isZero();
        assertThat(r.totalPages()).isZero();
    }

    @Test
    void of_computesCeilDivForTotalPages() {
        PagedResponse<String> r = PagedResponse.of(List.of("a"), 0, 10, 100L);
        assertThat(r.totalPages()).isEqualTo(10);

        PagedResponse<String> r2 = PagedResponse.of(List.of("a"), 0, 10, 1L);
        assertThat(r2.totalPages()).isEqualTo(1);

        PagedResponse<String> r3 = PagedResponse.of(List.of("a"), 0, 10, 11L);
        assertThat(r3.totalPages()).isEqualTo(2);
    }

    @Test
    void of_zeroOrNegativeSize_yieldsZeroTotalPages() {
        PagedResponse<String> r = PagedResponse.of(List.of(), 0, 0, 99L);
        assertThat(r.totalPages()).isZero();
    }

    @Test
    void of_zeroTotal_yieldsZeroTotalPages() {
        PagedResponse<String> r = PagedResponse.of(List.of(), 0, 20, 0L);
        assertThat(r.totalPages()).isZero();
    }
}
