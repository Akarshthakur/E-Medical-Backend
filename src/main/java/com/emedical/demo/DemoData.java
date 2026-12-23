package com.emedical.demo;

import com.emedical.appointment.AppointmentEntity;
import com.emedical.appointment.AppointmentRepository;
import com.emedical.appointment.AppointmentStatus;
import com.emedical.appointment.DoctorSlotEntity;
import com.emedical.appointment.DoctorSlotRepository;
import com.emedical.appointment.SlotService;
import com.emedical.auth.Role;
import com.emedical.auth.UserEntity;
import com.emedical.auth.UserRepository;
import com.emedical.blood.BloodStockEntity;
import com.emedical.blood.BloodStockRepository;
import com.emedical.common.HospitalTime;
import com.emedical.doctor.DoctorEntity;
import com.emedical.doctor.DoctorRepository;
import com.emedical.patient.PatientAllergyEntity;
import com.emedical.patient.PatientAllergyRepository;
import com.emedical.patient.PatientEntity;
import com.emedical.patient.PatientRepository;
import com.emedical.pharmacy.MedicineEntity;
import com.emedical.pharmacy.MedicineRepository;
import com.emedical.prescription.PrescriptionEntity;
import com.emedical.prescription.PrescriptionRepository;
import com.emedical.record.VitalEntity;
import com.emedical.record.VitalRepository;
import com.emedical.record.VitalType;
import com.emedical.user.DepartmentEntity;
import com.emedical.user.DepartmentRepository;
import com.emedical.ward.AdmissionEntity;
import com.emedical.ward.AdmissionRepository;
import com.emedical.ward.BedEntity;
import com.emedical.ward.BedRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Made-up people for the project demo, the same ones as in the website's demo mode.
 * Runs only with the "demo" profile. The password is public, so never use this profile on a real server.
 */
@Component
@Profile("demo")
public class DemoData implements ApplicationRunner {

    private static final LocalTime OPEN = LocalTime.of(10, 0);
    private static final LocalTime CLOSE = LocalTime.of(13, 0);

    private final UserRepository users;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final PatientAllergyRepository allergies;
    private final DepartmentRepository departments;
    private final DoctorSlotRepository slots;
    private final SlotService slotService;
    private final AppointmentRepository appointments;
    private final PrescriptionRepository prescriptions;
    private final MedicineRepository medicines;
    private final BloodStockRepository blood;
    private final VitalRepository vitals;
    private final BedRepository beds;
    private final AdmissionRepository admissions;
    private final HospitalTime time;
    private final String passwordHash;

    public DemoData(UserRepository users, DoctorRepository doctors, PatientRepository patients,
            PatientAllergyRepository allergies, DepartmentRepository departments, DoctorSlotRepository slots,
            SlotService slotService, AppointmentRepository appointments, PrescriptionRepository prescriptions,
            MedicineRepository medicines, BloodStockRepository blood, VitalRepository vitals, BedRepository beds,
            AdmissionRepository admissions, HospitalTime time, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.doctors = doctors;
        this.patients = patients;
        this.allergies = allergies;
        this.departments = departments;
        this.slots = slots;
        this.slotService = slotService;
        this.appointments = appointments;
        this.prescriptions = prescriptions;
        this.medicines = medicines;
        this.blood = blood;
        this.vitals = vitals;
        this.beds = beds;
        this.admissions = admissions;
        this.time = time;
        this.passwordHash = passwordEncoder.encode("demo1234");
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!users.existsByEmail("doctor@demo.in")) {
            seed();
        }
        if (beds.count() == 0) {
            wards();
        }
        addUpcomingSlots();
    }

    private void seed() {
        stock(); // first, because the stock update clears loaded entities
        user("admin@demo.in", "Hospital Admin", Role.ADMIN);
        user("lab@demo.in", "Lab Desk", Role.LAB);
        user("pharmacy@demo.in", "Pharmacy Counter", Role.PHARMACIST);

        List<DepartmentEntity> all = departments.findAll(Sort.by("id"));
        DoctorEntity main = doctor("doctor@demo.in", "Dr. Kavita Sample", all.get(0), "MBBS, MD", 300, true);
        doctor("heart@demo.in", "Dr. Arvind Demo", all.get(1), "MBBS, MD, DM", 700, true);
        doctor("skin@demo.in", "Dr. Neha Sample", all.get(2), "MBBS, MD", 500, true);
        doctor("bones@demo.in", "Dr. Farhan Demo", all.get(3), "MBBS, MS", 500, true);
        doctor("child@demo.in", "Dr. Lakshmi Sample", all.get(4), "MBBS, MD", 400, true);
        doctor("ent@demo.in", "Dr. Joseph Demo", all.get(5), "MBBS, MS", 450, true);
        doctor("eye@demo.in", "Dr. Pooja Sample", all.get(6), "MBBS, MS", 450, true);
        doctor("newdoctor@demo.in", "Dr. Manish Demo", all.get(0), "MBBS", 250, false);

        PatientEntity riya = patient("patient@demo.in", "Riya Sample", LocalDate.of(2001, 4, 12), "Female", "B+");
        PatientEntity mohan = patient("p2@demo.in", "Mohan Demo", LocalDate.of(1974, 9, 2), "Male", "O+");
        PatientEntity sunita = patient("p3@demo.in", "Sunita Sample", LocalDate.of(1988, 1, 25), "Female", "A+");
        PatientEntity imran = patient("p4@demo.in", "Imran Demo", LocalDate.of(1995, 11, 8), "Male", "AB+");
        PatientEntity asha = patient("p5@demo.in", "Asha Sample", LocalDate.of(1966, 6, 19), "Female", "O-");
        allergies.save(new PatientAllergyEntity(riya.getId(), "Amoxicillin"));

        // Today's queue: 1 finished, 1 with the doctor, 3 waiting
        LocalDate today = time.today();
        List<DoctorSlotEntity> queue = slotService.create(main.getId(), today, OPEN, CLOSE, 15);
        book(queue.get(0), mohan, "Cough for one week",
                AppointmentStatus.IN_CONSULTATION, AppointmentStatus.COMPLETED);
        book(queue.get(1), sunita, "Headache", AppointmentStatus.IN_CONSULTATION);
        book(queue.get(2), imran, "Stomach pain");
        book(queue.get(3), asha, "Follow-up visit");
        book(queue.get(4), riya, "Fever for two days");

        // One old visit with a prescription
        DoctorSlotEntity old = slotService.create(main.getId(), today.minusDays(20), OPEN, OPEN.plusMinutes(15), 15)
                .getFirst();
        AppointmentEntity visit = book(old, riya, "Tiredness",
                AppointmentStatus.IN_CONSULTATION, AppointmentStatus.COMPLETED);
        PrescriptionEntity prescription = new PrescriptionEntity(visit, "Viral fever, recovering",
                "Rest and drink water.", null, old.getStartTime());
        prescription.addItem(medicine("Paracetamol 500 mg"), "1 tablet, morning and night", 3, 6);
        prescription.markDispensed();
        prescriptions.save(prescription);

        int[][] readings = {{118, 76, 74}, {121, 79, 78}, {119, 77, 72}, {124, 81, 80}, {120, 78, 75}};
        for (int i = 0; i < readings.length; i++) {
            Instant when = time.now().minus(Duration.ofDays((readings.length - i) * 3L));
            vitals.save(new VitalEntity(riya.getId(), VitalType.BP_SYSTOLIC, BigDecimal.valueOf(readings[i][0]), when));
            vitals.save(new VitalEntity(riya.getId(), VitalType.BP_DIASTOLIC, BigDecimal.valueOf(readings[i][1]), when));
            vitals.save(new VitalEntity(riya.getId(), VitalType.PULSE, BigDecimal.valueOf(readings[i][2]), when));
        }
    }

    private void stock() {
        Map<String, Integer> units = Map.of("Paracetamol 500 mg", 400, "Amoxicillin 500 mg", 150,
                "Ibuprofen 400 mg", 200, "Cetirizine 10 mg", 18, "Pantoprazole 40 mg", 120, "ORS sachet", 60,
                "Calamine lotion", 5);
        for (MedicineEntity medicine : medicines.findAll()) {
            if (medicine.getStock() == 0 && units.containsKey(medicine.getName())) {
                medicines.addStock(medicine.getId(), units.get(medicine.getName()));
            }
        }
        Map<String, Integer> bags = Map.of("A+", 14, "A-", 2, "B+", 19, "B-", 3, "AB+", 6, "O+", 22, "O-", 4);
        for (BloodStockEntity row : blood.findAll()) {
            row.update(bags.getOrDefault(row.getBloodGroup(), 0), time.now());
        }
    }

    private void wards() {
        Map<String, Integer> sizes = new LinkedHashMap<>();
        sizes.put("General ward", 6);
        sizes.put("Children's ward", 3);
        sizes.put("ICU", 2);
        sizes.forEach((ward, size) -> {
            for (int i = 1; i <= size; i++) {
                beds.save(new BedEntity(ward, "" + i));
            }
        });
        PatientEntity mohan = users.findByEmail("p2@demo.in")
                .flatMap(user -> patients.findByUserId(user.getId())).orElseThrow();
        DoctorEntity doctor = doctors.findAllByOrderById().stream()
                .filter(row -> row.getUser().getEmail().equals("doctor@demo.in")).findFirst().orElseThrow();
        admissions.save(new AdmissionEntity(beds.findAllByOrderByWardAscIdAsc().stream()
                .filter(bed -> bed.getWard().equals("General ward")).findFirst().orElseThrow(), mohan, doctor,
                "Chest infection, needs watching", time.now()));
    }

    /** Keeps the next 7 days bookable for the sample doctors. */
    private void addUpcomingSlots() {
        for (DoctorEntity doctor : doctors.findAllByOrderById()) {
            if (!doctor.isVerified() || !doctor.getUser().getEmail().endsWith("@demo.in")) {
                continue;
            }
            for (int i = 0; i < 7; i++) {
                LocalDate day = time.today().plusDays(i);
                if (slots.findByDoctorIdAndSlotDateOrderByStartTime(doctor.getId(), day).isEmpty()) {
                    slotService.create(doctor.getId(), day, OPEN, CLOSE, 15);
                }
            }
        }
    }

    private UserEntity user(String email, String name, Role role) {
        return users.save(new UserEntity(email, passwordHash, name, "", role));
    }

    private DoctorEntity doctor(String email, String name, DepartmentEntity department, String qualification,
            int fee, boolean verified) {
        DoctorEntity doctor = new DoctorEntity(user(email, name, Role.DOCTOR), department, qualification,
                BigDecimal.valueOf(fee));
        if (verified) {
            doctor.verify();
        }
        return doctors.save(doctor);
    }

    private PatientEntity patient(String email, String name, LocalDate born, String gender, String bloodGroup) {
        String uhid = "UH-%d-%07d".formatted(time.today().getYear(), patients.nextUhidSequence());
        return patients.save(new PatientEntity(uhid, user(email, name, Role.PATIENT), born, gender, bloodGroup));
    }

    private AppointmentEntity book(DoctorSlotEntity slot, PatientEntity patient, String reason,
            AppointmentStatus... steps) {
        AppointmentEntity visit = new AppointmentEntity(slot, patient, reason, time.now());
        for (AppointmentStatus step : steps) {
            visit.moveTo(step);
        }
        return appointments.save(visit);
    }

    private MedicineEntity medicine(String name) {
        return medicines.findAll().stream().filter(row -> row.getName().equals(name)).findFirst().orElseThrow();
    }
}
