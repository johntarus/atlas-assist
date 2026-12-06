
package com.dlight.atlasassist.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI atlasAssistOpenAPI() {
        final String securitySchemeName = "bearerAuth";

        return new OpenAPI()
                .info(new Info()
                        .title("Atlas Assist API")
                        .version("v1")
                        .description("""
                                Investigates mock customer payments and manages support cases.

                                Every `/api/**` endpoint requires a bearer token. The token decides the tenant:
                                use **Authorize** with `tenant-a-demo-token` (TENANT_A, account ACC-001)
                                or `tenant-b-demo-token` (TENANT_B, account ACC-002).
                                Resources that belong to another tenant return 404."""))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("Opaque token")))
                .addSecurityItem(new SecurityRequirement()
                        .addList(securitySchemeName));
    }
}
