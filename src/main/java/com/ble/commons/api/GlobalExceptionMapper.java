package com.ble.commons.api;

import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.UUID;

/**
 * Translates security and validation exceptions into the canonical ApiError JSON
 * body — fleet-wide standard. Activated automatically via the JAR's
 * META-INF/beans.xml CDI descriptor; consumer services only need to declare
 * a Maven dependency on this artifact.
 *
 * Mapping order (most-specific first per JAX-RS spec):
 *   UnauthorizedException                     -> 401 UNAUTHORIZED
 *   io.quarkus.security.ForbiddenException    -> 403 FORBIDDEN
 *   jakarta.ws.rs.ForbiddenException          -> 403 FORBIDDEN
 *   ConstraintViolationException              -> 400 VALIDATION_ERROR (with details)
 *   WebApplicationException                   -> pass-through (preserves 4xx)
 *   Exception                                 -> 500 INTERNAL_ERROR
 */
public class GlobalExceptionMapper {

    @Provider
    public static class UnauthorizedMapper implements ExceptionMapper<UnauthorizedException> {
        @Override
        public Response toResponse(UnauthorizedException e) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiError.of("UNAUTHORIZED", e.getMessage(), newTraceId()))
                    .build();
        }
    }

    @Provider
    public static class ForbiddenMapper implements ExceptionMapper<ForbiddenException> {
        @Override
        public Response toResponse(ForbiddenException e) {
            return Response.status(Response.Status.FORBIDDEN)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiError.of("FORBIDDEN", e.getMessage(), newTraceId()))
                    .build();
        }
    }

    @Provider
    public static class JaxRsForbiddenMapper
            implements ExceptionMapper<jakarta.ws.rs.ForbiddenException> {
        @Override
        public Response toResponse(jakarta.ws.rs.ForbiddenException e) {
            return Response.status(Response.Status.FORBIDDEN)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiError.of("FORBIDDEN", e.getMessage(), newTraceId()))
                    .build();
        }
    }

    @Provider
    public static class ValidationMapper
            implements ExceptionMapper<ConstraintViolationException> {
        @Override
        public Response toResponse(ConstraintViolationException e) {
            List<ApiError.FieldIssue> details = e.getConstraintViolations().stream()
                    .map(cv -> new ApiError.FieldIssue(
                            cv.getPropertyPath().toString(),
                            cv.getMessage()))
                    .toList();
            return Response.status(Response.Status.BAD_REQUEST)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiError.of(
                            "VALIDATION_ERROR",
                            "Request validation failed",
                            details,
                            newTraceId()))
                    .build();
        }
    }

    @Provider
    public static class WebAppExceptionMapper implements ExceptionMapper<WebApplicationException> {
        private static final Logger LOG = Logger.getLogger(WebAppExceptionMapper.class);

        @Override
        public Response toResponse(WebApplicationException e) {
            int status = e.getResponse().getStatus();
            if (status >= 500) {
                LOG.errorf(e, "Server error [status=%d trace=%s]", status, newTraceId());
            } else {
                LOG.debugf("Client error [status=%d]: %s", status, e.getMessage());
            }
            return e.getResponse();
        }
    }

    @Provider
    public static class CatchAllMapper implements ExceptionMapper<Exception> {
        private static final Logger LOG = Logger.getLogger(CatchAllMapper.class);

        @Override
        public Response toResponse(Exception e) {
            String traceId = newTraceId();
            LOG.errorf(e, "Unhandled exception [trace=%s]", traceId);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(ApiError.of("INTERNAL_ERROR",
                            "An unexpected error occurred", traceId))
                    .build();
        }
    }

    private static String newTraceId() {
        return UUID.randomUUID().toString();
    }
}
