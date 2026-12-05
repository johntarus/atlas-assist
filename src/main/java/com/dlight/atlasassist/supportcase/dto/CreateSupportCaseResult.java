
package com.dlight.atlasassist.supportcase.dto;

public record CreateSupportCaseResult(
        SupportCaseResponse supportCase,
        boolean created
) {
}
