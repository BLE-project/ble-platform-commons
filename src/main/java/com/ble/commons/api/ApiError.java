package com.ble.commons.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Platform-standard error response body — canonical shape for the entire Terrio fleet.
 * Reference: terrio-platform-spec/08_api_conventions.md.
 *
 * Wire shape:
 *   { "error": { "code": "...", "message": "...", "details": [...], "trace_id": "..." } }
 *
 * Ported from com.ble.identity.auth.ApiError under Sprint gamma. The trace_id field
 * preserves snake_case to match the existing wire contract.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(ErrorPayload error) {

    public static ApiError of(String code, String message) {
        return new ApiError(new ErrorPayload(code, message, null, null));
    }

    public static ApiError of(String code, String message, String traceId) {
        return new ApiError(new ErrorPayload(code, message, null, traceId));
    }

    public static ApiError of(String code, String message, List<FieldIssue> details, String traceId) {
        return new ApiError(new ErrorPayload(code, message, details, traceId));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorPayload(
            String code,
            String message,
            List<FieldIssue> details,
            @JsonProperty("trace_id") String traceId
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FieldIssue(String field, String issue) {}
}
