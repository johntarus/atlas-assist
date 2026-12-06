
package com.dlight.atlasassist.config.security;

import com.dlight.atlasassist.common.Tenant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ConfigurationProperties(prefix = "atlas.security")
@Validated
public record SecurityTokenProperties(
        @NotEmpty List<@Valid TokenEntry> tokens
) {

    public SecurityTokenProperties {
        if (tokens != null) {
            Set<String> configuredTokens = new HashSet<>();

            for (TokenEntry entry : tokens) {
                if (entry != null && entry.token() != null) {
                    boolean added = configuredTokens.add(entry.token());

                    if (!added) {
                        throw new IllegalStateException(
                                "Duplicate bearer token configured"
                        );
                    }
                }
            }
        }
    }

    public record TokenEntry(
            @NotBlank String token,
            @NotNull Tenant tenant,
            @NotBlank String agentId
    ) {}
}