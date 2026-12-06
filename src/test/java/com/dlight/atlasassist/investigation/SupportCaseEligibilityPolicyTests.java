
package com.dlight.atlasassist.investigation;

import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import com.dlight.atlasassist.supportcase.policy.SupportCaseEligibilityPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SupportCaseEligibilityPolicyTests {

    private final SupportCaseEligibilityPolicy policy =
            new SupportCaseEligibilityPolicy();

    @Test
    void appliedPaymentWithTokenShouldNotBeEligible() {
        assertFalse(policy.isEligible(PaymentOutcome.APPLIED, true));
    }

    @Test
    void appliedPaymentWithoutTokenShouldBeEligible() {
        assertTrue(policy.isEligible(PaymentOutcome.APPLIED, false));
    }

    @Test
    void pendingPaymentShouldNotBeEligible() {
        assertFalse(policy.isEligible(PaymentOutcome.PENDING, true));
        assertFalse(policy.isEligible(PaymentOutcome.PENDING, false));
    }

    @Test
    void reversedPaymentShouldBeEligible() {
        assertTrue(policy.isEligible(PaymentOutcome.REVERSED, true));
        assertTrue(policy.isEligible(PaymentOutcome.REVERSED, false));
    }

    @Test
    void notFoundPaymentShouldBeEligible() {
        assertTrue(policy.isEligible(PaymentOutcome.NOT_FOUND, true));
        assertTrue(policy.isEligible(PaymentOutcome.NOT_FOUND, false));
    }

    @Test
    void unavailableProviderShouldNotBeEligible() {
        assertFalse(policy.isEligible(PaymentOutcome.PROVIDER_UNAVAILABLE, true));
        assertFalse(policy.isEligible(PaymentOutcome.PROVIDER_UNAVAILABLE, false));
    }
}
