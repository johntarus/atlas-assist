package com.dlight.atlasassist.investigation.repository;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PaymentInvestigationRepository extends Repository<PaymentInvestigation, UUID> {

    PaymentInvestigation save(PaymentInvestigation investigation);
    void deleteAll(); // <--- ADDED FOR TEST CLEANUP
    long countByTenant(Tenant tenant); // <--- ADDED FOR TEST COUNTS

    Optional<PaymentInvestigation> findByIdAndTenant(UUID id, Tenant tenant);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    // ADDED JOIN FETCH i.account to prevent LazyInitializationException
    @Query("SELECT i FROM PaymentInvestigation i JOIN FETCH i.account WHERE i.id = :id AND i.tenant = :tenant")
    Optional<PaymentInvestigation> findByIdAndTenantForUpdate(@Param("id") UUID id, @Param("tenant") Tenant tenant);
}