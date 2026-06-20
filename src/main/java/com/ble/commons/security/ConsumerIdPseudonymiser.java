package com.ble.commons.security;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tenant-scoped HMAC pseudonymiser for {@code consumerId} — DPIA R1 mitigation
 * (re-identification risk from BLE proximity patterns).
 *
 * <p>Cross-tenant correlation is impossible: the pseudonym for the same plain
 * {@code consumerId} differs per tenant because the HMAC key is derived from
 * {@code (masterSalt, tenantId)}.
 *
 * <p>Algorithm (HKDF-style two-stage HMAC-SHA256 — RFC 5869 Extract+single-block):
 * <pre>
 *   tenantKey = HMAC-SHA256(masterSalt, tenantId.toString())
 *   pseudo    = Base64URL_NO_PAD(HMAC-SHA256(tenantKey, consumerId))
 * </pre>
 *
 * <p>Master salt is read from env var {@code TERRIO_CONSUMER_ID_MASTER_SALT}
 * (Base64-encoded; min 32 bytes after decode). The bean fails fast at startup
 * if the salt is missing, malformed, or shorter than 32 bytes.
 *
 * <p>Tenant key cache is unbounded {@link ConcurrentHashMap} — production tenant
 * count is in the low hundreds; bounding is unnecessary and would invalidate the
 * O(1) hot-path guarantee.
 *
 * <p>This is the canonical implementation, centralised in
 * {@code terrio-platform-commons} (Task #356). Quarkus services inject it as a
 * CDI {@code @ApplicationScoped} bean; the package-private test constructor
 * accepts raw salt bytes for unit testing without bootstrapping the config layer.
 * The algorithm is byte-for-byte identical to the per-service copies it replaces —
 * pseudonyms remain stable across the migration.
 */
@ApplicationScoped
public class ConsumerIdPseudonymiser {

    static final String CONFIG_KEY = "terrio.consumer-id.master-salt";
    private static final String HMAC_ALGO = "HmacSHA256";
    private static final int MIN_SALT_BYTES = 32;

    @ConfigProperty(name = CONFIG_KEY)
    Optional<String> masterSaltB64;

    private byte[] masterSalt;
    private final Map<UUID, byte[]> tenantKeyCache = new ConcurrentHashMap<>();

    /** CDI no-arg constructor. */
    public ConsumerIdPseudonymiser() {}

    /**
     * Test-only constructor — accepts the raw salt bytes directly so unit
     * tests do not need to bootstrap the Quarkus config layer. Validates
     * length the same way {@link #init()} does.
     */
    ConsumerIdPseudonymiser(byte[] masterSalt) {
        if (masterSalt == null || masterSalt.length < MIN_SALT_BYTES) {
            throw new IllegalStateException(
                    CONFIG_KEY + " must be ≥ " + MIN_SALT_BYTES + " bytes (test ctor)");
        }
        this.masterSalt = masterSalt.clone();
    }

    @PostConstruct
    void init() {
        if (masterSalt != null) {
            return; // already initialised via test constructor
        }
        String b64 = masterSaltB64
                .filter(s -> !s.isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        CONFIG_KEY + " is required for DPIA R1 pseudonymisation — refusing to start"));
        try {
            masterSalt = Base64.getDecoder().decode(b64);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(CONFIG_KEY + " must be valid Base64", ex);
        }
        if (masterSalt.length < MIN_SALT_BYTES) {
            throw new IllegalStateException(
                    CONFIG_KEY + " must be ≥ " + MIN_SALT_BYTES
                            + " bytes after Base64 decode (got " + masterSalt.length + ")");
        }
    }

    /**
     * Returns the tenant-scoped pseudonym for the given plain {@code consumerId}.
     *
     * @param tenantId   non-null tenant UUID
     * @param consumerId plain consumer identifier; may be null when consent is absent
     * @return Base64URL no-padding HMAC-SHA256 (43 chars), or {@code null} when
     *         {@code consumerId} is null (consent-absent pass-through)
     */
    public String pseudonymise(UUID tenantId, String consumerId) {
        if (consumerId == null) {
            return null;
        }
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId must not be null");
        }
        byte[] tenantKey = tenantKeyCache.computeIfAbsent(tenantId, this::deriveTenantKey);
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(tenantKey, HMAC_ALGO));
            byte[] hash = mac.doFinal(consumerId.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable in JDK", ex);
        }
    }

    private byte[] deriveTenantKey(UUID tenantId) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(masterSalt, HMAC_ALGO));
            return mac.doFinal(tenantId.toString().getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable in JDK", ex);
        }
    }
}
