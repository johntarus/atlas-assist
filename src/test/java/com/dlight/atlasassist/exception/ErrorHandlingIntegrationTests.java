package com.dlight.atlasassist.exception;

import com.dlight.atlasassist.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every error the API can produce returns the same JSON body
 * ({@link ApiErrorResponse}) with the right status code, and never a 500
 * for a client mistake.
 */
class ErrorHandlingIntegrationTests extends AbstractIntegrationTest {

    private static final String TOKEN = "Bearer tenant-a-demo-token";

    @Autowired
    private MockMvc mockMvc;

    // ---------------------------------------------------------------
    // HTTP protocol errors (previously fell through to 500)
    // ---------------------------------------------------------------

    @Test
    void unsupportedMethodReturns405WithAllowHeader() throws Exception {
        mockMvc.perform(delete("/api/support-cases").header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.title").value("Method Not Allowed"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void unsupportedContentTypeReturns415() throws Exception {
        mockMvc.perform(post("/api/payment-investigations")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("ACC-001 PAY-PENDING-001"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.title").value("Unsupported Media Type"));
    }

    // ---------------------------------------------------------------
    // Bad request bodies and parameters
    // ---------------------------------------------------------------

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/payment-investigations")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body is invalid or malformed"));
    }

    @Test
    void missingBodyReturns400() throws Exception {
        mockMvc.perform(post("/api/support-cases")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body is invalid or malformed"));
    }

    @Test
    void bodyValidationErrorsAreListedPerField() throws Exception {
        mockMvc.perform(post("/api/payment-investigations")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\": \"ACC-001\", \"paymentReference\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.validationErrors.paymentReference")
                        .value("Payment reference is required"));
    }

    @Test
    void pathVariableValidationErrorsAreListedPerParameter() throws Exception {
        mockMvc.perform(get("/api/accounts/INVALID@123").header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.accountNumber")
                        .value("invalid account number format"));
    }

    @Test
    void pageSizeAboveMaximumReturns400() throws Exception {
        mockMvc.perform(get("/api/support-cases")
                        .param("size", "101")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.size")
                        .value("size must be between 1 and 100"));
    }

    @Test
    void negativePageReturns400() throws Exception {
        mockMvc.perform(get("/api/support-cases")
                        .param("page", "-1")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.page").value("page must be 0 or greater"));
    }

    @Test
    void nonNumericPageReturns400() throws Exception {
        mockMvc.perform(get("/api/support-cases")
                        .param("page", "abc")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid value supplied for parameter: page"));
    }

    @Test
    void unknownEndpointReturns404() throws Exception {
        mockMvc.perform(get("/api/does-not-exist").header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail")
                        .value("The requested endpoint or resource was not found"));
    }

    // ---------------------------------------------------------------
    // Security errors use the same body
    // ---------------------------------------------------------------

    @Test
    void missingTokenReturns401WithStandardBody() throws Exception {
        mockMvc.perform(get("/api/support-cases"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.validationErrors").doesNotExist());
    }

    @Test
    void authenticatedRequestOutsideApiReturns403WithStandardBody() throws Exception {
        mockMvc.perform(get("/internal/anything").header(HttpHeaders.AUTHORIZATION, TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }
}
