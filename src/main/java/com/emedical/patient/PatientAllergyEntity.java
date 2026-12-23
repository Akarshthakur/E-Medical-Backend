package com.emedical.patient;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "patient_allergies")
public class PatientAllergyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "generic_name", nullable = false, length = 160)
    private String genericName;

    protected PatientAllergyEntity() {
    }

    public PatientAllergyEntity(Long patientId, String genericName) {
        this.patientId = patientId;
        this.genericName = genericName;
    }

    public Long getId() {
        return id;
    }

    public String getGenericName() {
        return genericName;
    }
}
