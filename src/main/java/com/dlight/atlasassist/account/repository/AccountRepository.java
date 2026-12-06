package com.dlight.atlasassist.account.repository;

import com.dlight.atlasassist.account.entity.Account;
import com.dlight.atlasassist.common.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    // Read operation (Tenant-scoped)
    Optional<Account> findByTenantAndAccountNumber(Tenant tenant, String accountNumber);

    // (We don't need deleteAll() because @Transactional handles test rollbacks).
    Account saveAndFlush(Account account);
}
