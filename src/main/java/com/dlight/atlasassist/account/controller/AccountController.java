
package com.dlight.atlasassist.account.controller;

import com.dlight.atlasassist.account.dto.AccountResponse;
import com.dlight.atlasassist.account.service.AccountService;
import com.dlight.atlasassist.config.security.TenantPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/{accountNumber}")
    public AccountResponse getAccount(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal TenantPrincipal principal
    ) {

        return accountService.getAccountByAccountNumber(
                accountNumber,
                principal.tenant()
        );
    }
}
