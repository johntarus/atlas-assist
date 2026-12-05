
package com.dlight.atlasassist.notification;

import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class MockNotificationService implements NotificationService {

    private static final Logger log =
            LoggerFactory.getLogger(MockNotificationService.class);

    @Override
    public void sendCaseCreatedNotification(CaseCreatedEvent event) {

        // Simulate a third-party notification provider failure.
        if (event.paymentReference() != null
                && event.paymentReference().contains("FAIL")) {

            throw new RuntimeException("Simulated SMTP Server Timeout");
        }

        // Avoid logging sensitive customer information.
        log.info(
                "Notification sent successfully. CaseId={}, Tenant={}",
                event.caseId(),
                event.tenant()
        );
    }
}
