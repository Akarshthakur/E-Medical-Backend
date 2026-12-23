package com.emedical;

import com.emedical.auth.Role;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminAndAccessTest extends IntegrationTest {

    /** Method, path and the only roles that may call it. "-" means public. */
    private static final String RULES = """
            POST /auth/login -
            POST /auth/register -
            GET /departments -
            GET /blood-stock -
            GET /doctors PATIENT
            GET /doctors/{id}/slots PATIENT
            GET /doctors/{id}/queue PATIENT,DOCTOR
            GET /doctors/me DOCTOR
            GET /doctors/me/slots DOCTOR
            POST /doctors/me/slots DOCTOR
            POST /appointments PATIENT
            GET /appointments/me PATIENT,DOCTOR
            GET /appointments/{id} PATIENT,DOCTOR
            PATCH /appointments/{id}/cancel PATIENT
            PATCH /appointments/{id}/status DOCTOR
            GET /patients/me PATIENT
            POST /patients/me/allergies PATIENT
            GET /patients/{id} PATIENT,DOCTOR
            GET /patients/{id}/records PATIENT,DOCTOR
            GET /patients/{id}/prescriptions PATIENT,DOCTOR
            GET /patients/{id}/lab-orders PATIENT,DOCTOR
            GET /patients/{id}/vitals PATIENT,DOCTOR
            POST /records PATIENT
            GET /records/{id}/file PATIENT,DOCTOR
            POST /vitals PATIENT
            POST /symptoms/check PATIENT
            GET /medicines DOCTOR,PHARMACIST,PATIENT
            POST /prescriptions DOCTOR
            GET /prescriptions/{id} PATIENT,DOCTOR
            GET /prescriptions/{id}/pdf PATIENT,DOCTOR
            GET /lab-tests DOCTOR
            POST /lab-orders DOCTOR
            GET /lab-orders LAB
            POST /lab-orders/{id}/report LAB
            GET /lab-orders/{id}/report PATIENT,DOCTOR
            GET /pharmacy/prescriptions PHARMACIST
            POST /pharmacy/prescriptions/{id}/dispense PHARMACIST
            PATCH /pharmacy/medicines/{id}/stock PHARMACIST
            GET /bills/me PATIENT
            POST /bills/{id}/pay PATIENT
            GET /admin/dashboard ADMIN
            GET /admin/doctors ADMIN
            PATCH /admin/doctors/{id}/verify ADMIN
            POST /admin/departments ADMIN
            PATCH /admin/blood-stock/{group} ADMIN
            POST /account/password PATIENT,DOCTOR,LAB,PHARMACIST,ADMIN
            PATCH /admin/users/{id}/enabled ADMIN
            POST /admin/users/{id}/password ADMIN
            GET /admin/beds ADMIN
            POST /admin/beds ADMIN
            PATCH /admin/beds/{id}/in-service ADMIN
            GET /admin/patients ADMIN
            GET /admin/admissions/discharged ADMIN
            POST /admin/admissions ADMIN
            POST /admin/admissions/{id}/discharge ADMIN
            GET /admin/staff ADMIN
            POST /admin/staff ADMIN
            """;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void everyApiIsListedAndRejectsTheWrongRoles() throws Exception {
        Map<Role, Account> people = new EnumMap<>(Role.class);
        people.put(Role.PATIENT, patient());
        people.put(Role.DOCTOR, doctor());
        for (Role role : List.of(Role.LAB, Role.PHARMACIST, Role.ADMIN)) {
            people.put(role, staff(role));
        }
        Set<String> listed = new TreeSet<>();
        for (String line : RULES.strip().split("\n")) {
            String[] rule = line.split(" ");
            listed.add(rule[0] + " " + rule[1]);
            if (rule[2].equals("-")) {
                continue;
            }
            String path = rule[1].replace("{id}", "999999").replace("{group}", "O%2B")
                    + (rule[1].matches(".*/(slots|queue)") ? "?date=" + TODAY : "");
            String body = rule[0].equals("GET") ? null : "{}";
            call(null, rule[0], path, body, 401);
            for (Role role : Role.values()) {
                if (!List.of(rule[2].split(",")).contains(role.name())) {
                    call(people.get(role), rule[0], path, body, 403);
                }
            }
        }
        Set<String> real = new TreeSet<>();
        mappings.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().stream()
                .filter(path -> path.startsWith("/api/v1"))
                .forEach(path -> info.getMethodsCondition().getMethods()
                        .forEach(method -> real.add(method + " " + path.substring(7)))));
        assertEquals(listed, real, "a new API must be added to the list above");
    }

    @Test
    void unknownPagesAndWrongInputNeverLookLikeALogout() throws Exception {
        Account patient = patient();
        assertEquals("NOT_FOUND", call(patient, "GET", "/nothing-here", null, 404).path("code").asText());
        assertEquals("BAD_REQUEST", call(patient, "GET", "/appointments/abc", null, 400).path("code").asText());
        call(patient, "GET", "/doctors/1/slots", null, 400);
        call(patient, "DELETE", "/appointments/1", null, 405);
        call(patient, "POST", "/appointments", "{oops", 400);
        call(patient, "POST", "/appointments", "{}", 400);
        call(patient, "GET", "/appointments/999999", null, 404);
        call(null, "POST", "/auth/register", """
                {"fullName":"A","email":"long@example.com","password":"%s","role":"PATIENT","dateOfBirth":"1990-01-01"}
                """.formatted("अ".repeat(30)), 400);
    }

    @Test
    void adminCreatesStaffWhoCanLogIn() throws Exception {
        Account admin = staff(Role.ADMIN);
        String body = "{\"fullName\":\"New Lab\",\"email\":\"New.Lab@Example.com\",\"password\":\"secure-pass\",\"role\":\"%s\"}";
        assertFalse(call(admin, "POST", "/admin/staff", body.formatted("LAB"), 201).toString().contains("assword"));
        call(admin, "POST", "/admin/staff", body.formatted("LAB"), 409);
        call(admin, "POST", "/admin/staff", body.formatted("DOCTOR"), 400);
        call(null, "POST", "/auth/register", body.formatted("ADMIN"), 400);
        assertEquals("LAB", call(null, "POST", "/auth/login",
                "{\"email\":\"new.lab@example.com\",\"password\":\"secure-pass\"}", 200)
                .path("user").path("role").asText());
        assertTrue(call(admin, "GET", "/admin/staff", null, 200).findValuesAsText("email")
                .contains("new.lab@example.com"));
    }

    @Test
    void dashboardDepartmentsAndBloodStock() throws Exception {
        Account admin = staff(Role.ADMIN);
        long before = call(admin, "GET", "/admin/dashboard", null, 200).path("todayVisits").asLong();
        book(patient(), slots(verifiedDoctor(), TODAY).get(0));
        JsonNode dashboard = call(admin, "GET", "/admin/dashboard", null, 200);
        assertEquals(before + 1, dashboard.path("todayVisits").asLong());
        assertTrue(dashboard.path("lowStock").size() > 0);
        assertEquals("General Medicine", dashboard.path("byDepartment").get(0).path("name").asText());

        call(admin, "POST", "/admin/departments", "{\"name\":\"Dental\"}", 201);
        call(admin, "POST", "/admin/departments", "{\"name\":\"dental\"}", 409);
        assertTrue(call(null, "GET", "/departments", null, 200).findValuesAsText("name").contains("Dental"));

        assertEquals("AB+", call(admin, "PATCH", "/admin/blood-stock/AB%2B", "{\"units\":7}", 200)
                .path("bloodGroup").asText());
        call(admin, "PATCH", "/admin/blood-stock/AB%2B", "{\"units\":-1}", 400);
        call(admin, "PATCH", "/admin/blood-stock/X", "{\"units\":1}", 404);
        for (JsonNode row : call(null, "GET", "/blood-stock", null, 200)) {
            if (row.path("bloodGroup").asText().equals("AB+")) {
                assertEquals(7, row.path("units").asInt());
            }
        }
    }

    @Test
    void symptomCheckerSuggestsDepartments() throws Exception {
        Account patient = patient();
        String[][] cases = {
            {"rash on my skin", "Skin (Dermatology)"}, {"Fever, and cough!", "General Medicine"},
            {"मुझे बुखार है", "General Medicine"}, {"back pain and knee", "Bones and joints (Orthopaedics)"},
            {"blurred vision", "Eye (Ophthalmology)"}, {"my baby is crying", "Children (Paediatrics)"},
            {"sinus trouble", "Ear, nose and throat (ENT)"}, {"palpitations", "Heart (Cardiology)"},
            {"missed period", "Women's health (Gynaecology)"}, {"xyzzy", "General Medicine"}};
        for (String[] example : cases) {
            JsonNode result = check(patient, example[0]);
            assertEquals(example[1], result.path("departments").get(0).path("name").asText(), example[0]);
            assertFalse(result.path("emergency").asBoolean(), example[0]);
        }
        assertFalse(check(patient, "xyzzy").path("matched").asBoolean());
        assertTrue(check(patient, "Chest-pain since morning").path("emergency").asBoolean());
        assertTrue(check(patient, "सीने में दर्द").path("emergency").asBoolean());
        assertEquals(3, check(patient, "fever rash knee eye").path("departments").size());
        call(patient, "POST", "/symptoms/check", "{\"text\":\"!!!\"}", 400);
    }

    private JsonNode check(Account patient, String text) throws Exception {
        return call(patient, "POST", "/symptoms/check", json.writeValueAsString(Map.of("text", text)), 200);
    }
}
