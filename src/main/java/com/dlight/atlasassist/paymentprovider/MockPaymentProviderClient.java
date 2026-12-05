
package com.dlight.atlasassist.paymentprovider;

import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class MockPaymentProviderClient implements PaymentProviderClient {

    @Override
    public PaymentProviderResult investigate(String paymentReference) {

        String reference = paymentReference.toUpperCase(Locale.ROOT);

        if (reference.startsWith("PAY-UNAVAILABLE-")) {
            return new PaymentProviderResult(
                    PaymentOutcome.PROVIDER_UNAVAILABLE, null);
        }

        if (reference.startsWith("PAY-APPLIED-NO-TOKEN-")) {
            return new PaymentProviderResult(
                    PaymentOutcome.APPLIED, null);
        }

        if (reference.startsWith("PAY-APPLIED-TOKEN-")) {
            return new PaymentProviderResult(
                    PaymentOutcome.APPLIED,
                    "MOCK-TOKEN-" + reference.substring("PAY-APPLIED-TOKEN-".length())
            );
        }

        if (reference.startsWith("PAY-PENDING-")) {
            return new PaymentProviderResult(PaymentOutcome.PENDING, null);
        }

        if (reference.startsWith("PAY-REVERSED-")) {
            return new PaymentProviderResult(PaymentOutcome.REVERSED, null);
        }

        if (reference.startsWith("PAY-NOT-FOUND-")) {
            return new PaymentProviderResult(PaymentOutcome.NOT_FOUND, null);
        }

        // Unknown references deterministically represent payments not found.
        return new PaymentProviderResult(PaymentOutcome.NOT_FOUND, null);
    }
}
