package com.emedical.pharmacy;

import com.emedical.appointment.AppointmentStatus;
import com.emedical.auth.UserIdentity;
import com.emedical.billing.BillingService;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.prescription.PrescriptionEntity;
import com.emedical.prescription.PrescriptionItemEntity;
import com.emedical.prescription.PrescriptionMapper;
import com.emedical.prescription.PrescriptionRepository;
import com.emedical.prescription.PrescriptionStatus;
import com.emedical.prescription.PrescriptionView;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PharmacyService {

    public record MedicineView(Long id, String name, String genericName, BigDecimal unitPrice, int stock,
            int reorderLevel) {

        public static MedicineView of(MedicineEntity medicine) {
            return new MedicineView(medicine.getId(), medicine.getName(), medicine.getGenericName(),
                    medicine.getUnitPrice(), medicine.getStock(), medicine.getReorderLevel());
        }
    }

    private final PrescriptionRepository prescriptions;
    private final MedicineRepository medicines;
    private final PrescriptionMapper mapper;
    private final BillingService billing;
    private final AuditService audit;

    public PharmacyService(PrescriptionRepository prescriptions, MedicineRepository medicines,
            PrescriptionMapper mapper, BillingService billing, AuditService audit) {
        this.prescriptions = prescriptions;
        this.medicines = medicines;
        this.mapper = mapper;
        this.billing = billing;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<PrescriptionView> list(UserIdentity user, PrescriptionStatus status) {
        return prescriptions.findByStatus(status).stream()
                .map(prescription -> mapper.view(prescription, user).forPharmacist())
                .toList();
    }

    /** Gives all medicines of one prescription, or none of them. */
    @Transactional
    public void dispense(UserIdentity user, Long id) {
        // The lock makes a second click wait, and then it sees DISPENSED
        PrescriptionEntity prescription = prescriptions.lockById(id)
                .orElseThrow(() -> ApiException.notFound("Prescription"));
        if (prescription.getStatus() != PrescriptionStatus.ISSUED) {
            throw ApiException.conflict("ALREADY_GIVEN", "These medicines were already given.");
        }
        if (prescription.getAppointment().getStatus() != AppointmentStatus.COMPLETED) {
            throw ApiException.conflict("VISIT_OPEN", "The doctor has not finished this visit yet.");
        }
        BigDecimal total = BigDecimal.ZERO;
        // The same order everywhere, so two pharmacists never block each other
        List<PrescriptionItemEntity> items = prescription.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getMedicine().getId()))
                .toList();
        for (PrescriptionItemEntity item : items) {
            MedicineEntity medicine = item.getMedicine();
            if (medicines.takeStock(medicine.getId(), item.getQuantity()) == 0) {
                throw ApiException.conflict("LOW_STOCK", "Not enough " + medicine.getName() + " in stock. Needed: "
                        + item.getQuantity() + ".");
            }
            total = total.add(medicine.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        prescription.markDispensed();
        billing.addMedicines(prescription.getAppointment().getId(), total);
        audit.log(user, "DISPENSE", "prescriptions", id);
    }

    @Transactional
    public MedicineView addStock(Long id, Integer add) {
        if (add == null || add < 1 || add > 100_000) {
            throw ApiException.badRequest("Enter how many units you received.");
        }
        if (!medicines.existsById(id)) {
            throw ApiException.notFound("Medicine");
        }
        if (medicines.addStock(id, add) == 0) {
            throw ApiException.badRequest("The stock number is too large.");
        }
        return medicines.findById(id).map(MedicineView::of).orElseThrow(() -> ApiException.notFound("Medicine"));
    }
}
