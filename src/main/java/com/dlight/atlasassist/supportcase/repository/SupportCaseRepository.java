
package com.dlight.atlasassist.supportcase.repository;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.supportcase.entity.SupportCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SupportCaseRepository extends JpaRepository<SupportCase, UUID> {

    // Retrieve a support case belonging to a specific tenant.
    Optional<SupportCase> findByIdAndTenant(UUID id, Tenant tenant);

    // Find an existing case using its tenant-scoped idempotency key.
    Optional<SupportCase> findByTenantAndIdempotencyKey(
            Tenant tenant,
            String idempotencyKey
    );

    // Check whether an investigation already has a support case.
    boolean existsByTenantAndInvestigation_Id(
            Tenant tenant,
            UUID investigationId
    );

    // Retrieve support cases belonging to a tenant with pagination.
    Page<SupportCase> findAllByTenant(
            Tenant tenant,
            Pageable pageable
    );
}
