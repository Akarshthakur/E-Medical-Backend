package com.emedical.smart;

import com.emedical.user.DepartmentEntity;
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
@Table(name = "symptom_rules")
public class SymptomRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String keyword;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private DepartmentEntity department;

    @Column(nullable = false)
    private int weight;

    @Column(nullable = false)
    private boolean emergency;

    protected SymptomRuleEntity() {
    }

    public Long getId() {
        return id;
    }

    public String getKeyword() {
        return keyword;
    }

    public DepartmentEntity getDepartment() {
        return department;
    }

    public int getWeight() {
        return weight;
    }

    public boolean isEmergency() {
        return emergency;
    }
}
