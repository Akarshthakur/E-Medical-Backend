package com.emedical.notification;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.auth.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private AppointmentEntity appointment;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "send_at", nullable = false)
    private Instant sendAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private NotificationStatus status;

    protected NotificationEntity() {
    }

    public NotificationEntity(UserEntity user, AppointmentEntity appointment, String message, Instant sendAt) {
        this.user = user;
        this.appointment = appointment;
        this.message = message;
        this.sendAt = sendAt;
        this.status = NotificationStatus.PENDING;
    }

    public Long getId() {
        return id;
    }

    public UserEntity getUser() {
        return user;
    }

    public AppointmentEntity getAppointment() {
        return appointment;
    }

    public String getMessage() {
        return message;
    }

    public Instant getSendAt() {
        return sendAt;
    }

    public NotificationStatus getStatus() {
        return status;
    }
}
