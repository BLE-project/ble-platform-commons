package com.ble.commons.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiErrorTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void of_codeAndMessage_omitsNulls() throws Exception {
        ApiError err = ApiError.of("VALIDATION_ERROR", "x");
        String json = mapper.writeValueAsString(err);

        assertThat(json).contains("\"code\":\"VALIDATION_ERROR\"");
        assertThat(json).contains("\"message\":\"x\"");
        // null trace_id and details must be omitted (NON_NULL inclusion)
        assertThat(json).doesNotContain("trace_id");
        assertThat(json).doesNotContain("details");
    }

    @Test
    void of_withTraceId_serializesSnakeCase() throws Exception {
        ApiError err = ApiError.of("FORBIDDEN", "no", "t-1");
        String json = mapper.writeValueAsString(err);

        // Wire contract requires snake_case
        assertThat(json).contains("\"trace_id\":\"t-1\"");
    }

    @Test
    void of_withDetails_serializesFieldIssues() throws Exception {
        ApiError err = ApiError.of(
                "VALIDATION_ERROR",
                "bad",
                List.of(new ApiError.FieldIssue("name", "required")),
                "t-2"
        );
        String json = mapper.writeValueAsString(err);

        assertThat(json).contains("\"field\":\"name\"");
        assertThat(json).contains("\"issue\":\"required\"");
    }
}
