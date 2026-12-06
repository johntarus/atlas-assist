
package com.dlight.atlasassist.account.service;

import com.dlight.atlasassist.account.dto.AccountResponse;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.common.Tenant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;

    public AccountServiceImpl(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccountByAccountNumber(
            String accountNumber,
            Tenant tenant
    ) {

        Account account = accountRepository
                .findByTenantAndAccountNumber(
                        tenant,
                        Account.normalizeAccountNumber(accountNumber)
                )
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Account not found"
                ));

        return AccountResponse.from(account);
    }
}
