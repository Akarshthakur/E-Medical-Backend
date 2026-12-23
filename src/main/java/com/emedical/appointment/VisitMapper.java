package com.emedical.appointment;

import com.emedical.auth.UserIdentity;
import com.emedical.billing.PaymentSettings;
import com.emedical.doctor.DoctorView;
import com.emedical.patient.PatientEntity;
import com.emedical.prescription.PrescriptionRepository;
import com.emedical.prescription.PrescriptionRepository.PrescriptionLink;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Turns appointments into the JSON that the pages use. */
@Component
public class VisitMapper {

    private final PrescriptionRepository prescriptions;
    private final PaymentSettings payment;

    public VisitMapper(PrescriptionRepository prescriptions, PaymentSettings payment) {
        this.prescriptions = prescriptions;
        this.payment = payment;
    }

    public VisitView view(AppointmentEntity appointment, UserIdentity viewer) {
        return views(List.of(appointment), viewer).getFirst();
    }

    public List<VisitView> views(List<AppointmentEntity> appointments, UserIdentity viewer) {
        if (appointments.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> prescriptionIds = prescriptions
                .findLinks(appointments.stream().map(AppointmentEntity::getId).toList()).stream()
                .collect(Collectors.toMap(PrescriptionLink::getAppointmentId, PrescriptionLink::getPrescriptionId));
        return appointments.stream()
                .map(appointment -> view(appointment, prescriptionIds.get(appointment.getId()), viewer))
                .toList();
    }

    public VisitView view(AppointmentEntity appointment, Long prescriptionId, UserIdentity viewer) {
        DoctorSlotEntity slot = appointment.getSlot();
        PatientEntity patient = appointment.getPatient();
        return new VisitView(appointment.getId(), slot.getId(), patient.getId(), appointment.getReason(),
                appointment.getStatus(), appointment.getCreatedAt(), slot.getTokenNo(), slot.getSlotDate(),
                slot.getStartTime(), DoctorView.of(slot.getDoctor(), payment.showsPricesTo(viewer)),
                patient.getUser().getFullName(), patient.getUhid(), prescriptionId);
    }
}
