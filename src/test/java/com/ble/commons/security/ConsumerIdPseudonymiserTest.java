package com.ble.commons.security;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ConsumerIdPseudonymiser} — DPIA R1 mitigation, canonical
 * commons implementation (Task #356).
 *
 * <p>Covers:
 * <ol>
 *   <li>HMAC determinism (same in → same out)</li>
 *   <li>Tenant isolation (same consumerId, different tenants → different pseudos)</li>
 *   <li>Known-answer vector (pins the exact byte output → guards against any
 *       accidental algorithm drift; pseudonyms must stay identical to the
 *       per-service copies this class replaces)</li>
 *   <li>Config fail-fast (missing/blank/malformed/short salt → IllegalStateException at init)</li>
 * </ol>
 *
 * <p>Plain JUnit5 — commons is a library with no Quarkus runtime, so the bean is
 * exercised through the package-private test constructor and direct field access
 * to {@code masterSaltB64}; the consuming services own the CDI wiring + the
 * {@code @QuarkusTest} integration path.
 */
class ConsumerIdPseudonymiserTest {

    private static final byte[] SALT_32 = randomBytes(32);
    private static final UUID TENANT_A = UUID.fromString("00000000-0000-0000-0000-000000000aaa");
    private static final UUID TENANT_B = UUID.fromString("00000000-0000-0000-0000-000000000bbb");

    private static byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return b;
    }

    // ── Known-answer vector: the algorithm contract is frozen ──────────────────

    @Test
    void pseudonymise_matchesKnownVector() {
        // Deterministic salt = bytes 0..31, so this asserts the exact output of
        // HMAC-SHA256 two-stage derivation. If this fails, the algorithm changed
        // and existing pseudonyms across the fleet would no longer match.
        byte[] salt = new byte[32];
        for (int i = 0; i < 32; i++) {
            salt[i] = (byte) i;
        }
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser(salt);

        String pseudo = p.pseudonymise(TENANT_A, "consumer-123");

        assertEquals("9742kxC-vqL5R_bIPw7nB38U0fyOLqJccZMquoI-6g4", pseudo,
                "Known-answer vector must stay frozen — pseudonyms must remain identical across the migration");
        assertEquals(43, pseudo.length(), "Base64URL no-pad of 32 HMAC bytes is exactly 43 chars");
    }

    // ── Determinism + tenant isolation ─────────────────────────────────────────

    @Test
    void pseudonymise_isDeterministic_forSameInput() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser(SALT_32);

        String first = p.pseudonymise(TENANT_A, "consumer-123");
        String second = p.pseudonymise(TENANT_A, "consumer-123");

        assertEquals(first, second, "HMAC must be deterministic for same (tenantId, consumerId)");
        assertEquals(43, first.length(), "Base64URL no-pad of 32 bytes is exactly 43 chars");
    }

    @Test
    void pseudonymise_differsAcrossTenants_forSameConsumerId() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser(SALT_32);

        String pseudoA = p.pseudonymise(TENANT_A, "consumer-shared");
        String pseudoB = p.pseudonymise(TENANT_B, "consumer-shared");

        assertNotEquals(pseudoA, pseudoB,
                "Cross-tenant correlation must be impossible: same consumerId in different tenants must produce different pseudonyms");
    }

    @Test
    void pseudonymise_passesThroughNullConsumerId() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser(SALT_32);

        assertNull(p.pseudonymise(TENANT_A, null),
                "null consumerId is the consent-absent signal — must pass through unchanged");
    }

    @Test
    void pseudonymise_rejectsNullTenantId() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser(SALT_32);

        assertThrows(IllegalArgumentException.class,
                () -> p.pseudonymise(null, "consumer-123"));
    }

    // ── Config fail-fast (init() branches, no CDI needed) ──────────────────────

    @Test
    void init_failsFast_whenSaltMissing() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser();
        p.masterSaltB64 = Optional.empty();

        assertThrows(IllegalStateException.class, p::init,
                "Missing salt must abort startup — fail-fast guarantee");
    }

    @Test
    void init_failsFast_whenSaltBlank() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser();
        p.masterSaltB64 = Optional.of("   ");

        assertThrows(IllegalStateException.class, p::init);
    }

    @Test
    void init_failsFast_whenSaltMalformedBase64() {
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser();
        p.masterSaltB64 = Optional.of("@@@-not-base64-@@@");

        assertThrows(IllegalStateException.class, p::init);
    }

    @Test
    void init_failsFast_whenSaltTooShort() {
        java.util.Base64.Encoder enc = java.util.Base64.getEncoder();
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser();
        p.masterSaltB64 = Optional.of(enc.encodeToString(randomBytes(16)));

        IllegalStateException ex = assertThrows(IllegalStateException.class, p::init);
        assertTrue(ex.getMessage().contains("32"));
    }

    @Test
    void init_succeeds_whenSaltExactly32Bytes() {
        java.util.Base64.Encoder enc = java.util.Base64.getEncoder();
        ConsumerIdPseudonymiser p = new ConsumerIdPseudonymiser();
        p.masterSaltB64 = Optional.of(enc.encodeToString(randomBytes(32)));

        assertDoesNotThrow(p::init);
        assertNotNull(p.pseudonymise(TENANT_A, "x"));
    }

    @Test
    void testCtor_rejectsShortSalt() {
        byte[] tooShort = randomBytes(16);
        assertThrows(IllegalStateException.class,
                () -> new ConsumerIdPseudonymiser(tooShort));
    }
}
