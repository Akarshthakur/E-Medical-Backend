package com.emedical.smart;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SymptomRuleRepository extends JpaRepository<SymptomRuleEntity, Long> {

    @Query("select r from SymptomRuleEntity r left join fetch r.department order by r.id")
    List<SymptomRuleEntity> findAllWithDepartment();
}
