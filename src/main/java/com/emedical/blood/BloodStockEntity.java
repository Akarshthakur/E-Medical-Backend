package com.emedical.blood;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "blood_stock")
public class BloodStockEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "blood_group", nullable = false, length = 3)
    private String bloodGroup;

    @Column(nullable = false)
    private int units;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BloodStockEntity() {
    }

    public Long getId() {
        return id;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public int getUnits() {
        return units;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void update(int units, Instant updatedAt) {
        this.units = units;
        this.updatedAt = updatedAt;
    }
}
