package com.ble.commons.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marker for resource-method parameter classes that bind canonical pagination
 * query parameters ?page=N and ?size=M.
 *
 * Companion to PagedResponse. Typical usage:
 *   GET endpoint: PagedResponse<Foo> list(@Paged PageRequest req)
 *
 * Documentary only — bind the params via @QueryParam on the PageRequest class
 * with @Min(0) on page and @Min(1) @Max(200) on size.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.PARAMETER, ElementType.TYPE})
public @interface Paged {
}
