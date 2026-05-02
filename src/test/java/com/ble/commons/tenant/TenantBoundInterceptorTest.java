package com.ble.commons.tenant;

import jakarta.interceptor.InvocationContext;
import jakarta.ws.rs.ForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantBoundInterceptorTest {

    private TenantContext tenantContext;
    private RlsTenantBinder binder;
    private TenantBoundInterceptor interceptor;
    private InvocationContext ctx;

    @BeforeEach
    void setUp() throws Exception {
        tenantContext = new TenantContext();
        binder = mock(RlsTenantBinder.class);
        interceptor = new TenantBoundInterceptor();

        // Direct field injection (production bootstraps this via CDI @Inject).
        injectField(interceptor, "tenantContext", tenantContext);
        injectField(interceptor, "binder", binder);

        ctx = mock(InvocationContext.class);
        Method dummy = TenantBoundInterceptorTest.class.getDeclaredMethod("setUp");
        when(ctx.getMethod()).thenReturn(dummy);
    }

    @Test
    void missingTenant_throwsForbidden_andDoesNotBind() throws Exception {
        // tenantContext left empty
        assertThatThrownBy(() -> interceptor.bindAndProceed(ctx))
                .isInstanceOf(ForbiddenException.class);

        verify(binder, never()).bind(ArgumentMatchers.anyString());
        verify(ctx, never()).proceed();
    }

    @Test
    void presentTenant_invokesBinder_thenProceeds() throws Exception {
        tenantContext.setTenantId("t-abc");
        when(ctx.proceed()).thenReturn("ok");

        Object result = interceptor.bindAndProceed(ctx);

        assertThat(result).isEqualTo("ok");
        verify(binder).bind("t-abc");
        verify(ctx).proceed();
    }

    private static void injectField(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
