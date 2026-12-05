
package com.dlight.atlasassist.supportcase.service;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseRequest;
import com.dlight.atlasassist.supportcase.dto.CreateSupportCaseResult;
import com.dlight.atlasassist.supportcase.dto.SupportCaseResponse;
import com.dlight.atlasassist.supportcase.dto.SupportCaseSummaryResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface SupportCaseService {

    CreateSupportCaseResult create(
            CreateSupportCaseRequest request,
            Tenant tenant
    );

    SupportCaseResponse getById(UUID id, Tenant tenant);

    Page<SupportCaseSummaryResponse> getAll(
            Tenant tenant,
            Pageable pageable
    );
}
