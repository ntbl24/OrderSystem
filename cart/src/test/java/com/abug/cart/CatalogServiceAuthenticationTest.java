package com.abug.cart;

import com.abug.cart.infrastructure.configuration.AuthenticationRequestInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.*;
import static org.assertj.core.api.Assertions.*;

class CatalogServiceAuthenticationTest {
    AuthenticationRequestInterceptor interceptor=new AuthenticationRequestInterceptor();
    @AfterEach void cleanup() { RequestContextHolder.resetRequestAttributes(); }
    void request(String uri) {
        var request=new MockHttpServletRequest("POST",uri); request.addHeader("Authorization","Bearer buyer-secret");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    @Test void internalUsesOnlyConfiguredServiceCredentials() {
        request("/cart/internal/carts/checkout-lock"); ReflectionTestUtils.setField(interceptor,"serviceToken","service-secret");
        var template=new RequestTemplate(); template.header("Authorization","Bearer inherited"); interceptor.apply(template);
        assertThat(template.headers().get("Authorization")).containsExactly("Bearer service-secret");
    }
    @Test void workerFailsClosedWithoutServiceToken() {
        assertThatThrownBy(() -> interceptor.apply(new RequestTemplate())).isInstanceOf(IllegalStateException.class);
    }
    @Test void internalCannotFallBackToBuyerToken() {
        request("/cart/internal/carts/lock");
        assertThatThrownBy(() -> interceptor.apply(new RequestTemplate())).isInstanceOf(IllegalStateException.class);
    }
    @Test void existingBuyerRequestKeepsBuyerBehavior() {
        request("/cart/carts/current/items"); var template=new RequestTemplate(); interceptor.apply(template);
        assertThat(template.headers().get("Authorization")).containsExactly("Bearer buyer-secret");
    }
}
