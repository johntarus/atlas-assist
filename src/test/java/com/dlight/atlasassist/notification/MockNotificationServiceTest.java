package com.dlight.atlasassist.notification;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockNotificationServiceTest {

    private final MockNotificationService service = new MockNotificationService();

    @Test
    void sendsNotificationForNormalReference() {
        assertThatCode(() -> service.sendCaseCreatedNotification(event("PAY-REVERSED-001")))
                .doesNotThrowAnyException();
    }

    @Test
    void simulatesFailureWhenReferenceContainsFail() {
        assertThatThrownBy(() -> service.sendCaseCreatedNotification(event("PAY-FAIL-001")))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void toleratesMissingReference() {
        assertThatCode(() -> service.sendCaseCreatedNotification(event(null)))
                .doesNotThrowAnyException();
    }

    private CaseCreatedEvent event(String paymentReference) {
        return new CaseCreatedEvent(UUID.randomUUID(), Tenant.TENANT_A, "ACC-001", paymentReference);
    }
}
