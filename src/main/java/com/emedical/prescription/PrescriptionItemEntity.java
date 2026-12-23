package com.emedical.prescription;

import com.emedical.pharmacy.MedicineEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "prescription_items")
public class PrescriptionItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prescription_id", nullable = false)
    private PrescriptionEntity prescription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicine_id", nullable = false)
    private MedicineEntity medicine;

    @Column(nullable = false, length = 240)
    private String dosage;

    @Column(nullable = false)
    private int days;

    @Column(nullable = false)
    private int quantity;

    protected PrescriptionItemEntity() {
    }

    public PrescriptionItemEntity(PrescriptionEntity prescription, MedicineEntity medicine, String dosage, int days, int quantity) {
        this.prescription = prescription;
        this.medicine = medicine;
        this.dosage = dosage;
        this.days = days;
        this.quantity = quantity;
    }

    public Long getId() {
        return id;
    }

    public PrescriptionEntity getPrescription() {
        return prescription;
    }

    public MedicineEntity getMedicine() {
        return medicine;
    }

    public String getDosage() {
        return dosage;
    }

    public int getDays() {
        return days;
    }

    public int getQuantity() {
        return quantity;
    }
}
