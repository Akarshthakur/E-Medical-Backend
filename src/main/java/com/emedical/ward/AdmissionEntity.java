package com.emedical.ward;

import com.emedical.doctor.DoctorEntity;
import com.emedical.patient.PatientEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** One stay in hospital. The patient is in the bed until dischargedAt is set. */
@Entity
@Table(name = "admissions")
public class AdmissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bed_id", nullable = false)
    private BedEntity bed;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientEntity patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private DoctorEntity doctor;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "admitted_at", nullable = false)
    private Instant admittedAt;

    @Column(name = "discharged_at")
    private Instant dischargedAt;

    protected AdmissionEntity() {
    }

    public AdmissionEntity(BedEntity bed, PatientEntity patient, DoctorEntity doctor, String reason,
            Instant admittedAt) {
        this.bed = bed;
        this.patient = patient;
        this.doctor = doctor;
        this.reason = reason;
        this.admittedAt = admittedAt;
    }

    public Long getId() {
        return id;
    }

    public BedEntity getBed() {
        return bed;
    }

    public PatientEntity getPatient() {
        return patient;
    }

    public DoctorEntity getDoctor() {
        return doctor;
    }

    public String getReason() {
        return reason;
    }

    public Instant getAdmittedAt() {
        return admittedAt;
    }

    public Instant getDischargedAt() {
        return dischargedAt;
    }

    public void discharge(Instant when) {
        this.dischargedAt = when;
    }
}
