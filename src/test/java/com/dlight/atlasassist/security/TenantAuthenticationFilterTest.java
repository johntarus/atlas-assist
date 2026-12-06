package com.dlight.atlasassist.security;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.config.security.SecurityTokenProperties;
import com.dlight.atlasassist.config.security.SecurityTokenProperties.TokenEntry;
import com.dlight.atlasassist.config.security.TenantAuthenticationFilter;
import com.dlight.atlasassist.config.security.TenantPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantAuthenticationFilterTest {

    private final TenantAuthenticationFilter filter = new TenantAuthenticationFilter(
            new SecurityTokenProperties(List.of(
                    new TokenEntry("token-a", Tenant.TENANT_A, "agent-a"),
                    new TokenEntry("token-b", Tenant.TENANT_B, "agent-b")
            ))
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenAMapsToTenantA() throws Exception {
        Authentication authentication = filterWithHeader("Bearer token-a");

        assertThat(authentication.getPrincipal())
                .isEqualTo(new TenantPrincipal(Tenant.TENANT_A, "agent-a"));
        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_AGENT");
    }

    @Test
    void tokenBMapsToTenantB() throws Exception {
        Authentication authentication = filterWithHeader("Bearer token-b");

        assertThat(authentication.getPrincipal())
                .isEqualTo(new TenantPrincipal(Tenant.TENANT_B, "agent-b"));
    }

    @Test
    void schemeIsCaseInsensitiveAndTokenIsTrimmed() throws Exception {
        Authentication authentication = filterWithHeader("bearer   token-a  ");

        assertThat(authentication).isNotNull();
        assertThat(((TenantPrincipal) authentication.getPrincipal()).tenant())
                .isEqualTo(Tenant.TENANT_A);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Bearer unknown-token",
            "Bearer token",           // prefix of a valid token
            "Bearer token-a-extra",   // valid token with a suffix
            "Bearer ",
            "Basic dXNlcjpwYXNzd29yZA==",
            "token-a"                 // missing scheme
    })
    void invalidHeadersLeaveRequestUnauthenticated(String header) throws Exception {
        assertThat(filterWithHeader(header)).isNull();
    }

    @Test
    void missingHeaderLeavesRequestUnauthenticated() throws Exception {
        assertThat(filterWithHeader(null)).isNull();
    }

    @Test
    void duplicateConfiguredTokensAreRejectedAtStartup() {
        assertThatThrownBy(() -> new SecurityTokenProperties(List.of(
                new TokenEntry("same-token", Tenant.TENANT_A, "agent-a"),
                new TokenEntry("same-token", Tenant.TENANT_B, "agent-b")
        )))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate");
    }

    /**
     * Runs the filter and returns the resulting authentication (null if none).
     * Also checks that the request always continues down the chain: rejecting
     * unauthenticated requests is the job of the authorization rules, not this filter.
     */
    private Authentication filterWithHeader(String authorizationHeader) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/accounts/ACC-001");
        if (authorizationHeader != null) {
            request.addHeader(HttpHeaders.AUTHORIZATION, authorizationHeader);
        }
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
