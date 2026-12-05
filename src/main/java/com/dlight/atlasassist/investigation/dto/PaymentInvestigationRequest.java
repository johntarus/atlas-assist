
package com.dlight.atlasassist.investigation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentInvestigationRequest(

        @NotBlank(message = "Account number is required")
        @Size(max = 100)
        String accountNumber,

        @NotBlank(message = "Payment reference is required")
        @Size(max = 150)
        String paymentReference

) {}
