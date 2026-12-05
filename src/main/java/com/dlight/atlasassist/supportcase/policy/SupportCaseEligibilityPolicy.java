package com.dlight.atlasassist.supportcase.policy;

import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import org.springframework.stereotype.Component;

@Component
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