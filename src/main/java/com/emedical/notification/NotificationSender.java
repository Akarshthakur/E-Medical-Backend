package com.emedical.notification;

import com.emedical.auth.UserEntity;

public interface NotificationSender {

    /** False when no mail server is set. Reminders then stay PENDING. */
    boolean isReady();

    void send(UserEntity user, String message);
}
