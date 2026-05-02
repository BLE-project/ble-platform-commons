package com.ble.commons.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;

import java.time.Duration;

/**
 * Base class for per-service SLO metric registries. Wires the canonical
 * three-counter set (request count, error count, latency timer) via Micrometer
 * with a service-name tag so dashboards and alerting can roll-up by service.
 *
 * Usage:
 *   @ApplicationScoped
 *   public class CashbackSloMetrics extends SloMetrics {
 *       @Override protected String serviceName() { return "cashback-ledger"; }
 *   }
 *
 * Subclasses can call recordRequest() / recordError() / recordLatency(...)
 * from resources or services. Replaces the ad-hoc metric registrations
 * scattered across the fleet pre-Sprint-gamma.
 *
 * Metric names align with the SLO dashboards described in
 * terrio-observability and ADR-015 (SLO observability).
 */
public abstract class SloMetrics {

    public static final String METRIC_REQUESTS = "ble_service_requests_total";
    public static final String METRIC_ERRORS = "ble_service_errors_total";
    public static final String METRIC_LATENCY = "ble_service_latency_seconds";

    @Inject
    protected MeterRegistry registry;

    private Counter requests;
    private Counter errors;
    private Timer latency;

    /**
     * Stable service identifier used as the {@code service} metric tag.
     * Match the deployment artifactId where possible (e.g. "core-registry",
     * "cashback-ledger").
     */
    protected abstract String serviceName();

    @PostConstruct
    void init() {
        Tags tags = Tags.of("service", serviceName());
        this.requests = Counter.builder(METRIC_REQUESTS)
                .description("Total inbound requests handled by the service")
                .tags(tags)
                .register(registry);
        this.errors = Counter.builder(METRIC_ERRORS)
                .description("Total request failures (5xx + non-recovered exceptions)")
                .tags(tags)
                .register(registry);
        this.latency = Timer.builder(METRIC_LATENCY)
                .description("End-to-end request latency")
                .publishPercentileHistogram()
                .tags(tags)
                .register(registry);
    }

    public void recordRequest() {
        if (requests != null) requests.increment();
    }

    public void recordError() {
        if (errors != null) errors.increment();
    }

    public void recordLatency(Duration d) {
        if (latency != null && d != null) latency.record(d);
    }

    public Timer.Sample startTimer() {
        return Timer.start(registry);
    }

    public void stopTimer(Timer.Sample sample) {
        if (sample != null && latency != null) sample.stop(latency);
    }
}
