package com.dlight.atlasassist.account.controller;

import com.dlight.atlasassist.account.dto.AccountResponse;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.service.AccountService;
import com.dlight.atlasassist.config.security.TenantPrincipal;
import com.dlight.atlasassist.exception.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts", description = "Endpoint for retrieving customer accounts")
public class AccountController {
    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @Operation(
            summary = "Get account by number",
            description = "Retrieves an account of the authenticated tenant. "
                    + "Demo accounts: ACC-001 (tenant A), ACC-002 (tenant B)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Account found",
                    content = @Content(schema = @Schema(implementation = AccountResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid account number format",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Missing or invalid bearer token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Account not found for the authenticated tenant",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))
            )
    })
    @GetMapping("/{accountNumber}")
    public AccountResponse getAccount(
            @Parameter(description = "Account number, e.g. ACC-001", example = "ACC-001")
            @PathVariable
            @Pattern(regexp = Account.ACCOUNT_NUMBER_REGEX, message = "invalid account number format")
            @NotBlank
            @Size(max = 100)
            String accountNumber,

            @AuthenticationPrincipal TenantPrincipal principal
    ) {
        return accountService.getAccountByAccountNumber(
                accountNumber,
                principal.tenant()
        );
    }
}
