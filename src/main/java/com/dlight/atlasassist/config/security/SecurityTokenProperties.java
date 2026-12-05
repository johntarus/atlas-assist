
package com.dlight.atlasassist.config.security;

import com.dlight.atlasassist.common.Tenant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "atlas.security")
public record SecurityTokenProperties(
        @NotEmpty List<@Valid TokenEntry> tokens
) {

    public record TokenEntry(
            @NotBlank String token,
            @NotNull Tenant tenant,
            @NotBlank String agentId
    ) {
    }
}
