package com.emedical;

import com.emedical.auth.Role;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

class AccountSecurityTest extends IntegrationTest {

    private static String passwords(String current, String next) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
    }

    private JsonNode logIn(Account account, String password, int expected) throws Exception {
        return call(null, "POST", "/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(account.email(), password), expected);
    }

    private JsonNode enable(Account admin, Account target, boolean enabled, int expected) throws Exception {
        return call(admin, "PATCH", "/admin/users/" + target.id() + "/enabled",
                "{\"enabled\":" + enabled + "}", expected);
    }

    @Test
    void changingThePasswordEndsOtherLogins() throws Exception {
        Account patient = patient();
        assertEquals("WRONG_PASSWORD", call(patient, "POST", "/account/password",
                passwords("wrong-pass", "new-secret"), 400).path("code").asText());
        call(patient, "POST", "/account/password", passwords("secure-pass", "short"), 400);
        call(patient, "POST", "/account/password", passwords("secure-pass", "secure-pass"), 400);
        call(patient, "GET", "/patients/me", null, 200);

        JsonNode session = call(patient, "POST", "/account/password", passwords("secure-pass", "new-secret"), 200);
        call(patient, "GET", "/patients/me", null, 401);
        call(new Account(patient.id(), patient.email(), session.path("token").asText()),
                "GET", "/patients/me", null, 200);
        logIn(patient, "secure-pass", 401);
        logIn(patient, "new-secret", 200);
    }

    @Test
    void disabledStaffAreStoppedAtOnceAndOldLoginsStayDead() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account lab = staff(Role.LAB);
        call(lab, "GET", "/lab-orders", null, 200);
        enable(admin, lab, false, 200);
        call(lab, "GET", "/lab-orders", null, 401);
        logIn(lab, "secure-pass", 401);
        for (JsonNode row : call(admin, "GET", "/admin/staff", null, 200)) {
            if (row.path("id").asLong() == lab.id()) {
                assertFalse(row.path("enabled").asBoolean());
            }
        }
        enable(admin, lab, true, 200);
        call(lab, "GET", "/lab-orders", null, 401);
        logIn(lab, "secure-pass", 200);
    }

    @Test
    void disabledDoctorDisappearsFromSearchAndBooking() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account doctor = verifiedDoctor();
        String id = "" + doctorId(doctor);
        JsonNode slot = slots(doctor, TODAY).get(0);
        Account patient = patient();
        assertTrue(call(patient, "GET", "/doctors", null, 200).findValuesAsText("id").contains(id));
        enable(admin, doctor, false, 200);
        assertFalse(call(patient, "GET", "/doctors", null, 200).findValuesAsText("id").contains(id));
        assertEquals(0, call(patient, "GET", "/doctors/" + id + "/slots?date=" + TODAY, null, 200).size());
        call(patient, "POST", "/appointments", bookBody(slot), 400);
        enable(admin, doctor, true, 200);
        call(patient, "POST", "/appointments", bookBody(slot), 201);
    }

    @Test
    void adminResetsAForgottenPassword() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account doctor = doctor();
        String path = "/admin/users/" + doctor.id() + "/password";
        call(admin, "POST", path, "{\"password\":\"short\"}", 400);
        call(admin, "POST", path, "{}", 400);
        call(admin, "POST", path, "{\"password\":\"given-by-admin\"}", 204);
        call(doctor, "GET", "/doctors/me", null, 401);
        logIn(doctor, "secure-pass", 401);
        logIn(doctor, "given-by-admin", 200);

        String body = "{\"password\":\"given-by-admin\"}";
        assertEquals("OWN_ACCOUNT", call(admin, "POST", "/admin/users/" + admin.id() + "/password", body, 409)
                .path("code").asText());
        Account patient = patient();
        call(admin, "POST", "/admin/users/" + patient.id() + "/password", body, 400);
        logIn(patient, "secure-pass", 200);
        call(admin, "POST", "/admin/users/999999/password", body, 404);

        // A new password does not bring a disabled account back
        enable(admin, doctor, false, 200);
        call(admin, "POST", path, "{\"password\":\"another-pass\"}", 204);
        logIn(doctor, "another-pass", 401);
        enable(admin, doctor, true, 200);
        logIn(doctor, "another-pass", 200);
    }

    @Test
    void someoneCanAlwaysManageTheSystem() throws Exception {
        Account one = staff(Role.ADMIN);
        Account two = staff(Role.ADMIN);
        assertEquals("OWN_ACCOUNT", enable(one, one, false, 409).path("code").asText());
        enable(one, patient(), false, 400);
        call(one, "PATCH", "/admin/users/999999/enabled", "{\"enabled\":false}", 404);
        call(one, "PATCH", "/admin/users/" + two.id() + "/enabled", "{}", 400);

        // Both admins disable each other at the same moment
        List<Callable<Integer>> clicks = List.of(() -> click(one, two), () -> click(two, one));
        List<Integer> answers = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (Future<Integer> result : pool.invokeAll(clicks)) {
                answers.add(result.get());
            }
        }
        assertEquals(1, answers.stream().filter(status -> status == 200).count(), answers.toString());
        assertTrue(users.findById(one.id()).orElseThrow().isEnabled()
                ^ users.findById(two.id()).orElseThrow().isEnabled());
    }

    private int click(Account admin, Account target) throws Exception {
        return send(admin, patch("/api/v1/admin/users/" + target.id() + "/enabled")
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}")).getResponse().getStatus();
    }
}
