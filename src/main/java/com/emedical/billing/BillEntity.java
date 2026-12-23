package com.emedical.billing;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "bills")
public class BillEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private AppointmentEntity appointment;

    @Column(name = "consultation_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal consultationFee;

    @Column(name = "medicine_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal medicineTotal;

    @Column(name = "lab_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal labTotal;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Column(name = "paid_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal paidAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private BillStatus status;

    protected BillEntity() {
    }

    public BillEntity(AppointmentEntity appointment, BigDecimal consultationFee, BigDecimal labTotal) {
        this.appointment = appointment;
        this.consultationFee = consultationFee;
        this.labTotal = labTotal;
        this.medicineTotal = BigDecimal.ZERO;
        this.paidAmount = BigDecimal.ZERO;
        this.total = consultationFee.add(labTotal);
        this.status = BillStatus.UNPAID;
    }

    public Long getId() {
        return id;
    }

    public AppointmentEntity getAppointment() {
        return appointment;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public BigDecimal getMedicineTotal() {
        return medicineTotal;
    }

    public BigDecimal getLabTotal() {
        return labTotal;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public BillStatus getStatus() {
        return status;
    }

    public void addMedicines(BigDecimal amount) {
        this.medicineTotal = amount;
        this.total = consultationFee.add(labTotal).add(medicineTotal);
        this.status = paidAmount.compareTo(total) >= 0 ? BillStatus.PAID : BillStatus.UNPAID;
    }

    public void pay() {
        this.paidAmount = total;
        this.status = BillStatus.PAID;
    }
}
