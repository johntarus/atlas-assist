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

    // --- EXPLICITLY DECLARED SAVE METHODS ---
    PaymentInvestigation save(PaymentInvestigation investigation);
    PaymentInvestigation saveAndFlush(PaymentInvestigation investigation);

    // --- EXPLICITLY DECLARED TEST/CLEANUP METHODS ---
    void deleteAll();
    long countByTenant(Tenant tenant);

    // --- QUERY METHODS ---
    Optional<PaymentInvestigation> findByIdAndTenant(
            UUID id,
            Tenant tenant
    );

    Optional<PaymentInvestigation> findByTenantAndPaymentReference(
            Tenant tenant,
            String paymentReference
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM PaymentInvestigation i
            WHERE i.id = :id AND i.tenant = :tenant
            """)
    Optional<PaymentInvestigation> findByIdAndTenantForUpdate(
            @Param("id") UUID id,
            @Param("tenant") Tenant tenant
    );
}