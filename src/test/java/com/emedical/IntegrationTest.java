package com.emedical;

import com.emedical.auth.Role;
import com.emedical.auth.UserEntity;
import com.emedical.auth.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Runs the whole app on a real PostgreSQL with the real migrations. Every test makes its own people. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.TestClock.class)
public abstract class IntegrationTest {

    /** 9:30 in the morning in India. */
    protected static final Instant MORNING = Instant.parse("2027-03-10T04:00:00Z");
    protected static final String TODAY = "2027-03-10";
    protected static final byte[] PDF = "%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII);

    private static final EmbeddedPostgres POSTGRES = startPostgres();
    private static final AtomicLong NUMBER = new AtomicLong();

    @TestConfiguration
    static class TestClock {
        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }

    public static class MutableClock extends Clock {
        private volatile Instant now = MORNING;

        public void set(Instant instant) {
            now = instant;
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    protected record Account(Long id, String email, String token) {
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected MutableClock clock;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    private static EmbeddedPostgres startPostgres() {
        try {
            return EmbeddedPostgres.builder().start();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    @BeforeEach
    void resetClock() {
        clock.set(MORNING);
    }

    // ---------- people ----------

    protected Account patient() throws Exception {
        return register("PATIENT", "\"dateOfBirth\":\"1990-01-01\"");
    }

    protected Account doctor() throws Exception {
        return register("DOCTOR", "\"departmentId\":1,\"qualification\":\"MBBS\",\"fee\":300");
    }

    protected Account verifiedDoctor() throws Exception {
        Account doctor = doctor();
        call(staff(Role.ADMIN), "PATCH", "/admin/doctors/" + doctorId(doctor) + "/verify", null, 200);
        return doctor;
    }

    private Account register(String role, String extra) throws Exception {
        String email = role.toLowerCase() + NUMBER.incrementAndGet() + "@example.com";
        JsonNode session = call(null, "POST", "/auth/register", """
                {"fullName":"Test %s","email":"%s","password":"secure-pass","role":"%s",%s}
                """.formatted(role, email, role, extra), 201);
        return new Account(session.path("user").path("id").asLong(), email, session.path("token").asText());
    }

    protected Account staff(Role role) throws Exception {
        String email = role.name().toLowerCase() + NUMBER.incrementAndGet() + "@example.com";
        users.save(new UserEntity(email, passwordEncoder.encode("secure-pass"), "Test " + role, "", role));
        JsonNode session = call(null, "POST", "/auth/login",
                "{\"email\":\"%s\",\"password\":\"secure-pass\"}".formatted(email), 200);
        return new Account(session.path("user").path("id").asLong(), email, session.path("token").asText());
    }

    protected long doctorId(Account doctor) throws Exception {
        return call(doctor, "GET", "/doctors/me", null, 200).path("id").asLong();
    }

    protected long patientId(Account patient) throws Exception {
        return call(patient, "GET", "/patients/me", null, 200).path("id").asLong();
    }

    // ---------- visits ----------

    /** Four slots of 15 minutes from 10:00 in the morning. */
    protected JsonNode slots(Account doctor, String date) throws Exception {
        return call(doctor, "POST", "/doctors/me/slots",
                "{\"date\":\"%s\",\"from\":\"10:00\",\"to\":\"11:00\",\"minutes\":\"15\"}".formatted(date), 201);
    }

    protected long book(Account patient, JsonNode slot) throws Exception {
        return call(patient, "POST", "/appointments", bookBody(slot), 201).path("id").asLong();
    }

    protected static String bookBody(JsonNode slot) {
        return "{\"slotId\":%d,\"reason\":\"Fever for two days\"}".formatted(slot.path("id").asLong());
    }

    protected JsonNode changeStatus(Account doctor, long visit, String status, int expected) throws Exception {
        return call(doctor, "PATCH", "/appointments/" + visit + "/status",
                "{\"status\":\"" + status + "\"}", expected);
    }

    protected long medicine(String name) throws Exception {
        for (JsonNode row : call(staff(Role.PHARMACIST), "GET", "/medicines", null, 200)) {
            if (row.path("name").asText().equals(name)) {
                return row.path("id").asLong();
            }
        }
        throw new IllegalArgumentException(name);
    }

    protected static String prescription(long visit, long medicine, int quantity, String overrideReason) {
        return """
                {"appointmentId":%d,"diagnosis":"Viral fever","advice":"Rest","allergyOverrideReason":"%s",
                 "items":[{"medicineId":%d,"dosage":"1 tablet at night","days":5,"quantity":%d}]}
                """.formatted(visit, overrideReason, medicine, quantity);
    }

    // ---------- requests ----------

    protected JsonNode call(Account account, String method, String path, String body, int expected) throws Exception {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), java.net.URI.create("/api/v1" + path));
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return read(send(account, builder), method + " " + path, expected);
    }

    protected JsonNode upload(Account account, String path, String name, byte[] content, int expected)
            throws Exception {
        return read(send(account, multipart("/api/v1" + path)
                .file(new MockMultipartFile("file", name, "application/pdf", content))
                .param("type", "Old report")), "upload " + path, expected);
    }

    protected MvcResult send(Account account, MockHttpServletRequestBuilder builder) throws Exception {
        if (account != null) {
            builder.header("Authorization", "Bearer " + account.token());
        }
        return mockMvc.perform(builder).andReturn();
    }

    private JsonNode read(MvcResult result, String what, int expected) throws Exception {
        String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(expected, result.getResponse().getStatus(), what + " answered " + text);
        return text.startsWith("{") || text.startsWith("[") ? json.readTree(text) : json.nullNode();
    }
}
