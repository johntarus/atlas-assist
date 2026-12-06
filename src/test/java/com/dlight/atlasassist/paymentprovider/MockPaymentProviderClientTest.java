package com.dlight.atlasassist.paymentprovider;

import com.dlight.atlasassist.exception.PaymentProviderUnavailableException;
import com.dlight.atlasassist.investigation.enums.PaymentOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockPaymentProviderClientTest {

    private final MockPaymentProviderClient provider = new MockPaymentProviderClient();

    @ParameterizedTest(name = "{1} on {0} -> {2}")
    @CsvSource({
            "ACC-001, PAY-APPLIED-TOKEN-001,    APPLIED,  MOCK-TOKEN-001",
            "ACC-001, PAY-APPLIED-NO-TOKEN-001, APPLIED,",
            "ACC-001, PAY-PENDING-001,          PENDING,",
            "ACC-001, PAY-REVERSED-001,         REVERSED,",
            "ACC-002, PAY-APPLIED-TOKEN-002,    APPLIED,  MOCK-TOKEN-002",
            "ACC-002, PAY-PENDING-002,          PENDING,",
            "ACC-002, PAY-REVERSED-002,         REVERSED,"
    })
    void returnsFixtureOutcomeForOwningAccount(
            String accountNumber,
            String reference,
            PaymentOutcome expectedOutcome,
            String expectedToken
    ) {
        PaymentProviderResult result = provider.investigate(accountNumber, reference);

        assertThat(result.outcome()).isEqualTo(expectedOutcome);
        assertThat(result.paymentToken()).isEqualTo(expectedToken);
    }

    @ParameterizedTest(name = "{1} on {0} -> NOT_FOUND")
    @CsvSource({
            "ACC-001, PAY-APPLIED-TOKEN-002",
            "ACC-002, PAY-APPLIED-TOKEN-001",
            "ACC-002, PAY-REVERSED-001"
    })
    void paymentOfAnotherAccountIsNotFoundAndRevealsNoToken(String accountNumber, String reference) {
        PaymentProviderResult result = provider.investigate(accountNumber, reference);

        assertThat(result.outcome()).isEqualTo(PaymentOutcome.NOT_FOUND);
        assertThat(result.paymentToken()).isNull();
    }

    @Test
    void unknownReferenceIsNotFound() {
        PaymentProviderResult result = provider.investigate("ACC-001", "PAY-DOES-NOT-EXIST");

        assertThat(result.outcome()).isEqualTo(PaymentOutcome.NOT_FOUND);
        assertThat(result.paymentToken()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAY-UNAVAILABLE", "PAY-UNAVAILABLE-001", "PAY-UNAVAILABLE-XYZ"})
    void unavailablePrefixSimulatesOutageByThrowing(String reference) {
        assertThatThrownBy(() -> provider.investigate("ACC-001", reference))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }

    @Test
    void resultsAreDeterministic() {
        assertThat(provider.investigate("ACC-001", "PAY-APPLIED-TOKEN-001"))
                .isEqualTo(provider.investigate("ACC-001", "PAY-APPLIED-TOKEN-001"));
    }
}
