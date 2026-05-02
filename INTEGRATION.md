# Integrating terrio-platform-commons into a backend service

This is the per-service migration runbook. Run it once per consuming service.

## 1. Add the Maven dependency

In the service `pom.xml`:

```xml
<dependency>
  <groupId>com.ble</groupId>
  <artifactId>terrio-platform-commons</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## 2. Index the JAR for Quarkus Arc

In `src/main/resources/application.properties`:

```properties
quarkus.index-dependency.commons.group-id=com.ble
quarkus.index-dependency.commons.artifact-id=terrio-platform-commons
```

This lets Quarkus discover the `@Provider` filters / mappers, the `@TenantBound` interceptor declared in the jar's `META-INF/beans.xml`, and CDI beans like `TenantContext`.

## 3. Delete the per-service duplicates

Sweep these classes; if they exist in your service, delete them:

| Per-service class | Replaced by |
|---|---|
| `com.ble.<svc>.auth.ApiError` | `com.ble.commons.api.ApiError` |
| `com.ble.<svc>.auth.GlobalExceptionMapper` | `com.ble.commons.api.GlobalExceptionMapper` |
| `com.ble.<svc>.auth.TenantContext` | `com.ble.commons.tenant.TenantContext` |
| `com.ble.<svc>.auth.TenantContextFilter` | `com.ble.commons.tenant.TenantContextFilter` |
| `com.ble.<svc>.auth.RlsTenantBinder` | `com.ble.commons.tenant.RlsTenantBinder` |
| `com.ble.<svc>.transform.CorrelationIdFilter` (gateway-bff) | `com.ble.commons.tracing.CorrelationIdFilter` |
| inline `private UUID parseTenantId(...)` helpers | `TenantContext.getTenantId()` (via injection) |

## 4. Bulk-rewrite imports

```bash
# inside the service repo
grep -rln "com\.ble\.<svc>\.auth\.ApiError" src \
  | xargs sed -i 's|com\.ble\.<svc>\.auth\.ApiError|com.ble.commons.api.ApiError|g'

# repeat for each replaced class
```

## 5. Adopt @TenantBound on RLS-touching services

Annotate the `@Transactional` business service:

```java
@ApplicationScoped
@Transactional
@TenantBound
public class MerchantService {
    // existing methods
}
```

Delete any explicit `binder.bind(...)` calls in resources/services — the interceptor handles it now.

## 6. Wire PropagatingClientHeadersFactory on REST clients

Where you have `@RegisterRestClient`-annotated interfaces:

```java
import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import com.ble.commons.tracing.PropagatingClientHeadersFactory;

@RegisterRestClient(configKey = "core-registry")
@RegisterClientHeaders(PropagatingClientHeadersFactory.class)
public interface CoreRegistryClient { ... }
```

This auto-forwards `Authorization`, `X-Tenant-Id`, `X-Request-Id` from the inbound request — replaces the per-client header-forwarding boilerplate.

## 7. Adopt PagedResponse on listing endpoints

Where the resource currently returns `List<T>` plus headers:

```java
@GET
public PagedResponse<MerchantDto> list(@QueryParam("page") @DefaultValue("0") @Min(0) int page,
                                       @QueryParam("size") @DefaultValue("20") @Min(1) @Max(200) int size) {
    long total = repo.count();
    List<MerchantDto> items = repo.find(page, size).map(toDto).toList();
    return PagedResponse.of(items, page, size, total);
}
```

## 8. Run the verification

```bash
./mvnw -q -DskipTests=false test
./mvnw -q quarkus:dev   # smoke check
```

Acceptance per service:

- [ ] `mvn compile` clean (no missing classes after deletion).
- [ ] `mvn test` clean (per-service tests still pass; update tests that import `com.ble.<svc>.auth.ApiError` to import from commons).
- [ ] `/v1/<endpoint>` returns canonical ApiError on 401/403/400/500 (manual smoke or test).
- [ ] `X-Request-Id` echoed on responses; `X-Response-Time` present.

## 9. Commit

```bash
git checkout -b feat/sprint-gamma-platform-commons
git add -A
git commit -m "feat(sprint-gamma): adopt terrio-platform-commons shared library"
```

Open the PR. Squash-merge after CI green per `Terrio/CLAUDE.md`.
