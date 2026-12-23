package com.emedical.auth;

import com.emedical.common.ApiException;
import com.emedical.doctor.DoctorRepository;
import com.emedical.patient.PatientEntity;
import com.emedical.patient.PatientRepository;
import com.emedical.user.DepartmentRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static com.emedical.auth.AuthDtos.RegisterRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PatientRepository patientRepository;

    @Mock
    private DoctorRepository doctorRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private JwtService jwtService;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(
                userRepository, patientRepository, doctorRepository, departmentRepository,
                passwordEncoder, jwtService);
    }

    @Test
    void registerHashesPasswordAndCreatesPatientWithSequenceUhid() {
        when(userRepository.existsByEmail("patient@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(UserEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(patientRepository.nextUhidSequence()).thenReturn(101L);
        when(jwtService.createToken(any(UserEntity.class))).thenReturn("signed-token");

        var response = authService.register(new RegisterRequest(
                " Sample Patient ", "Patient@Example.com", null, "secure-pass",
                Role.PATIENT, LocalDate.of(1990, 1, 1), "Other", "O+", null, null, null));

        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        assertEquals("patient@example.com", userCaptor.getValue().getEmail());
        assertTrue(passwordEncoder.matches("secure-pass", userCaptor.getValue().getPasswordHash()));
        assertFalse(userCaptor.getValue().getPasswordHash().equals("secure-pass"));
        verify(patientRepository).save(any(PatientEntity.class));
        assertEquals("signed-token", response.token());
        assertEquals(Role.PATIENT, response.user().role());
    }

    @Test
    void registrationCannotCreatePrivilegedAccounts() {
        RegisterRequest request = new RegisterRequest(
                "Admin", "admin@example.com", null, "secure-pass",
                Role.ADMIN, null, null, null, null, null, null);

        ApiException exception = assertThrows(ApiException.class, () -> authService.register(request));

        assertEquals(400, exception.getStatus().value());
        verify(userRepository, never()).saveAndFlush(any(UserEntity.class));
    }
}
