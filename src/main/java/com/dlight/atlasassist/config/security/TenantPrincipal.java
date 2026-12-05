package com.dlight.atlasassist.config.security;

import com.dlight.atlasassist.common.Tenant;

public record TenantPrincipal (
    Tenant tenant,
    String agentId
){}
