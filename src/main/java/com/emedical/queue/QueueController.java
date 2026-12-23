package com.emedical.queue;

import com.emedical.appointment.AppointmentRepository;
import com.emedical.appointment.AppointmentRepository.QueueRow;
import com.emedical.appointment.AppointmentStatus;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Token numbers only. Names and reasons are never sent. */
@RestController
public class QueueController {

    public record QueueView(Integer nowServing, List<Integer> waiting, List<Integer> done) {
    }

    private final AppointmentRepository appointments;

    public QueueController(AppointmentRepository appointments) {
        this.appointments = appointments;
    }

    @GetMapping("/api/v1/doctors/{id}/queue")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public QueueView queue(@PathVariable Long id, @RequestParam LocalDate date) {
        List<QueueRow> rows = appointments.findQueue(id, date);
        return new QueueView(
                tokens(rows, AppointmentStatus.IN_CONSULTATION).stream().findFirst().orElse(null),
                tokens(rows, AppointmentStatus.BOOKED),
                tokens(rows, AppointmentStatus.COMPLETED));
    }

    private static List<Integer> tokens(List<QueueRow> rows, AppointmentStatus status) {
        return rows.stream().filter(row -> row.getStatus() == status).map(QueueRow::getTokenNo).toList();
    }
}
