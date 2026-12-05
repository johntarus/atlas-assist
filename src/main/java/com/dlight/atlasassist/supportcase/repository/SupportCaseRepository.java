package com.dlight.atlasassist.supportcase.repository;

import com.dlight.atlasassist.config.security.Tenant;
import com.dlight.atlasassist.supportcase.entity.SupportCase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SupportCaseRepository extends JpaRepository<SupportCase, UUID> {
    Optional<SupportCase> findByIdAndTenant(UUID id, Tenant tenant);
    Optional<SupportCase> findByTenantAndIdempotencyKey(Tenant tenant, String idempotencyKey);
}
