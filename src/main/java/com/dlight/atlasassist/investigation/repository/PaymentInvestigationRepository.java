package com.dlight.atlasassist.investigation.repository;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.investigation.entity.PaymentInvestigation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PaymentInvestigationRepository extends JpaRepository<PaymentInvestigation, UUID> {
    boolean existsByIdAndTenant(UUID id,Tenant tenant);
    long countByTenant(Tenant tenant);

}
