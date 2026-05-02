package com.ble.commons.tenant;

import jakarta.interceptor.InterceptorBinding;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a CDI bean class or business method whose execution must run with the
 * current tenant bound to the Postgres GUC app.current_tenant. The
 * TenantBoundInterceptor invokes RlsTenantBinder.bind(tenantContext.getTenantId())
 * automatically before the wrapped invocation proceeds.
 *
 * Closes the ADR-008 Sprint 5+ follow-up item:
 *   "Wire automatic invocation of RlsTenantBinder.bind(...) via a CDI
 *    @TenantBound interceptor on @Transactional services so developers
 *    don't have to call it manually."
 *
 * Usage:
 *   @ApplicationScoped
 *   @Transactional
 *   @TenantBound
 *   public class MerchantService { ... }
 *
 * Pre-conditions:
 *   - The call must be inside a JAX-RS request scope so TenantContext can
 *     be injected (TenantContextFilter has run).
 *   - The call must be inside an active transaction (RlsTenantBinder requires
 *     Transactional.TxType.MANDATORY).
 */
@Inherited
@InterceptorBinding
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface TenantBound {
}
