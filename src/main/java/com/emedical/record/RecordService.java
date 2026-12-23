package com.emedical.record;

import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.Checks;
import com.emedical.common.FileStorage;
import com.emedical.common.FileStorage.FileType;
import com.emedical.common.FileStorage.StoredFile;
import com.emedical.common.HospitalTime;
import com.emedical.patient.PatientAccess;
import com.emedical.smart.VitalAlertService;
import com.emedical.smart.VitalAlertService.VitalAlert;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class RecordService {

    public record RecordView(Long id, Long patientId, String type, String fileName, Instant uploadedAt) {
        static RecordView of(MedicalRecordEntity record) {
            return new RecordView(record.getId(), record.getPatientId(), record.getType(), record.getFileName(),
                    record.getUploadedAt());
        }
    }

    public record VitalView(Long id, VitalType type, BigDecimal value, Instant recordedAt) {
    }

    public record Reading(VitalType type, BigDecimal value) {
    }

    public record VitalResult(List<VitalAlert> alerts) {
    }

    private final MedicalRecordRepository records;
    private final VitalRepository vitals;
    private final VitalAlertService alertService;
    private final PatientAccess access;
    private final FileStorage storage;
    private final AuditService audit;
    private final HospitalTime time;

    public RecordService(MedicalRecordRepository records, VitalRepository vitals, VitalAlertService alertService,
            PatientAccess access, FileStorage storage, AuditService audit, HospitalTime time) {
        this.records = records;
        this.vitals = vitals;
        this.alertService = alertService;
        this.access = access;
        this.storage = storage;
        this.audit = audit;
        this.time = time;
    }

    @Transactional
    public RecordView upload(UserIdentity user, MultipartFile file, String type) {
        String label = Checks.optionalText(type, 80);
        Long patientId = access.me(user).getId();
        StoredFile stored = storage.store(file, EnumSet.allOf(FileType.class));
        MedicalRecordEntity saved = records.saveAndFlush(new MedicalRecordEntity(patientId, user.userId(),
                label.isEmpty() ? "Other" : label, stored.originalName(), stored.path(), time.now()));
        audit.log(user, "UPLOAD", "medical_records", saved.getId());
        return RecordView.of(saved);
    }

    @Transactional
    public List<RecordView> forPatient(UserIdentity user, Long patientId) {
        access.check(user, patientId);
        List<MedicalRecordEntity> found = records.findByPatientIdOrderByIdDesc(patientId);
        found.forEach(record -> audit.log(user, "VIEW", "medical_records", record.getId()));
        return found.stream().map(RecordView::of).toList();
    }

    @Transactional
    public ResponseEntity<Resource> file(UserIdentity user, Long id) {
        MedicalRecordEntity record = records.findById(id).orElseThrow(() -> ApiException.notFound("File"));
        access.check(user, record.getPatientId());
        audit.log(user, "DOWNLOAD", "medical_records", id);
        return storage.download(record.getFilePath(), record.getFileName());
    }

    @Transactional
    public VitalResult addVitals(UserIdentity user, List<Reading> readings) {
        if (readings == null || readings.isEmpty()) {
            throw ApiException.badRequest("Enter at least one reading.");
        }
        if (readings.size() > 20) {
            throw ApiException.badRequest("Enter at most 20 readings at a time.");
        }
        Long patientId = access.me(user).getId();
        Instant now = time.now();
        List<VitalEntity> rows = new ArrayList<>();
        for (Reading reading : readings) {
            if (reading == null || reading.type() == null || reading.value() == null
                    || !reading.type().isPossible(reading.value())) {
                throw ApiException.badRequest("Check the numbers. One of them does not look right.");
            }
            rows.add(new VitalEntity(patientId, reading.type(),
                    reading.value().setScale(2, RoundingMode.HALF_UP), now));
        }
        vitals.saveAllAndFlush(rows).forEach(row -> audit.log(user, "CREATE", "vitals", row.getId()));
        return new VitalResult(alertService.check(readings));
    }

    @Transactional
    public List<VitalView> vitals(UserIdentity user, Long patientId) {
        access.check(user, patientId);
        // One row for the whole chart: entity_id is the patient here
        audit.log(user, "VIEW", "patient_vitals", patientId);
        return vitals.findByPatientIdOrderByRecordedAtAscIdAsc(patientId).stream()
                .map(vital -> new VitalView(vital.getId(), vital.getType(), vital.getValue(), vital.getRecordedAt()))
                .toList();
    }
}
