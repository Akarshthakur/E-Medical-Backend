package com.emedical.blood;

import com.emedical.common.ApiException;
import com.emedical.common.HospitalTime;
import java.time.Instant;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BloodStockController {

    public record BloodStockView(Long id, String bloodGroup, int units, Instant updatedAt) {
        static BloodStockView of(BloodStockEntity stock) {
            return new BloodStockView(stock.getId(), stock.getBloodGroup(), stock.getUnits(), stock.getUpdatedAt());
        }
    }

    public record UnitsRequest(Integer units) {
    }

    private final BloodStockRepository repository;
    private final HospitalTime time;

    public BloodStockController(BloodStockRepository repository, HospitalTime time) {
        this.repository = repository;
        this.time = time;
    }

    /** Public: anyone can see the units, even without login. */
    @GetMapping("/blood-stock")
    public List<BloodStockView> list() {
        return repository.findAllByOrderById().stream().map(BloodStockView::of).toList();
    }

    @PatchMapping("/admin/blood-stock/{group}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public BloodStockView update(@PathVariable String group, @RequestBody UnitsRequest request) {
        if (request.units() == null || request.units() < 0 || request.units() > 9999) {
            throw ApiException.badRequest("Units must be a number from 0 to 9999.");
        }
        BloodStockEntity stock = repository.findByBloodGroup(group)
                .orElseThrow(() -> ApiException.notFound("Blood group"));
        stock.update(request.units(), time.now());
        return BloodStockView.of(stock);
    }
}
