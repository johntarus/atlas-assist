package com.dlight.atlasassist.account;

import com.dlight.atlasassist.account.dto.AccountResponse;
import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.account.repository.AccountRepository;
import com.dlight.atlasassist.account.service.AccountServiceImpl;
import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountServiceImpl service;

    @Test
    void returnsAccountOfCallersTenant() {
        when(accountRepository.findByTenantAndAccountNumber(Tenant.TENANT_A, "ACC-001"))
                .thenReturn(Optional.of(new Account(Tenant.TENANT_A, "ACC-001", "Demo Customer", "kes")));

        AccountResponse response = service.getAccountByAccountNumber("ACC-001", Tenant.TENANT_A);

        assertThat(response.accountNumber()).isEqualTo("ACC-001");
        assertThat(response.customerName()).isEqualTo("Demo Customer");
        assertThat(response.currency()).isEqualTo("KES");
    }

    @Test
    void accountNumberIsTrimmedAndUpperCasedBeforeLookup() {
        when(accountRepository.findByTenantAndAccountNumber(Tenant.TENANT_A, "ACC-001"))
                .thenReturn(Optional.of(new Account(Tenant.TENANT_A, "ACC-001", "Demo Customer", "KES")));

        AccountResponse response = service.getAccountByAccountNumber("  acc-001 ", Tenant.TENANT_A);

        assertThat(response.accountNumber()).isEqualTo("ACC-001");
    }

    @Test
    void accountOfAnotherTenantIsNotFound() {
        assertThatThrownBy(() -> service.getAccountByAccountNumber("ACC-001", Tenant.TENANT_B))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Account not found");

        verify(accountRepository).findByTenantAndAccountNumber(Tenant.TENANT_B, "ACC-001");
    }
}
