package com.ble.commons.tracing;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import org.eclipse.microprofile.rest.client.ext.ClientHeadersFactory;

import java.util.UUID;

/**
 * MicroProfile REST Client headers factory — auto-propagates the three
 * fleet-wide propagation headers from the inbound request to outbound calls:
 *
 *   - Authorization      (JWT pass-through, S2S identity preservation)
 *   - X-Tenant-Id        (tenant scope continues across hops)
 *   - X-Request-Id       (correlation across the call graph; minted if absent)
 *
 * Wire on a REST client interface:
 *   @RegisterRestClient(configKey = "core-registry")
 *   @RegisterClientHeaders(PropagatingClientHeadersFactory.class)
 *   public interface CoreRegistryClient { ... }
 *
 * Replaces the per-client header-forwarding boilerplate observed across the
 * fleet pre-Sprint-gamma.
 */
@ApplicationScoped
public class PropagatingClientHeadersFactory implements ClientHeadersFactory {

    public static final String AUTHORIZATION = "Authorization";
    public static final String TENANT_ID = "X-Tenant-Id";
    public static final String REQUEST_ID = CorrelationIdFilter.REQUEST_ID_HEADER;

    @Override
    public MultivaluedMap<String, String> update(
            MultivaluedMap<String, String> incomingHeaders,
            MultivaluedMap<String, String> outgoingHeaders) {

        MultivaluedMap<String, String> result = new MultivaluedHashMap<>(outgoingHeaders);

        copyIfPresent(incomingHeaders, result, AUTHORIZATION);
        copyIfPresent(incomingHeaders, result, TENANT_ID);

        // Mint a correlation ID if upstream did not propagate one. The same
        // header can never be empty downstream — that would defeat tracing.
        String reqId = first(incomingHeaders, REQUEST_ID);
        if (reqId == null || reqId.isBlank()) {
            reqId = UUID.randomUUID().toString();
        }
        result.putSingle(REQUEST_ID, reqId);

        return result;
    }

    private static void copyIfPresent(MultivaluedMap<String, String> src,
                                      MultivaluedMap<String, String> dst,
                                      String name) {
        String v = first(src, name);
        if (v != null && !v.isBlank()) {
            dst.putSingle(name, v);
        }
    }

    private static String first(MultivaluedMap<String, String> map, String name) {
        if (map == null) return null;
        var values = map.get(name);
        return (values == null || values.isEmpty()) ? null : values.get(0);
    }
}
