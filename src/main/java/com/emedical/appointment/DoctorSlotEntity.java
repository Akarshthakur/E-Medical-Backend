package com.emedical.appointment;

import com.emedical.doctor.DoctorEntity;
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
import java.time.LocalDate;

@Entity
@Table(name = "doctor_slots")
public class DoctorSlotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private DoctorEntity doctor;

    @Column(name = "slot_date", nullable = false)
    private LocalDate slotDate;

    @Column(name = "token_no", nullable = false)
    private int tokenNo;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    protected DoctorSlotEntity() {
    }

    public DoctorSlotEntity(DoctorEntity doctor, LocalDate slotDate, int tokenNo, Instant startTime, Instant endTime) {
        this.doctor = doctor;
        this.slotDate = slotDate;
        this.tokenNo = tokenNo;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public Long getId() {
        return id;
    }

    public DoctorEntity getDoctor() {
        return doctor;
    }

    public LocalDate getSlotDate() {
        return slotDate;
    }

    public int getTokenNo() {
        return tokenNo;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }
}
