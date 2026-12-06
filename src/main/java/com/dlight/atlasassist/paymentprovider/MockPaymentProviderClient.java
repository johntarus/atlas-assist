package com.dlight.atlasassist.paymentprovider;

import com.dlight.atlasassist.exception.PaymentProviderUnavailableException;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Deterministic mock of an external payment provider.
 * Each payment belongs to exactly one account. A reference that is unknown,
 * or that belongs to a different account, is reported as NOT_FOUND.
 */
@Component
public class MockPaymentProviderClient implements PaymentProviderClient {

    private record MockPayment(String accountNumber, PaymentOutcome outcome, String token) {}

    private static final String UNAVAILABLE_PREFIX = "PAY-UNAVAILABLE";

    private static final Map<String, MockPayment> PAYMENTS = Map.ofEntries(
            // ACC-001 (tenant A)
            Map.entry("PAY-APPLIED-TOKEN-001",    new MockPayment("ACC-001", PaymentOutcome.APPLIED,  "MOCK-TOKEN-001")),
            Map.entry("PAY-APPLIED-NO-TOKEN-001", new MockPayment("ACC-001", PaymentOutcome.APPLIED,  null)),
            Map.entry("PAY-PENDING-001",          new MockPayment("ACC-001", PaymentOutcome.PENDING,  null)),
            Map.entry("PAY-REVERSED-001",         new MockPayment("ACC-001", PaymentOutcome.REVERSED, null)),
            // ACC-002 (tenant B)
            Map.entry("PAY-APPLIED-TOKEN-002",    new MockPayment("ACC-002", PaymentOutcome.APPLIED,  "MOCK-TOKEN-002")),
            Map.entry("PAY-PENDING-002",          new MockPayment("ACC-002", PaymentOutcome.PENDING,  null)),
            Map.entry("PAY-REVERSED-002",         new MockPayment("ACC-002", PaymentOutcome.REVERSED, null))
    );

    @Override
    public PaymentProviderResult investigate(String accountNumber, String paymentReference) {
        if (paymentReference.startsWith(UNAVAILABLE_PREFIX)) {
            // Fail the way a real provider does: by throwing
            throw new PaymentProviderUnavailableException("Simulated provider outage");
        }

        MockPayment payment = PAYMENTS.get(paymentReference);
        if (payment == null || !payment.accountNumber().equals(accountNumber)) {
            // Unknown reference, or it belongs to another account: reveal nothing
            return new PaymentProviderResult(PaymentOutcome.NOT_FOUND, null);
        }
        return new PaymentProviderResult(payment.outcome(), payment.token());
    }
}