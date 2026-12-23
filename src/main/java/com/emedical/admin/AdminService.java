package com.emedical.admin;

import com.emedical.appointment.AppointmentRepository;
import com.emedical.appointment.AppointmentRepository.DepartmentCount;
import com.emedical.auth.Role;
import com.emedical.auth.UserEntity;
import com.emedical.auth.UserIdentity;
import com.emedical.auth.UserRepository;
import com.emedical.billing.BillRepository;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.Checks;
import com.emedical.common.HospitalTime;
import com.emedical.doctor.DoctorEntity;
import com.emedical.doctor.DoctorRepository;
import com.emedical.patient.PatientRepository;
import com.emedical.pharmacy.MedicineRepository;
import com.emedical.pharmacy.PharmacyService.MedicineView;
import com.emedical.user.DepartmentController.DepartmentDto;
import com.emedical.user.DepartmentEntity;
import com.emedical.user.DepartmentRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    public record Dashboard(long todayVisits, long waiting, BigDecimal income, long patients, long doctorsToVerify,
            List<MedicineView> lowStock, List<DepartmentCount> byDepartment) {
    }

    public record AdminDoctorView(Long id, Long userId, String fullName, String email, String qualification,
            BigDecimal fee, boolean verified, boolean enabled, Long departmentId, String department) {
    }

    public record StaffRequest(String fullName, String email, String phone, String password, Role role) {
    }

    public record StaffView(Long id, String fullName, String email, Role role, boolean enabled) {
        static StaffView of(UserEntity user) {
            return new StaffView(user.getId(), user.getFullName(), user.getEmail(), user.getRole(),
                    user.isEnabled());
        }
    }

    private static final Set<Role> STAFF = Set.of(Role.LAB, Role.PHARMACIST, Role.ADMIN);

    private final UserRepository users;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final DepartmentRepository departments;
    private final AppointmentRepository appointments;
    private final MedicineRepository medicines;
    private final BillRepository bills;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final HospitalTime time;

    public AdminService(UserRepository users, DoctorRepository doctors, PatientRepository patients,
            DepartmentRepository departments, AppointmentRepository appointments, MedicineRepository medicines,
            BillRepository bills, PasswordEncoder passwordEncoder, AuditService audit, HospitalTime time) {
        this.users = users;
        this.doctors = doctors;
        this.patients = patients;
        this.departments = departments;
        this.appointments = appointments;
        this.medicines = medicines;
        this.bills = bills;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.time = time;
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        LocalDate today = time.today();
        return new Dashboard(appointments.countVisits(today), appointments.countWaiting(today), bills.totalPaid(),
                patients.count(), doctors.countByVerifiedFalse(),
                medicines.findLowStock().stream().map(MedicineView::of).toList(),
                appointments.countByDepartment());
    }

    @Transactional(readOnly = true)
    public List<AdminDoctorView> doctors() {
        return doctors.findAllByOrderById().stream().map(AdminService::view).toList();
    }

    @Transactional
    public AdminDoctorView verify(UserIdentity admin, Long id) {
        DoctorEntity doctor = doctors.findById(id).orElseThrow(() -> ApiException.notFound("Doctor"));
        doctor.verify();
        audit.log(admin, "VERIFY", "doctors", id);
        return view(doctor);
    }

    @Transactional
    public DepartmentDto addDepartment(String input) {
        String name = Checks.text(input, 100, "Write the department name.");
        if (departments.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("ALREADY_ADDED", "This department already exists.");
        }
        DepartmentEntity saved = departments.saveAndFlush(new DepartmentEntity(name));
        return new DepartmentDto(saved.getId(), saved.getName());
    }

    @Transactional(readOnly = true)
    public List<StaffView> staff() {
        return users.findByRoleInOrderById(STAFF).stream().map(StaffView::of).toList();
    }

    /** Lab staff, pharmacists and admins cannot register themselves. An admin creates their accounts. */
    @Transactional
    public StaffView addStaff(UserIdentity admin, StaffRequest request) {
        if (request.role() == null || !STAFF.contains(request.role())) {
            throw ApiException.badRequest("Choose lab, pharmacist or admin.");
        }
        String name = Checks.text(request.fullName(), 160, "Enter the full name.");
        String email = Checks.text(request.email(), 254, "Enter a correct email.").toLowerCase(Locale.ROOT);
        if (!email.matches("\\S+@\\S+\\.\\S+")) {
            throw ApiException.badRequest("Enter a correct email.");
        }
        Checks.password(request.password());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_USED", "This email already has an account.");
        }
        UserEntity saved = users.saveAndFlush(new UserEntity(email, passwordEncoder.encode(request.password()), name,
                Checks.optionalText(request.phone(), 32), request.role()));
        audit.log(admin, "CREATE", "users", saved.getId());
        return StaffView.of(saved);
    }

    private static AdminDoctorView view(DoctorEntity doctor) {
        return new AdminDoctorView(doctor.getId(), doctor.getUser().getId(), doctor.getUser().getFullName(), doctor.getUser().getEmail(),
                doctor.getQualification(), doctor.getFee(), doctor.isVerified(), doctor.getUser().isEnabled(),
                doctor.getDepartment().getId(),
                doctor.getDepartment().getName());
    }
}
