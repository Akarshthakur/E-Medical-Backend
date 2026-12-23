package com.emedical.lab;

import com.emedical.appointment.AppointmentEntity;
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
@Table(name = "lab_orders")
public class LabOrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private AppointmentEntity appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lab_test_id", nullable = false)
    private LabTestEntity labTest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LabOrderStatus status;

    @Column(name = "report_path", length = 500)
    private String reportPath;

    @Column(name = "file_name", length = 255)
    private String fileName;

    @Column(name = "uploaded_by")
    private Long uploadedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LabOrderEntity() {
    }

    public LabOrderEntity(AppointmentEntity appointment, LabTestEntity labTest, Instant createdAt) {
        this.appointment = appointment;
        this.labTest = labTest;
        this.status = LabOrderStatus.ORDERED;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public AppointmentEntity getAppointment() {
        return appointment;
    }

    public LabTestEntity getLabTest() {
        return labTest;
    }

    public LabOrderStatus getStatus() {
        return status;
    }

    public String getReportPath() {
        return reportPath;
    }

    public String getFileName() {
        return fileName;
    }

    public Long getUploadedBy() {
        return uploadedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void addReport(String reportPath, String fileName, Long uploadedBy) {
        this.reportPath = reportPath;
        this.fileName = fileName;
        this.uploadedBy = uploadedBy;
        this.status = LabOrderStatus.REPORTED;
    }
}
