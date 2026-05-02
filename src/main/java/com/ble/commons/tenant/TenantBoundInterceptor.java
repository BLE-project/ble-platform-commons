package com.ble.commons.tenant;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import jakarta.ws.rs.ForbiddenException;
import org.jboss.logging.Logger;

/**
 * CDI interceptor that auto-binds the request-scoped TenantContext to the
 * Postgres GUC before the underlying method runs. Removes the per-service
 * boilerplate of explicit binder.bind(tenantContext.getTenantId()) calls.
 *
 * Activated by @TenantBound on the class or method.
 *
 * Failure mode:
 *   - TenantContext absent or blank: throws ForbiddenException — fail-closed,
 *     never silently bind to "" which would expose pre-Sprint-3 unscoped data.
 *
 * Priority APPLICATION + 10 ensures we run AFTER @Transactional (which
 * declares APPLICATION) so RlsTenantBinder.bind (Transactional.MANDATORY)
 * finds an active transaction.
 */
@Interceptor
@TenantBound
@Priority(Interceptor.Priority.APPLICATION + 10)
public class TenantBoundInterceptor {

    private static final Logger LOG = Logger.getLogger(TenantBoundInterceptor.class);

    @Inject
    TenantContext tenantContext;

    @Inject
    RlsTenantBinder binder;

    @AroundInvoke
    public Object bindAndProceed(InvocationContext ctx) throws Exception {
        if (!tenantContext.isPresent()) {
            LOG.warnf("@TenantBound invoked without bound tenant on %s.%s",
                    ctx.getMethod().getDeclaringClass().getSimpleName(),
                    ctx.getMethod().getName());
            throw new ForbiddenException("Tenant context required for this operation");
        }
        binder.bind(tenantContext.getTenantId());
        return ctx.proceed();
    }
}
