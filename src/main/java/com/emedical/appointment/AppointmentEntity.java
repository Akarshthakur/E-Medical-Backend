package com.emedical.appointment;

import com.emedical.common.ApiException;
import com.emedical.patient.PatientEntity;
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
@Table(name = "appointments")
public class AppointmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private DoctorSlotEntity slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientEntity patient;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AppointmentStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AppointmentEntity() {
    }

    public AppointmentEntity(DoctorSlotEntity slot, PatientEntity patient, String reason, Instant createdAt) {
        this.slot = slot;
        this.patient = patient;
        this.reason = reason;
        this.status = AppointmentStatus.BOOKED;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public DoctorSlotEntity getSlot() {
        return slot;
    }

    public PatientEntity getPatient() {
        return patient;
    }

    public String getReason() {
        return reason;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Moves along the arrows of the state diagram. Any other change is an error. */
    public void moveTo(AppointmentStatus next) {
        if (!status.canMoveTo(next)) {
            throw ApiException.conflict("WRONG_STATE", "This change is not allowed for this visit.");
        }
        this.status = next;
    }
}
