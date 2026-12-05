
package com.dlight.atlasassist.notification;

import com.dlight.atlasassist.common.events.CaseCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class CaseNotificationListener {

    private static final Logger log =
            LoggerFactory.getLogger(CaseNotificationListener.class);

    private final NotificationService notificationService;

    public CaseNotificationListener(
            NotificationService notificationService
    ) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleCaseCreatedEvent(CaseCreatedEvent event) {

        try {
            notificationService.sendCaseCreatedNotification(event);

        } catch (Exception exception) {

            // Notification failures must not affect case creation.
            log.error(
                    "Notification failed for case {} in tenant {}",
                    event.caseId(),
                    event.tenant(),
                    exception
            );
        }
    }
}
