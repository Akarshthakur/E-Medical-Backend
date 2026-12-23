package com.emedical.auth;

import com.emedical.common.ApiException;
import com.emedical.common.Checks;
import com.emedical.doctor.DoctorEntity;
import com.emedical.doctor.DoctorRepository;
import com.emedical.patient.PatientEntity;
import com.emedical.patient.PatientRepository;
import com.emedical.user.DepartmentEntity;
import com.emedical.user.DepartmentRepository;
import java.time.LocalDate;
import java.time.Year;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.emedical.auth.AuthDtos.LoginRequest;
import static com.emedical.auth.AuthDtos.RegisterRequest;
import static com.emedical.auth.AuthDtos.SessionResponse;
import static com.emedical.auth.AuthDtos.UserSummary;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            DepartmentRepository departmentRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public SessionResponse register(RegisterRequest request) {
        if (request.role() != Role.PATIENT && request.role() != Role.DOCTOR) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                    "Only patient and doctor accounts can be registered.");
        }
        Checks.password(request.password());
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_USED",
                    "This email already has an account. Log in instead.");
        }

        UserEntity user = userRepository.saveAndFlush(new UserEntity(
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                request.phone() == null ? "" : request.phone().trim(),
                request.role()));

        if (request.role() == Role.PATIENT) {
            if (request.dateOfBirth() == null || request.dateOfBirth().isAfter(LocalDate.now())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                        "Enter a correct date of birth.");
            }
            patientRepository.save(new PatientEntity(
                    nextUhid(), user, request.dateOfBirth(), request.gender(), request.bloodGroup()));
        } else {
            if (request.departmentId() == null
                    || request.qualification() == null
                    || request.qualification().isBlank()
                    || request.fee() == null
                    || request.fee().signum() < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                        "Fill in department, qualification and fee.");
            }
            DepartmentEntity department = departmentRepository.findById(request.departmentId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "BAD_REQUEST",
                            "Choose a valid department."));
            doctorRepository.save(new DoctorEntity(
                    user, department, request.qualification().trim(), request.fee()));
        }
        return session(user);
    }

    @Transactional(readOnly = true)
    public SessionResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmail(email)
                .filter(candidate -> candidate.isEnabled()
                        && passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "WRONG_LOGIN",
                        "Email or password is wrong."));
        return session(user);
    }

    private SessionResponse session(UserEntity user) {
        return new SessionResponse(jwtService.createToken(user), UserSummary.from(user));
    }

    private String nextUhid() {
        String number = String.format("%07d", patientRepository.nextUhidSequence());
        return "UH-" + Year.now().getValue() + "-" + number;
    }
}
