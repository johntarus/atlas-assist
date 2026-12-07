
package com.dlight.atlasassist.security;

import com.dlight.atlasassist.AbstractIntegrationTest;
import com.dlight.atlasassist.config.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityIntegrationTests extends AbstractIntegrationTest {

    private static final String VALID_TOKEN = "tenant-a-demo-token";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturn401WhenAuthorizationHeaderIsMissing() throws Exception {

        mockMvc.perform(get("/api/accounts/ACC-001"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        HttpHeaders.WWW_AUTHENTICATE,
                        "Bearer"
                ));
    }

    @Test
    void shouldReturnRequestIdEvenWhenRequestIsRejected() throws Exception {
        // The request-ID filter runs before security, so 401s are traceable too.
        mockMvc.perform(get("/api/accounts/ACC-001")
                        .header(RequestIdFilter.HEADER, "trace-me-001"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(RequestIdFilter.HEADER, "trace-me-001"));
    }

    @Test
    void shouldReturn401WhenTokenIsUnknown() throws Exception {

        mockMvc.perform(get("/api/accounts/ACC-001")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer totally-fake-token"
                        ))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturn401WhenBasicAuthenticationIsUsed() throws Exception {

        mockMvc.perform(get("/api/accounts/ACC-001")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Basic dXNlcjpwYXNzd29yZA=="
                        ))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturn404WhenEndpointDoesNotExistAndTokenIsValid()
            throws Exception {

        mockMvc.perform(get("/api/does-not-exist")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + VALID_TOKEN
                        ))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldAllowSwaggerDocumentationWithoutAuthentication()
            throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldAllowHealthAndProbesWithoutAuthentication() throws Exception {

        for (String path : new String[] {
                "/actuator/health",
                "/actuator/health/liveness",
                "/actuator/health/readiness",
                "/health"
        }) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.components").doesNotExist());
        }
    }

    @Test
    void shouldAllowInfoWithoutAuthentication() throws Exception {

        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("atlas-assist"));
    }

    @Test
    void shouldDenyOtherActuatorEndpointsEvenWithValidToken() throws Exception {

        mockMvc.perform(get("/actuator/env")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + VALID_TOKEN
                        ))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturn400WhenAccountNumberFormatIsInvalid() throws Exception {

        mockMvc.perform(get("/api/accounts/INVALID@123")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer tenant-a-demo-token"
                        ))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenSupportCaseIdIsNotAValidUuid()
            throws Exception {

        mockMvc.perform(get("/api/support-cases/not-a-valid-uuid")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer tenant-a-demo-token"
                        ))
                .andExpect(status().isBadRequest());
    }
}
