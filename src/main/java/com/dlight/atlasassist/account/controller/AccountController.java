package com.dlight.atlasassist.account.controller;

import com.dlight.atlasassist.account.dto.AccountResponse;
import com.dlight.atlasassist.account.service.AccountService;
import com.dlight.atlasassist.config.security.TenantPrincipal;
import io.swagger.v3.oas.annotations.Operation;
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

    @Operation(summary = "Get account by number", description = "Retrieves an account scoped to the authenticated tenant")
    @GetMapping("/{accountNumber}")
    public AccountResponse getAccount(
            @PathVariable
            @Pattern(regexp = "^[A-Za-z0-9-]{3,50}$", message = "invalid account number format")
            @NotBlank
            @Size(max = 100)
            String accountNumber,

            @AuthenticationPrincipal TenantPrincipal principal
    ) {
        return accountService.getAccountByAccountNumber(
                accountNumber.trim(),
                principal.tenant()
        );
    }
}
