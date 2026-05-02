package com.ble.commons.tenant;

import jakarta.enterprise.context.RequestScoped;

/**
 * Request-scoped bean holding the current tenant identifier. Populated by
 * TenantContextFilter from the X-Tenant-Id request header.
 *
 * Ported from com.ble.core.auth.TenantContext under Sprint gamma.
 */
@RequestScoped
public class TenantContext {

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public boolean isPresent() {
        return tenantId != null && !tenantId.isBlank();
    }

    public void clear() {
        this.tenantId = null;
    }
}
