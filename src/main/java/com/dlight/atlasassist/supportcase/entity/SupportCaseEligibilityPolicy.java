package com.dlight.atlasassist.supportcase.entity;

import com.dlight.atlasassist.investigation.enums.PaymentOutcome;

import static com.dlight.atlasassist.investigation.enums.PaymentOutcome.PROVIDER_UNAVAILABLE;

public class SupportCaseEligibilityPolicy {

    public boolean isEligible(
            PaymentOutcome outcome,
            boolean tokenAvailable
    ) {
        return switch (outcome) {
            case APPLIED -> !tokenAvailable;
            case REVERSED, NOT_FOUND -> true;
            case PENDING, PROVIDER_UNAVAILABLE -> false;
        };
    }
}