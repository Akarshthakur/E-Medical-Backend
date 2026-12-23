package com.emedical.prescription;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.appointment.AppointmentService;
import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.Checks;
import com.emedical.common.HospitalTime;
import com.emedical.patient.PatientAccess;
import com.emedical.pharmacy.MedicineEntity;
import com.emedical.pharmacy.MedicineRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrescriptionService {

    public record ItemRequest(Long medicineId, String dosage, Integer days, Integer quantity) {
    }

    public record PrescriptionRequest(Long appointmentId, String diagnosis, String advice,
            String allergyOverrideReason, List<ItemRequest> items) {
    }

    private static final String ROW_MESSAGE = "Fill in medicine, dosage, days and quantity in every row.";

    private final PrescriptionRepository prescriptions;
    private final MedicineRepository medicines;
    private final AppointmentService appointments;
    private final AllergyChecker allergyChecker;
    private final PatientAccess access;
    private final PrescriptionMapper mapper;
    private final AuditService audit;
    private final HospitalTime time;

    public PrescriptionService(PrescriptionRepository prescriptions, MedicineRepository medicines,
            AppointmentService appointments, AllergyChecker allergyChecker, PatientAccess access,
            PrescriptionMapper mapper, AuditService audit, HospitalTime time) {
        this.prescriptions = prescriptions;
        this.medicines = medicines;
        this.appointments = appointments;
        this.allergyChecker = allergyChecker;
        this.access = access;
        this.mapper = mapper;
        this.audit = audit;
        this.time = time;
    }

    @Transactional
    public PrescriptionView create(UserIdentity doctor, PrescriptionRequest request) {
        AppointmentEntity visit = appointments.lockOpenVisit(doctor, request.appointmentId(),
                "Start the visit before you write a prescription.");
        if (prescriptions.existsByAppointmentId(visit.getId())) {
            throw ApiException.conflict("ALREADY_WRITTEN", "This visit already has a prescription.");
        }
        String diagnosis = Checks.text(request.diagnosis(), 2000, "Write the diagnosis.");
        String advice = Checks.optionalText(request.advice(), 2000);
        String reason = Checks.optionalText(request.allergyOverrideReason(), 1000);
        Map<Long, MedicineEntity> chosen = checkItems(request.items());

        List<String> clashes = allergyChecker.findConflicts(visit.getPatient().getId(), chosen.values());
        if (!clashes.isEmpty() && reason.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "ALLERGY",
                    "The patient is allergic to: " + String.join(", ", clashes) + ".", clashes);
        }

        PrescriptionEntity prescription = new PrescriptionEntity(visit, diagnosis, advice,
                clashes.isEmpty() ? null : reason, time.now());
        for (ItemRequest item : request.items()) {
            prescription.addItem(chosen.get(item.medicineId()), Checks.optionalText(item.dosage(), 240),
                    item.days(), item.quantity());
        }
        prescriptions.saveAndFlush(prescription);
        audit.log(doctor, "CREATE", "prescriptions", prescription.getId());
        return mapper.view(prescription, doctor);
    }

    @Transactional
    public PrescriptionView get(UserIdentity user, Long id) {
        PrescriptionEntity prescription = prescriptions.findDetailed(id)
                .orElseThrow(() -> ApiException.notFound("Prescription"));
        access.check(user, prescription.getAppointment().getPatient().getId());
        audit.log(user, "VIEW", "prescriptions", id);
        return mapper.view(prescription, user);
    }

    @Transactional
    public List<PrescriptionView> forPatient(UserIdentity user, Long patientId) {
        access.check(user, patientId);
        List<PrescriptionEntity> found = prescriptions.findForPatient(patientId);
        found.forEach(prescription -> audit.log(user, "VIEW", "prescriptions", prescription.getId()));
        return found.stream().map(prescription -> mapper.view(prescription, user)).toList();
    }

    private Map<Long, MedicineEntity> checkItems(List<ItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw ApiException.badRequest("Add at least one medicine.");
        }
        if (items.size() > 50) {
            throw ApiException.badRequest("Use at most 50 medicines in one prescription.");
        }
        for (ItemRequest item : items) {
            if (item == null || item.medicineId() == null || item.days() == null || item.days() < 1
                    || item.days() > 365 || item.quantity() == null || item.quantity() < 1
                    || item.quantity() > 1000) {
                throw ApiException.badRequest(ROW_MESSAGE);
            }
            Checks.text(item.dosage(), 240, ROW_MESSAGE);
        }
        List<Long> ids = items.stream().map(ItemRequest::medicineId).distinct().toList();
        Map<Long, MedicineEntity> found = medicines.findAllById(ids).stream()
                .collect(Collectors.toMap(MedicineEntity::getId, Function.identity()));
        if (found.size() != ids.size()) {
            throw ApiException.badRequest(ROW_MESSAGE);
        }
        return found;
    }
}
