
package com.dlight.atlasassist.config.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

public class TenantAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final SecurityTokenProperties tokenProperties;

    public TenantAuthenticationFilter(
            SecurityTokenProperties tokenProperties
    ) {
        this.tokenProperties = tokenProperties;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorizationHeader =
                request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorizationHeader != null
                && authorizationHeader.regionMatches(
                true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length()
        )) {

            String token = authorizationHeader
                    .substring(BEARER_PREFIX.length())
                    .trim();

            resolvePrincipal(token).ifPresent(principal -> {

                var authentication =
                        new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_AGENT"))
                        );

                SecurityContext context =
                        SecurityContextHolder.createEmptyContext();

                context.setAuthentication(authentication);

                SecurityContextHolder.setContext(context);
            });
        }

        filterChain.doFilter(request, response);
    }

    private Optional<TenantPrincipal> resolvePrincipal(String presentedToken) {

        if (presentedToken.isBlank()) {
            return Optional.empty();
        }

        byte[] presentedBytes =
                presentedToken.getBytes(StandardCharsets.UTF_8);

        TenantPrincipal matchedPrincipal = null;

        for (var entry : tokenProperties.tokens()) {

            byte[] configuredBytes =
                    entry.token().getBytes(StandardCharsets.UTF_8);

            if (MessageDigest.isEqual(presentedBytes, configuredBytes)) {

                matchedPrincipal = new TenantPrincipal(
                        entry.tenant(),
                        entry.agentId()
                );
            }
        }

        return Optional.ofNullable(matchedPrincipal);
    }
}
