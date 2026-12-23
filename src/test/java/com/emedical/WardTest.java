package com.emedical;

import com.emedical.auth.Role;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class WardTest extends IntegrationTest {

    private static final AtomicInteger BED = new AtomicInteger();

    @Autowired
    private JdbcTemplate sql;

    private long bed(Account admin) throws Exception {
        return call(admin, "POST", "/admin/beds",
                "{\"ward\":\"Test ward\",\"bedNo\":\"%d\"}".formatted(BED.incrementAndGet()), 201).path("id").asLong();
    }

    private static String admission(long bed, long patient, long doctor) {
        return "{\"bedId\":%d,\"patientId\":%d,\"doctorId\":%d,\"reason\":\"High fever\"}"
                .formatted(bed, patient, doctor);
    }

    private JsonNode row(Account admin, long bed) throws Exception {
        for (JsonNode row : call(admin, "GET", "/admin/beds", null, 200)) {
            if (row.path("id").asLong() == bed) {
                return row;
            }
        }
        throw new IllegalArgumentException("bed " + bed);
    }

    private String code(Account admin, String method, String path, String body, int expected) throws Exception {
        return call(admin, method, path, body, expected).path("code").asText();
    }

    @Test
    void admitAndDischarge() throws Exception {
        Account admin = staff(Role.ADMIN);
        long doctor = doctorId(verifiedDoctor());
        long patient = patientId(patient());
        long bed = bed(admin);
        long other = bed(admin);
        assertTrue(row(admin, bed).path("admission").isNull());

        long stay = call(admin, "POST", "/admin/admissions", admission(bed, patient, doctor), 201).path("id").asLong();
        assertEquals("High fever", row(admin, bed).path("admission").path("reason").asText());
        assertEquals("BED_TAKEN", code(admin, "POST", "/admin/admissions",
                admission(bed, patientId(patient()), doctor), 409));
        assertEquals("ALREADY_ADMITTED", code(admin, "POST", "/admin/admissions",
                admission(other, patient, doctor), 409));
        assertEquals("BED_TAKEN", code(admin, "PATCH", "/admin/beds/" + bed + "/in-service",
                "{\"inService\":false}", 409));

        clock.set(MORNING.plus(Duration.ofDays(2)));
        call(admin, "POST", "/admin/admissions/" + stay + "/discharge", null, 200);
        assertEquals("ALREADY_DISCHARGED", code(admin, "POST", "/admin/admissions/" + stay + "/discharge", null, 409));
        assertTrue(row(admin, bed).path("admission").isNull());
        JsonNode last = call(admin, "GET", "/admin/admissions/discharged", null, 200).get(0);
        assertEquals(stay, last.path("id").asLong());
        assertEquals("2027-03-12T04:00:00Z", last.path("dischargedAt").asText());

        // Both the bed and the patient are free again
        call(admin, "POST", "/admin/admissions", admission(bed, patient, doctor), 201);
        assertEquals(List.of("ADMIT", "DISCHARGE"), sql.queryForList(
                "SELECT action FROM audit_logs WHERE entity = 'admissions' AND entity_id = ? ORDER BY id",
                String.class, stay));
    }

    @Test
    void bedsAndWrongInput() throws Exception {
        Account admin = staff(Role.ADMIN);
        long bed = call(admin, "POST", "/admin/beds", "{\"ward\":\"ICU\",\"bedNo\":\"A1\"}", 201).path("id").asLong();
        assertEquals("ALREADY_ADDED", code(admin, "POST", "/admin/beds", "{\"ward\":\" icu \",\"bedNo\":\"a1\"}", 409));
        assertEquals("ICU", call(admin, "POST", "/admin/beds", "{\"ward\":\"icu\",\"bedNo\":\"A2\"}", 201)
                .path("ward").asText());
        call(admin, "POST", "/admin/beds", "{\"ward\":\"\",\"bedNo\":\"1\"}", 400);
        call(admin, "POST", "/admin/beds", "{\"ward\":\"ICU\"}", 400);
        call(admin, "PATCH", "/admin/beds/" + bed + "/in-service", "{}", 400);
        call(admin, "PATCH", "/admin/beds/999999/in-service", "{\"inService\":true}", 404);

        long doctor = doctorId(verifiedDoctor());
        long patient = patientId(patient());
        String path = "/admin/admissions";
        call(admin, "PATCH", "/admin/beds/" + bed + "/in-service", "{\"inService\":false}", 200);
        assertEquals("BED_OUT_OF_USE", code(admin, "POST", path, admission(bed, patient, doctor), 409));
        call(admin, "PATCH", "/admin/beds/" + bed + "/in-service", "{\"inService\":true}", 200);
        call(admin, "POST", path, admission(bed, patient, doctorId(doctor())), 404); // not verified
        call(admin, "POST", path, admission(bed, 999999, doctor), 404);
        call(admin, "POST", path, admission(999999, patient, doctor), 404);
        call(admin, "POST", path, admission(bed, patient, doctor).replace("High fever", " "), 400);
        call(admin, "POST", path, "{}", 400);
        call(admin, "POST", path + "/999999/discharge", null, 404);
        call(admin, "POST", path, admission(bed, patient, doctor), 201);
    }

    @Test
    void patientSearchShowsWhoItIsButNothingMedical() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account patient = patient();
        String uhid = call(patient, "GET", "/patients/me", null, 200).path("uhid").asText();
        JsonNode found = call(admin, "GET", "/admin/patients?search=" + uhid.toLowerCase(), null, 200);
        assertEquals(1, found.size());
        assertFalse(found.get(0).path("admitted").asBoolean());
        List<String> fields = new ArrayList<>();
        found.get(0).fieldNames().forEachRemaining(fields::add);
        assertEquals(List.of("id", "uhid", "fullName", "dateOfBirth", "gender", "admitted"), fields);

        call(admin, "POST", "/admin/admissions",
                admission(bed(admin), patientId(patient), doctorId(verifiedDoctor())), 201);
        assertTrue(call(admin, "GET", "/admin/patients?search=" + uhid, null, 200).get(0)
                .path("admitted").asBoolean());
        assertTrue(call(admin, "GET", "/admin/patients?search=test%20pat", null, 200).size() > 0);
        assertEquals(0, call(admin, "GET", "/admin/patients?search=%25%25", null, 200).size()); // %% is plain text
        call(admin, "GET", "/admin/patients?search=a", null, 400);
        call(admin, "GET", "/admin/patients", null, 400);
    }

    @Test
    void twoClicksAtTheSameMomentNeverShareABedOrAPatient() throws Exception {
        Account admin = staff(Role.ADMIN);
        long doctor = doctorId(verifiedDoctor());
        long bed = bed(admin);
        List<String> sameBed = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            sameBed.add(admission(bed, patientId(patient()), doctor));
        }
        assertOneWins(admin, sameBed);

        long patient = patientId(patient());
        List<String> samePatient = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            samePatient.add(admission(bed(admin), patient, doctor));
        }
        assertOneWins(admin, samePatient);
    }

    private void assertOneWins(Account admin, List<String> bodies) throws Exception {
        List<Callable<Integer>> clicks = bodies.stream().<Callable<Integer>>map(body -> () ->
                send(admin, post("/api/v1/admin/admissions").contentType(MediaType.APPLICATION_JSON).content(body))
                        .getResponse().getStatus()).toList();
        List<Integer> answers = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(bodies.size())) {
            for (Future<Integer> result : pool.invokeAll(clicks)) {
                answers.add(result.get());
            }
        }
        assertEquals(1, answers.stream().filter(status -> status == 201).count(), answers.toString());
        assertEquals(bodies.size() - 1, answers.stream().filter(status -> status == 409).count(), answers.toString());
    }
}
