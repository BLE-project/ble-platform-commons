package com.ble.commons.tenant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

/**
 * Binds the current tenant identifier to the Postgres session-local GUC
 * app.current_tenant, consumed by the Row-Level Security policies provisioned
 * in V*__enable_rls.sql across the fleet.
 *
 * Single canonical implementation replacing 4 duplicates pre-Sprint-gamma
 * (cashback-ledger, core-registry, gamification, identity-access).
 *
 * Composes with the I2 invariant (ledger append-only): RLS filters which
 * rows are visible per tenant; the append-only trigger blocks UPDATE/DELETE
 * on ledger_entries regardless of policy.
 *
 * Policy form expected on every tenant-scoped table:
 *   ALTER TABLE <t> ENABLE ROW LEVEL SECURITY;
 *   CREATE POLICY tenant_isolation ON <t>
 *     USING      (tenant_id::text = current_setting('app.current_tenant', true))
 *     WITH CHECK (tenant_id::text = current_setting('app.current_tenant', true));
 *
 * Cast tenant_id::text unifies UUID and TEXT typed identifiers across services.
 */
@ApplicationScoped
public class RlsTenantBinder {

    private final EntityManager em;

    public RlsTenantBinder(EntityManager em) {
        this.em = em;
    }

    /**
     * Must be invoked inside an existing transaction. Use Transactional.TxType.MANDATORY
     * to fail-fast if a caller forgets to wrap the call. The third argument true
     * to set_config makes the binding session-local (rolls back on tx end).
     */
    @Transactional(Transactional.TxType.MANDATORY)
    public void bind(String tenantId) {
        String value = (tenantId == null) ? "" : tenantId;
        em.createNativeQuery("SELECT set_config('app.current_tenant', ?1, true)")
                .setParameter(1, value)
                .getSingleResult();
    }
}
