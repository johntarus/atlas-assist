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

    Optional<PaymentInvestigation> findByIdAndTenant(UUID id, Tenant tenant);

    // Locks the investigation row so concurrent case creation for it is serialized.
    // The account is fetched too, as building the case response needs it.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM PaymentInvestigation i JOIN FETCH i.account WHERE i.id = :id AND i.tenant = :tenant")
    Optional<PaymentInvestigation> findByIdAndTenantForUpdate(@Param("id") UUID id, @Param("tenant") Tenant tenant);
}