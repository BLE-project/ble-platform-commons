package com.ble.commons.tracing;

import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;

import java.util.UUID;

/**
 * Correlation ID propagation — fleet-wide standard.
 *
 * Request phase:
 *   - If no X-Request-Id header is present, generate UUID v4 and inject it.
 *   - Stamp request start time for response-time calculation.
 *
 * Response phase:
 *   - Echo X-Request-Id on every response (facilitates log correlation).
 *   - Inject X-Response-Time: <ms>ms for client-side monitoring.
 *
 * Runs at Priorities.USER (default) — after authentication but before resource
 * method execution. Ported from terrio-api-gateway-bff CorrelationIdFilter
 * under Sprint gamma.
 */
@Provider
// Task #356 — opt-out gate (see TenantContextFilter). Default-on.
// Disable with: ble.commons.providers.enabled=false
@IfBuildProperty(name = "ble.commons.providers.enabled", stringValue = "true", enableIfMissing = true)
public class CorrelationIdFilter implements ContainerRequestFilter, ContainerResponseFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String RESPONSE_TIME_HEADER = "X-Response-Time";

    static final String START_TIME_PROP = "ble.request.start.ms";

    @Override
    public void filter(ContainerRequestContext ctx) {
        String requestId = ctx.getHeaderString(REQUEST_ID_HEADER);
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
            ctx.getHeaders().putSingle(REQUEST_ID_HEADER, requestId);
        }
        ctx.setProperty(START_TIME_PROP, System.currentTimeMillis());
    }

    @Override
    public void filter(ContainerRequestContext req, ContainerResponseContext res) {
        String requestId = req.getHeaderString(REQUEST_ID_HEADER);
        if (requestId != null && !requestId.isBlank()) {
            res.getHeaders().putSingle(REQUEST_ID_HEADER, requestId);
        }
        Object startObj = req.getProperty(START_TIME_PROP);
        if (startObj instanceof Long startMs) {
            res.getHeaders().putSingle(RESPONSE_TIME_HEADER,
                    (System.currentTimeMillis() - startMs) + "ms");
        }
    }
}
