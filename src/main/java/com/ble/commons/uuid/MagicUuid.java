package com.ble.commons.uuid;

import java.util.UUID;

/**
 * Canonical home for the only magic UUID / sentinel string literals
 * permitted in production Java code across the Terrio fleet.
 *
 * Every other source file is forbidden from declaring these literals;
 * the Semgrep rule {@code terrio-no-magic-uuid} (shipped in this repo
 * under {@code semgrep-rules/no-magic-uuid.yml}) enforces that contract
 * and lists this file in its exclude paths.
 *
 * Reference: ADR-014 Magic UUID + Sprint delta closure (2026-05-02).
 */
public final class MagicUuid {

    private MagicUuid() {
    }

    /**
     * Nil UUID (RFC 4122). Used as a "no value" placeholder
     * in audit rows where a tenant cannot be resolved.
     */
    public static final String NIL_UUID = "00000000-0000-0000-0000-000000000000";

    /**
     * Bootstrap-tenant UUID. Reserved for the platform-level system tenant
     * created by the very first Flyway migration of every backend service.
     * Never used by a real customer tenant.
     */
    public static final String BOOTSTRAP_TENANT_UUID = "00000000-0000-0000-0000-000000000001";

    /**
     * Sentinel string bound to the Postgres GUC {@code app.current_tenant}
     * by the {@code RlsTenantBinder} when an authenticated principal carries
     * the {@code platform-admin} role. Row-Level-Security policies short-circuit
     * the tenant predicate when this value is present, exposing rows across
     * every tenant for read-only operational tasks (DPO export, support).
     *
     * Pattern used by the 5 strict-pattern services + permissive variant on
     * notification-service. See ADR-008 Multi-Tenant Postgres Sharding.
     */
    public static final String SUPER_ADMIN_BYPASS = "SUPER_ADMIN_BYPASS";

    /** Convenience: NIL_UUID as a {@link UUID} value. */
    public static UUID nilUuid() {
        return UUID.fromString(NIL_UUID);
    }

    /** Convenience: BOOTSTRAP_TENANT_UUID as a {@link UUID} value. */
    public static UUID bootstrapTenantUuid() {
        return UUID.fromString(BOOTSTRAP_TENANT_UUID);
    }
}
