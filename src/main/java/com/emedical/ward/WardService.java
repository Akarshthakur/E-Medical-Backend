package com.emedical.ward;

import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.Checks;
import com.emedical.common.HospitalTime;
import com.emedical.doctor.DoctorEntity;
import com.emedical.doctor.DoctorRepository;
import com.emedical.patient.PatientEntity;
import com.emedical.patient.PatientRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Beds, admission and discharge (FR-24). */
@Service
public class WardService {

    public record AdmissionView(Long id, Long bedId, String ward, String bedNo, String patientName, String uhid,
            String doctorName, String reason, Instant admittedAt, Instant dischargedAt) {
        static AdmissionView of(AdmissionEntity row) {
            return new AdmissionView(row.getId(), row.getBed().getId(), row.getBed().getWard(),
                    row.getBed().getBedNo(), row.getPatient().getUser().getFullName(), row.getPatient().getUhid(),
                    row.getDoctor().getUser().getFullName(), row.getReason(), row.getAdmittedAt(),
                    row.getDischargedAt());
        }
    }

    /** admission is null while the bed is empty. */
    public record BedView(Long id, String ward, String bedNo, boolean inService, AdmissionView admission) {
    }

    /** Only what the admin needs to be sure it is the right person. No medical data. */
    public record PatientMatch(Long id, String uhid, String fullName, LocalDate dateOfBirth, String gender,
            boolean admitted) {
    }

    public record BedRequest(String ward, String bedNo) {
    }

    public record AdmitRequest(Long bedId, Long patientId, Long doctorId, String reason) {
    }

    private static final int MATCHES = 10;

    private final BedRepository beds;
    private final AdmissionRepository admissions;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final AuditService audit;
    private final HospitalTime time;

    public WardService(BedRepository beds, AdmissionRepository admissions, PatientRepository patients,
            DoctorRepository doctors, AuditService audit, HospitalTime time) {
        this.beds = beds;
        this.admissions = admissions;
        this.patients = patients;
        this.doctors = doctors;
        this.audit = audit;
        this.time = time;
    }

    @Transactional(readOnly = true)
    public List<BedView> beds() {
        Map<Long, AdmissionView> current = admissions.findByDischargedAtIsNull().stream().map(AdmissionView::of)
                .collect(Collectors.toMap(AdmissionView::bedId, Function.identity()));
        return beds.findAllByOrderByWardAscIdAsc().stream()
                .map(bed -> view(bed, current.get(bed.getId()))).toList();
    }

    @Transactional
    public BedView addBed(UserIdentity admin, BedRequest request) {
        String typed = Checks.text(request.ward(), 80, "Write the ward name.");
        String bedNo = Checks.text(request.bedNo(), 20, "Write the bed number.");
        // "icu" joins the ward "ICU" that is already there
        String ward = beds.findFirstByWardIgnoreCase(typed).map(BedEntity::getWard).orElse(typed);
        if (beds.existsByWardIgnoreCaseAndBedNoIgnoreCase(ward, bedNo)) {
            throw ApiException.conflict("ALREADY_ADDED", "This ward already has a bed with this number.");
        }
        BedEntity saved = beds.saveAndFlush(new BedEntity(ward, bedNo));
        audit.log(admin, "CREATE", "beds", saved.getId());
        return view(saved, null);
    }

    @Transactional
    public BedView setInService(UserIdentity admin, Long id, Boolean inService) {
        if (inService == null) {
            throw ApiException.badRequest("Choose in use or out of use.");
        }
        BedEntity bed = beds.lockById(id).orElseThrow(() -> ApiException.notFound("Bed"));
        if (admissions.existsByBedIdAndDischargedAtIsNull(id)) {
            throw ApiException.conflict("BED_TAKEN", "A patient is in this bed. Discharge the patient first.");
        }
        if (bed.isInService() != inService) {
            bed.setInService(inService);
            audit.log(admin, inService ? "ENABLE" : "DISABLE", "beds", id);
        }
        return view(bed, null);
    }

    /** Finds patients by a part of the name or UHID. */
    @Transactional(readOnly = true)
    public List<PatientMatch> findPatients(String input) {
        String text = Checks.optionalText(input, 160);
        if (text.length() < 2) {
            throw ApiException.badRequest("Write at least 2 letters of the name or UHID.");
        }
        return patients.search(text, Limit.of(MATCHES)).stream()
                .map(patient -> new PatientMatch(patient.getId(), patient.getUhid(), patient.getUser().getFullName(),
                        patient.getDateOfBirth(), patient.getGender(),
                        admissions.existsByPatientIdAndDischargedAtIsNull(patient.getId())))
                .toList();
    }

    @Transactional
    public AdmissionView admit(UserIdentity admin, AdmitRequest request) {
        if (request.bedId() == null || request.patientId() == null || request.doctorId() == null) {
            throw ApiException.badRequest("Choose the patient, the bed and the doctor.");
        }
        String reason = Checks.text(request.reason(), 1000, "Write the reason for the admission.");
        PatientEntity patient = patients.findById(request.patientId())
                .orElseThrow(() -> ApiException.notFound("Patient"));
        DoctorEntity doctor = doctors.findById(request.doctorId())
                .filter(row -> row.isVerified() && row.getUser().isEnabled())
                .orElseThrow(() -> ApiException.notFound("Doctor"));
        // The lock makes a second admin wait here, so they get a clear answer
        BedEntity bed = beds.lockById(request.bedId()).orElseThrow(() -> ApiException.notFound("Bed"));
        if (!bed.isInService()) {
            throw ApiException.conflict("BED_OUT_OF_USE", "This bed is out of use. Choose another bed.");
        }
        if (admissions.existsByBedIdAndDischargedAtIsNull(bed.getId())) {
            throw ApiException.conflict("BED_TAKEN", "Another patient is already in this bed. Choose another bed.");
        }
        if (admissions.existsByPatientIdAndDischargedAtIsNull(patient.getId())) {
            throw alreadyAdmitted();
        }
        AdmissionEntity saved;
        try {
            saved = admissions.saveAndFlush(new AdmissionEntity(bed, patient, doctor, reason, time.now()));
        } catch (DataIntegrityViolationException exception) {
            // The bed is locked, so only the same patient in another bed at the same moment gets here
            throw alreadyAdmitted();
        }
        audit.log(admin, "ADMIT", "admissions", saved.getId());
        return AdmissionView.of(saved);
    }

    @Transactional
    public AdmissionView discharge(UserIdentity admin, Long id) {
        AdmissionEntity admission = admissions.lockById(id).orElseThrow(() -> ApiException.notFound("Admission"));
        if (admission.getDischargedAt() != null) {
            throw ApiException.conflict("ALREADY_DISCHARGED", "This patient is already discharged.");
        }
        admission.discharge(time.now());
        audit.log(admin, "DISCHARGE", "admissions", id);
        return AdmissionView.of(admission);
    }

    /** The last 50 stays that ended, newest first. */
    @Transactional(readOnly = true)
    public List<AdmissionView> discharged() {
        return admissions.findTop50ByDischargedAtIsNotNullOrderByDischargedAtDescIdDesc().stream()
                .map(AdmissionView::of).toList();
    }

    private static ApiException alreadyAdmitted() {
        return ApiException.conflict("ALREADY_ADMITTED", "This patient is already admitted in another bed.");
    }

    private static BedView view(BedEntity bed, AdmissionView admission) {
        return new BedView(bed.getId(), bed.getWard(), bed.getBedNo(), bed.isInService(), admission);
    }
}
