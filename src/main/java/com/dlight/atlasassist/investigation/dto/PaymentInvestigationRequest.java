
package com.dlight.atlasassist.investigation.dto;

import com.dlight.atlasassist.account.entity.Account;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PaymentInvestigationRequest(

        @NotBlank(message = "Account number is required")
        @Pattern(regexp = Account.ACCOUNT_NUMBER_REGEX, message = "invalid account number format")
        String accountNumber,

        @NotBlank(message = "Payment reference is required")
        @Size(max = 100)
        String paymentReference

) {}
