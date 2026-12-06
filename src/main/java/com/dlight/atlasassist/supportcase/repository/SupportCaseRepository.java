package com.dlight.atlasassist.supportcase.repository;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.supportcase.entity.SupportCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository; // CHANGED

import java.util.Optional;
import java.util.UUID;

public interface SupportCaseRepository extends Repository<SupportCase, UUID> {

    SupportCase save(SupportCase supportCase);
    SupportCase saveAndFlush(SupportCase supportCase);
    void deleteAll(); // Explicitly declared for test cleanup
    long count();     // Explicly declared for test assertions

    Optional<SupportCase> findByIdAndTenant(UUID id, Tenant tenant);

    Optional<SupportCase> findByTenantAndIdempotencyKey(
            Tenant tenant,
            String idempotencyKey
    );

    boolean existsByTenantAndInvestigation_Id(
            Tenant tenant,
            UUID investigationId
    );

    Page<SupportCase> findAllByTenant(
            Tenant tenant,
            Pageable pageable
    );
}