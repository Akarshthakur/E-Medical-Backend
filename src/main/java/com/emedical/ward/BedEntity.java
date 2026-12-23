package com.emedical.ward;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "beds")
public class BedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String ward;

    @Column(name = "bed_no", nullable = false, length = 20)
    private String bedNo;

    /** False while the bed is broken or being cleaned. Beds are never deleted, because old admissions need them. */
    @Column(name = "in_service", nullable = false)
    private boolean inService = true;

    protected BedEntity() {
    }

    public BedEntity(String ward, String bedNo) {
        this.ward = ward;
        this.bedNo = bedNo;
    }

    public Long getId() {
        return id;
    }

    public String getWard() {
        return ward;
    }

    public String getBedNo() {
        return bedNo;
    }

    public boolean isInService() {
        return inService;
    }

    public void setInService(boolean inService) {
        this.inService = inService;
    }
}
