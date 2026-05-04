package com.ble.commons.uuid;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MagicUuidTest {

    @Test
    void nilUuid_parsesToZeroValuedUuid() {
        UUID nil = MagicUuid.nilUuid();

        assertThat(nil.getMostSignificantBits()).isZero();
        assertThat(nil.getLeastSignificantBits()).isZero();
        assertThat(nil.toString()).isEqualTo(MagicUuid.NIL_UUID);
    }

    @Test
    void bootstrapTenantUuid_parsesToOneValuedUuid() {
        UUID bootstrap = MagicUuid.bootstrapTenantUuid();

        assertThat(bootstrap.getMostSignificantBits()).isZero();
        assertThat(bootstrap.getLeastSignificantBits()).isOne();
        assertThat(bootstrap.toString()).isEqualTo(MagicUuid.BOOTSTRAP_TENANT_UUID);
    }

    @Test
    void superAdminBypass_isExactSentinelString() {
        // The sentinel must match the literal expected by every RLS policy across
        // the fleet. Any drift here silently breaks platform-admin bypass.
        assertThat(MagicUuid.SUPER_ADMIN_BYPASS).isEqualTo("SUPER_ADMIN_BYPASS");
    }

    @Test
    void constants_areDistinctFromEachOther() {
        assertThat(MagicUuid.NIL_UUID).isNotEqualTo(MagicUuid.BOOTSTRAP_TENANT_UUID);
        assertThat(MagicUuid.SUPER_ADMIN_BYPASS).isNotEqualTo(MagicUuid.NIL_UUID);
    }
}
