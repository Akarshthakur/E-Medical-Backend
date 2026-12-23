package com.emedical.appointment;

import com.emedical.auth.Role;
import com.emedical.auth.UserIdentity;
import com.emedical.billing.BillingService;
import com.emedical.common.ApiException;
import com.emedical.common.Checks;
import com.emedical.common.HospitalTime;
import com.emedical.doctor.DoctorRepository;
import com.emedical.notification.ReminderService;
import com.emedical.patient.PatientAccess;
import com.emedical.patient.PatientEntity;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {

    private static final Duration CANCEL_LIMIT = Duration.ofHours(2);

    private final AppointmentRepository appointments;
    private final DoctorSlotRepository slots;
    private final DoctorRepository doctors;
    private final PatientAccess access;
    private final VisitMapper mapper;
    private final BillingService billing;
    private final ReminderService reminders;
    private final HospitalTime time;

    public AppointmentService(AppointmentRepository appointments, DoctorSlotRepository slots,
            DoctorRepository doctors, PatientAccess access, VisitMapper mapper, BillingService billing,
            ReminderService reminders, HospitalTime time) {
        this.appointments = appointments;
        this.slots = slots;
        this.doctors = doctors;
        this.access = access;
        this.mapper = mapper;
        this.billing = billing;
        this.reminders = reminders;
        this.time = time;
    }

    @Transactional
    public VisitView book(UserIdentity user, Long slotId, String reason) {
        // The patient comes from the login token, not from the request
        PatientEntity patient = access.me(user);
        if (slotId == null) {
            throw ApiException.badRequest("Choose a time first.");
        }
        DoctorSlotEntity slot = slots.findDetailed(slotId).orElseThrow(() -> ApiException.notFound("Slot"));
        if (!slot.getStartTime().isAfter(time.now()) || !slot.getDoctor().isVerified()
                || !slot.getDoctor().getUser().isEnabled()) {
            throw ApiException.badRequest("This slot is not available. Choose another.");
        }
        String text = Checks.text(reason, 1000, "Write the reason for your visit.");
        AppointmentEntity saved;
        try {
            // Insert now. The unique index one_active_booking rejects a second booking.
            saved = appointments.saveAndFlush(new AppointmentEntity(slot, patient, text, time.now()));
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("SLOT_TAKEN", "Slot already booked. Choose another.");
        }
        reminders.schedule(saved);
        return mapper.view(saved, null, user);
    }

    @Transactional(readOnly = true)
    public List<VisitView> mine(UserIdentity user, LocalDate date) {
        return mapper.views(user.role() == Role.PATIENT
                ? appointments.findForPatient(user.userId(), date)
                : appointments.findForDoctor(user.userId(), date), user);
    }

    @Transactional(readOnly = true)
    public VisitView get(UserIdentity user, Long id) {
        AppointmentEntity visit = appointments.findDetailed(id).orElseThrow(() -> ApiException.notFound("Visit"));
        checkOwner(user, visit);
        return mapper.view(visit, user);
    }

    @Transactional
    public VisitView cancel(UserIdentity user, Long id) {
        AppointmentEntity visit = lockOwn(user, id);
        if (visit.getStatus() != AppointmentStatus.BOOKED) {
            throw ApiException.conflict("WRONG_STATE", "Only a booked visit can be cancelled.");
        }
        if (visit.getSlot().getStartTime().minus(CANCEL_LIMIT).isBefore(time.now())) {
            throw ApiException.conflict("TOO_LATE", "You can cancel only up to 2 hours before the visit.");
        }
        visit.moveTo(AppointmentStatus.CANCELLED);
        reminders.cancel(visit.getId());
        return mapper.view(visit, user);
    }

    /** The doctor starts, finishes or marks the patient absent. */
    @Transactional
    public VisitView changeStatus(UserIdentity user, Long id, AppointmentStatus next) {
        if (next == null) {
            throw ApiException.badRequest("Choose the new status.");
        }
        AppointmentEntity visit = lockOwn(user, id);
        if (next == AppointmentStatus.CANCELLED || !visit.getStatus().canMoveTo(next)) {
            throw ApiException.conflict("WRONG_STATE", "This change is not allowed for this visit.");
        }
        if (visit.getSlot().getSlotDate().isAfter(time.today())) {
            throw ApiException.conflict("TOO_EARLY", "This visit is on a later day.");
        }
        if (next == AppointmentStatus.IN_CONSULTATION) {
            Long doctorId = visit.getSlot().getDoctor().getId();
            doctors.lockById(doctorId); // two clicks at once must not call in two patients
            if (appointments.isDoctorBusy(doctorId)) {
                throw ApiException.conflict("DOCTOR_BUSY",
                        "Finish the current visit before you call the next patient.");
            }
        }
        visit.moveTo(next);
        reminders.cancel(visit.getId());
        if (next == AppointmentStatus.COMPLETED) {
            billing.createFor(visit);
        }
        return mapper.view(visit, user);
    }

    /** Locks the doctor's visit and checks that the consultation is running. */
    @Transactional
    public AppointmentEntity lockOpenVisit(UserIdentity doctor, Long id, String closedMessage) {
        AppointmentEntity visit = lockOwn(doctor, id);
        if (visit.getStatus() != AppointmentStatus.IN_CONSULTATION) {
            throw ApiException.conflict("WRONG_STATE", closedMessage);
        }
        return visit;
    }

    private AppointmentEntity lockOwn(UserIdentity user, Long id) {
        if (id == null) {
            throw ApiException.badRequest("Choose a visit first.");
        }
        AppointmentEntity visit = appointments.lockById(id).orElseThrow(() -> ApiException.notFound("Visit"));
        checkOwner(user, visit);
        return visit;
    }

    private static void checkOwner(UserIdentity user, AppointmentEntity visit) {
        Long owner = user.role() == Role.PATIENT
                ? visit.getPatient().getUser().getId()
                : visit.getSlot().getDoctor().getUser().getId();
        if (!owner.equals(user.userId())) {
            throw ApiException.forbidden();
        }
    }
}
