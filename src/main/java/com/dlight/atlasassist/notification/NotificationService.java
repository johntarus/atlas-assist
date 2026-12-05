
package com.dlight.atlasassist.notification;

import com.dlight.atlasassist.common.events.CaseCreatedEvent;

public interface NotificationService {

    void sendCaseCreatedNotification(CaseCreatedEvent event);
}
