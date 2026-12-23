package com.emedical.lab;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.appointment.AppointmentService;
import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.FileStorage;
import com.emedical.common.FileStorage.FileType;
import com.emedical.common.FileStorage.StoredFile;
import com.emedical.common.HospitalTime;
import com.emedical.patient.PatientAccess;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LabService {

    public record LabOrderView(Long id, Long appointmentId, Long labTestId, String testName, LabOrderStatus status,
            String fileName, Instant createdAt, Long patientId, String patientName, String uhid, String doctorName) {
    }

    private final LabOrderRepository orders;
    private final LabTestRepository tests;
    private final AppointmentService appointments;
    private final PatientAccess access;
    private final FileStorage storage;
    private final AuditService audit;
    private final HospitalTime time;

    public LabService(LabOrderRepository orders, LabTestRepository tests, AppointmentService appointments,
            PatientAccess access, FileStorage storage, AuditService audit, HospitalTime time) {
        this.orders = orders;
        this.tests = tests;
        this.appointments = appointments;
        this.access = access;
        this.storage = storage;
        this.audit = audit;
        this.time = time;
    }

    @Transactional
    public LabOrderView order(UserIdentity doctor, Long appointmentId, Long labTestId) {
        AppointmentEntity visit = appointments.lockOpenVisit(doctor, appointmentId,
                "Start the visit before you order a test.");
        LabTestEntity test = (labTestId == null ? null : tests.findById(labTestId).orElse(null));
        if (test == null) {
            throw ApiException.badRequest("Choose a test.");
        }
        if (orders.existsByAppointmentIdAndLabTestId(visit.getId(), labTestId)) {
            throw ApiException.conflict("ALREADY_ORDERED", "This test is already ordered.");
        }
        LabOrderEntity order = orders.saveAndFlush(new LabOrderEntity(visit, test, time.now()));
        audit.log(doctor, "CREATE", "lab_orders", order.getId());
        return view(order);
    }

    @Transactional(readOnly = true)
    public List<LabOrderView> list(LabOrderStatus status) {
        return orders.findByStatus(status).stream().map(LabService::view).toList();
    }

    @Transactional
    public List<LabOrderView> forPatient(UserIdentity user, Long patientId) {
        access.check(user, patientId);
        List<LabOrderEntity> found = orders.findForPatient(patientId);
        found.forEach(order -> audit.log(user, "VIEW", "lab_orders", order.getId()));
        return found.stream().map(LabService::view).toList();
    }

    @Transactional
    public LabOrderView upload(UserIdentity user, Long id, MultipartFile file) {
        LabOrderEntity order = orders.lockById(id).orElseThrow(() -> ApiException.notFound("Test order"));
        if (order.getStatus() != LabOrderStatus.ORDERED) {
            throw ApiException.conflict("ALREADY_REPORTED", "This test already has a report.");
        }
        StoredFile stored = storage.store(file, Set.of(FileType.PDF));
        order.addReport(stored.path(), stored.originalName(), user.userId());
        audit.log(user, "UPLOAD", "lab_orders", id);
        return view(order);
    }

    @Transactional
    public ResponseEntity<Resource> report(UserIdentity user, Long id) {
        LabOrderEntity order = orders.findDetailed(id).orElseThrow(() -> ApiException.notFound("Report"));
        access.check(user, order.getAppointment().getPatient().getId());
        if (order.getStatus() != LabOrderStatus.REPORTED) {
            throw ApiException.notFound("Report");
        }
        audit.log(user, "DOWNLOAD", "lab_orders", id);
        return storage.download(order.getReportPath(), order.getFileName());
    }

    private static LabOrderView view(LabOrderEntity order) {
        AppointmentEntity visit = order.getAppointment();
        return new LabOrderView(order.getId(), visit.getId(), order.getLabTest().getId(),
                order.getLabTest().getName(), order.getStatus(), order.getFileName(), order.getCreatedAt(),
                visit.getPatient().getId(), visit.getPatient().getUser().getFullName(), visit.getPatient().getUhid(),
                visit.getSlot().getDoctor().getUser().getFullName());
    }
}
