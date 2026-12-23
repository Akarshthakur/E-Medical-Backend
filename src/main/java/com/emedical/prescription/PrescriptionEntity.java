package com.emedical.prescription;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.pharmacy.MedicineEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "prescriptions")
public class PrescriptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private AppointmentEntity appointment;

    @Column(nullable = false, length = 2000)
    private String diagnosis;

    @Column(length = 2000)
    private String advice;

    @Column(name = "allergy_override_reason", length = 1000)
    private String allergyOverrideReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PrescriptionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "prescription", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<PrescriptionItemEntity> items = new ArrayList<>();

    protected PrescriptionEntity() {
    }

    public PrescriptionEntity(AppointmentEntity appointment, String diagnosis, String advice, String allergyOverrideReason, Instant createdAt) {
        this.appointment = appointment;
        this.diagnosis = diagnosis;
        this.advice = advice;
        this.allergyOverrideReason = allergyOverrideReason;
        this.status = PrescriptionStatus.ISSUED;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public AppointmentEntity getAppointment() {
        return appointment;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public String getAdvice() {
        return advice;
    }

    public String getAllergyOverrideReason() {
        return allergyOverrideReason;
    }

    public PrescriptionStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<PrescriptionItemEntity> getItems() {
        return items;
    }

    public void addItem(MedicineEntity medicine, String dosage, int days, int quantity) {
        items.add(new PrescriptionItemEntity(this, medicine, dosage, days, quantity));
    }

    public void markDispensed() {
        this.status = PrescriptionStatus.DISPENSED;
    }
}
