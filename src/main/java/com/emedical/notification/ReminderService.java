package com.emedical.notification;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.appointment.DoctorSlotEntity;
import com.emedical.common.HospitalTime;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Email reminder 24 hours before an appointment. */
@Service
public class ReminderService {

    private static final Logger LOG = LoggerFactory.getLogger(ReminderService.class);
    private static final Duration BEFORE = Duration.ofHours(24);
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, h:mm a", Locale.ENGLISH).withZone(HospitalTime.ZONE);

    private final NotificationRepository notifications;
    private final NotificationSender sender;
    private final HospitalTime time;

    public ReminderService(NotificationRepository notifications, NotificationSender sender, HospitalTime time) {
        this.notifications = notifications;
        this.sender = sender;
        this.time = time;
    }

    @Transactional
    public void schedule(AppointmentEntity visit) {
        DoctorSlotEntity slot = visit.getSlot();
        Instant sendAt = slot.getStartTime().minus(BEFORE);
        if (sendAt.isBefore(time.now())) {
            return; // booked less than 24 hours ahead: the patient has only just chosen this time
        }
        String message = "Hello " + visit.getPatient().getUser().getFullName() + ",\n\nYou have a visit with "
                + slot.getDoctor().getUser().getFullName() + " on " + WHEN.format(slot.getStartTime())
                + ". Your token number is " + slot.getTokenNo()
                + ".\n\nIf you cannot come, please cancel at least 2 hours before.";
        notifications.save(new NotificationEntity(visit.getPatient().getUser(), visit, message, sendAt));
    }

    public void cancel(Long appointmentId) {
        notifications.deletePending(appointmentId);
    }

    @Scheduled(fixedDelayString = "${emedical.reminders.interval}", initialDelayString = "PT30S")
    public void sendDue() {
        if (!sender.isReady()) {
            return;
        }
        for (Long id : notifications.findDueIds(time.now())) {
            if (notifications.claim(id) == 1) {
                send(id);
            }
        }
    }

    private void send(Long id) {
        try {
            NotificationEntity notification = notifications.findDetailed(id).orElseThrow();
            AppointmentEntity visit = notification.getAppointment();
            if (visit != null && !visit.getSlot().getStartTime().isAfter(time.now())) {
                notifications.markFailed(id); // the server was off too long, a late reminder only confuses
                return;
            }
            sender.send(notification.getUser(), notification.getMessage());
        } catch (RuntimeException exception) {
            notifications.markFailed(id);
            LOG.warn("Reminder {} was not sent", id, exception);
        }
    }
}
