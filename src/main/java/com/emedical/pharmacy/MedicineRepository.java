package com.emedical.pharmacy;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MedicineRepository extends JpaRepository<MedicineEntity, Long> {

    List<MedicineEntity> findAllByOrderById();

    @Query("select m from MedicineEntity m where m.stock <= m.reorderLevel order by m.id")
    List<MedicineEntity> findLowStock();

    /** Checks and reduces in one statement. 0 rows updated means low stock. */
    @Modifying(flushAutomatically = true)
    @Query("update MedicineEntity m set m.stock = m.stock - :quantity where m.id = :id and m.stock >= :quantity")
    int takeStock(Long id, int quantity);

    /** Adding is safer than replacing when two people work together. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MedicineEntity m set m.stock = m.stock + :quantity where m.id = :id and m.stock <= 2000000000")
    int addStock(Long id, int quantity);
}
