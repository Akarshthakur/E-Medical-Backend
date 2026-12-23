package com.emedical.appointment;

import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.common.HospitalTime;
import com.emedical.doctor.DoctorEntity;
import com.emedical.doctor.DoctorRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SlotService {

    public record SlotView(Long id, Long doctorId, LocalDate slotDate, int tokenNo, Instant startTime,
            Instant endTime, boolean booked) {
    }

    private final DoctorSlotRepository slots;
    private final DoctorRepository doctors;
    private final HospitalTime time;

    public SlotService(DoctorSlotRepository slots, DoctorRepository doctors, HospitalTime time) {
        this.slots = slots;
        this.doctors = doctors;
        this.time = time;
    }

    @Transactional(readOnly = true)
    public List<SlotView> free(Long doctorId, LocalDate date) {
        return slots.findFree(doctorId, date, time.now()).stream().map(slot -> view(slot, false)).toList();
    }

    @Transactional(readOnly = true)
    public List<SlotView> mine(UserIdentity user, LocalDate date) {
        Long doctorId = me(user).getId();
        Set<Long> taken = slots.findTakenIds(doctorId, date);
        return slots.findByDoctorIdAndSlotDateOrderByStartTime(doctorId, date).stream()
                .map(slot -> view(slot, taken.contains(slot.getId())))
                .toList();
    }

    @Transactional
    public List<SlotView> create(UserIdentity user, LocalDate date, LocalTime from, LocalTime to, Integer minutes) {
        if (date == null || date.isBefore(time.today())) {
            throw ApiException.badRequest("Choose today or a later date.");
        }
        if (from == null || to == null || !from.isBefore(to)) {
            throw ApiException.badRequest("The end time must be after the start time.");
        }
        if (minutes == null || minutes < 5 || minutes > 120) {
            throw ApiException.badRequest("Each visit must be 5 to 120 minutes long.");
        }
        List<DoctorSlotEntity> made = create(me(user).getId(), date, from, to, minutes);
        if (made.isEmpty()) {
            throw ApiException.conflict("SLOTS_EXIST", "You already have slots at this time.");
        }
        return made.stream().map(slot -> view(slot, false)).toList();
    }

    /** Tokens continue from the last one of that day. Times the doctor already has are skipped. */
    @Transactional
    public List<DoctorSlotEntity> create(Long doctorId, LocalDate date, LocalTime from, LocalTime to, int minutes) {
        // The lock stops two requests from making overlapping slots or the same token
        DoctorEntity doctor = doctors.lockById(doctorId).orElseThrow(() -> ApiException.notFound("Doctor"));
        List<DoctorSlotEntity> existing = slots.findByDoctorIdAndSlotDateOrderByStartTime(doctorId, date);
        int token = existing.stream().mapToInt(DoctorSlotEntity::getTokenNo).max().orElse(0);
        Duration length = Duration.ofMinutes(minutes);
        Instant last = date.atTime(to).atZone(HospitalTime.ZONE).toInstant().minus(length);
        List<DoctorSlotEntity> made = new ArrayList<>();
        for (Instant start = date.atTime(from).atZone(HospitalTime.ZONE).toInstant(); !start.isAfter(last);
                start = start.plus(length)) {
            Instant begin = start;
            Instant end = start.plus(length);
            boolean overlaps = existing.stream()
                    .anyMatch(slot -> begin.isBefore(slot.getEndTime()) && end.isAfter(slot.getStartTime()));
            if (!overlaps) {
                made.add(new DoctorSlotEntity(doctor, date, ++token, begin, end));
            }
        }
        return slots.saveAllAndFlush(made);
    }

    private DoctorEntity me(UserIdentity user) {
        return doctors.findByUserId(user.userId()).orElseThrow(() -> ApiException.notFound("Doctor"));
    }

    private static SlotView view(DoctorSlotEntity slot, boolean booked) {
        return new SlotView(slot.getId(), slot.getDoctor().getId(), slot.getSlotDate(), slot.getTokenNo(),
                slot.getStartTime(), slot.getEndTime(), booked);
    }
}
