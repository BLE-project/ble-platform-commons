package com.ble.commons.tenant;

import com.ble.commons.api.ApiError;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;
import java.util.Optional;

/**
 * JAX-RS filter that reads the X-Tenant-Id header and stores it in
 * TenantContext. Returns 400 Bad Request if the header is absent on /v1/* paths
 * (configurable enforcement prefix).
 *
 * Configuration (application.properties):
 *   ble.commons.tenant.enforce-prefix=/v1/
 *   ble.commons.tenant.exempt-paths=/v1/beacons/resolve,/v1/federation/,/v1/feature-flags
 *
 * Ported from com.ble.core.auth.TenantContextFilter (canonical implementation
 * with whitelisted paths) and made parameterizable for fleet adoption.
 *
 * Priority: AUTHENTICATION — runs before application logic.
 */
@Provider
@ApplicationScoped
@Priority(Priorities.AUTHENTICATION)
// Task #356 — opt-out gate for partial adopters that only want one commons class
// (e.g. ConsumerIdPseudonymiser) and have their own request filters. Default-on
// (enableIfMissing=true) preserves behaviour for existing adopters (identity-access).
// Disable with: ble.commons.providers.enabled=false
@IfBuildProperty(name = "ble.commons.providers.enabled", stringValue = "true", enableIfMissing = true)
public class TenantContextFilter implements ContainerRequestFilter {

    public static final String TENANT_ID_HEADER = "X-Tenant-Id";

    @Inject
    TenantContext tenantContext;

    @Inject
    @ConfigProperty(name = "ble.commons.tenant.enforce-prefix", defaultValue = "v1/")
    String enforcePrefix;

    /**
     * Optional list — Quarkus 3.15 / SmallRye Config refuses to convert an
     * empty {@code defaultValue=""} into an empty {@code List<String>}, so the
     * property is modeled as {@link Optional} and consumers may omit it.
     */
    @Inject
    @ConfigProperty(name = "ble.commons.tenant.exempt-paths")
    Optional<List<String>> exemptPaths;

    @Override
    public void filter(ContainerRequestContext ctx) {
        String path = ctx.getUriInfo().getPath();
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        String enforce = enforcePrefix.startsWith("/") ? enforcePrefix : "/" + enforcePrefix;

        if (!normalizedPath.startsWith(enforce)) {
            return;
        }

        if (exemptPaths.isPresent()) {
            for (String exempt : exemptPaths.get()) {
                if (exempt == null || exempt.isBlank()) continue;
                String e = exempt.startsWith("/") ? exempt : "/" + exempt;
                if (normalizedPath.startsWith(e)) {
                    String optional = ctx.getHeaderString(TENANT_ID_HEADER);
                    if (optional != null && !optional.isBlank()) {
                        tenantContext.setTenantId(optional);
                    }
                    return;
                }
            }
        }

        String tenantId = ctx.getHeaderString(TENANT_ID_HEADER);
        if (tenantId == null || tenantId.isBlank()) {
            ctx.abortWith(Response
                    .status(Response.Status.BAD_REQUEST)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiError.of(
                            "MISSING_TENANT_ID",
                            "X-Tenant-Id header is required on " + enforce + "* requests"
                    ))
                    .build());
            return;
        }

        tenantContext.setTenantId(tenantId);
    }
}
