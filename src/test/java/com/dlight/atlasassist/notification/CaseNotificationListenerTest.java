
package com.dlight.atlasassist.notification;

import com.dlight.atlasassist.common.Tenant;
import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CaseNotificationListenerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CaseNotificationListener listener;

    @Test
    void shouldSendNotification_WhenCaseCreatedEventIsReceived() {

        // Arrange
        CaseCreatedEvent event = new CaseCreatedEvent(
                UUID.randomUUID(),
                Tenant.TENANT_A,
                "ACC-123",
                "REF-123"
        );

        // Act
        listener.handleCaseCreatedEvent(event);

        // Assert
        verify(notificationService, times(1))
                .sendCaseCreatedNotification(event);

        verifyNoMoreInteractions(notificationService);
    }

    @Test
    void shouldSwallowException_WhenNotificationServiceFails() {

        // Arrange
        CaseCreatedEvent event = new CaseCreatedEvent(
                UUID.randomUUID(),
                Tenant.TENANT_A,
                "ACC-123",
                "REF-123"
        );

        doThrow(new RuntimeException("SMTP Server Down"))
                .when(notificationService)
                .sendCaseCreatedNotification(event);

        // Act & Assert
        assertDoesNotThrow(
                () -> listener.handleCaseCreatedEvent(event)
        );

        verify(notificationService, times(1))
                .sendCaseCreatedNotification(event);

        verifyNoMoreInteractions(notificationService);
    }

    @Test
    void shouldForwardCorrectEventToNotificationService() {

        // Arrange
        UUID caseId = UUID.randomUUID();

        CaseCreatedEvent event = new CaseCreatedEvent(
                caseId,
                Tenant.TENANT_B,
                "ACC-456",
                "REF-456"
        );

        // Act
        listener.handleCaseCreatedEvent(event);

        // Assert
        verify(notificationService)
                .sendCaseCreatedNotification(event);
    }

    @Test
    void notificationFailureDoesNotPropagate() {
        NotificationService failing = mock(NotificationService.class);
        doThrow(new RuntimeException("down")).when(failing).sendCaseCreatedNotification(any());
        var listener = new CaseNotificationListener(failing);

        assertThatCode(() -> listener.handleCaseCreatedEvent(
                new CaseCreatedEvent(UUID.randomUUID(), Tenant.TENANT_A, "ACC-A-001", "PAY-X")))
                .doesNotThrowAnyException();
    }
}
