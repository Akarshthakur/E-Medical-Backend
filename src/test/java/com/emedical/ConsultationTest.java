package com.emedical;

import com.emedical.auth.Role;
import com.emedical.common.AuditLogRepository;
import com.emedical.pharmacy.MedicineRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class ConsultationTest extends IntegrationTest {

    @Autowired
    private MedicineRepository medicines;
    @Autowired
    private AuditLogRepository audit;
    @Autowired
    private JdbcTemplate jdbc;

    private Account doctor;
    private Account patient;
    private Account stranger;
    private Account otherDoctor;
    private long patientId;
    private long visit;

    @BeforeEach
    void startVisit() throws Exception {
        doctor = verifiedDoctor();
        otherDoctor = verifiedDoctor();
        patient = patient();
        stranger = patient();
        patientId = patientId(patient);
        visit = book(patient, slots(doctor, TODAY).get(0));
        changeStatus(doctor, visit, "IN_CONSULTATION", 200);
    }

    private int stock(long medicine) {
        return medicines.findById(medicine).orElseThrow().getStock();
    }

    private void setStock(long medicine, int units) {
        jdbc.update("update medicines set stock = ? where id = ?", units, medicine);
    }

    @Test
    void allergyWarningNeedsAnotherMedicineOrAReason() throws Exception {
        long amoxicillin = medicine("Amoxicillin 500 mg");
        call(patient, "POST", "/patients/me/allergies", "{\"genericName\":\" amoxicillin \"}", 201);
        call(patient, "POST", "/patients/me/allergies", "{\"genericName\":\"AMOXICILLIN\"}", 409);
        call(patient, "POST", "/patients/me/allergies", "{\"genericName\":\" \"}", 400);

        JsonNode warning = call(doctor, "POST", "/prescriptions", prescription(visit, amoxicillin, 10, ""), 409);
        assertEquals("ALLERGY", warning.path("code").asText());
        assertEquals("[\"Amoxicillin 500 mg\"]", warning.path("details").toString());

        JsonNode saved = call(doctor, "POST", "/prescriptions",
                prescription(visit, amoxicillin, 10, "No other choice"), 201);
        assertEquals("No other choice", saved.path("allergyOverrideReason").asText());
        assertEquals("ALREADY_WRITTEN", call(doctor, "POST", "/prescriptions",
                prescription(visit, amoxicillin, 10, "x"), 409).path("code").asText());
    }

    @Test
    void prescriptionIsCheckedAndKeptPrivate() throws Exception {
        long medicine = medicine("Paracetamol 500 mg");
        call(otherDoctor, "POST", "/prescriptions", prescription(visit, medicine, 10, ""), 403);
        call(doctor, "POST", "/prescriptions", prescription(visit, medicine, 0, ""), 400);
        call(doctor, "POST", "/prescriptions", prescription(visit, 999999, 1, ""), 400);
        call(doctor, "POST", "/prescriptions",
                prescription(visit, medicine, 10, "").replace("\"quantity\":10", "\"quantity\":1.5"), 400);
        call(doctor, "POST", "/prescriptions",
                "{\"appointmentId\":" + visit + ",\"diagnosis\":\"x\",\"items\":[]}", 400);
        // A reason is stored only when there really was an allergy
        JsonNode saved = call(doctor, "POST", "/prescriptions", prescription(visit, medicine, 10, "why"), 201);
        assertTrue(saved.path("allergyOverrideReason").isNull());
        long id = saved.path("id").asLong();

        JsonNode mine = call(patient, "GET", "/prescriptions/" + id, null, 200);
        assertEquals("Paracetamol 500 mg", mine.path("items").get(0).path("medicineName").asText());
        assertTrue(mine.path("items").get(0).path("unitPrice").isNull());
        assertEquals(id, call(patient, "GET", "/appointments/me", null, 200).get(0).path("prescriptionId").asLong());
        assertEquals(1, call(patient, "GET", "/patients/" + patientId + "/prescriptions", null, 200).size());
        for (Account outsider : List.of(stranger, otherDoctor)) {
            call(outsider, "GET", "/prescriptions/" + id, null, 403);
            call(outsider, "GET", "/prescriptions/" + id + "/pdf", null, 403);
            for (String part : List.of("", "/prescriptions", "/lab-orders", "/records", "/vitals")) {
                call(outsider, "GET", "/patients/" + patientId + part, null, 403);
            }
        }
        assertTrue(audit.countByUserIdAndActionAndEntityAndEntityId(patient.id(), "VIEW", "prescriptions", id) > 0);
        assertThrows(DataAccessException.class, () -> jdbc.update("delete from audit_logs"));
    }

    @Test
    void prescriptionDownloadsAsPdfAndNeverDropsHindiText() throws Exception {
        String body = prescription(visit, medicine("Paracetamol 500 mg"), 10, "")
                .replace("\"Rest\"", "\"Drink water. " + "Sleep well and eat light food. ".repeat(60) + "\"");
        long id = call(doctor, "POST", "/prescriptions", body, 201).path("id").asLong();
        MockHttpServletResponse response =
                send(patient, get("/api/v1/prescriptions/" + id + "/pdf")).getResponse();
        assertEquals(200, response.getStatus());
        assertEquals("application/pdf", response.getContentType());
        try (var document = Loader.loadPDF(response.getContentAsByteArray())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Paracetamol 500 mg") && text.contains("Quantity: 10")
                    && text.contains("Viral fever"), text);
            assertEquals(60, text.replaceAll("\\s+", " ").split("Sleep well", -1).length - 1);
        }
        jdbc.update("update prescriptions set diagnosis = 'बुखार' where id = ?", id);
        assertEquals("PDF_TEXT",
                call(patient, "GET", "/prescriptions/" + id + "/pdf", null, 422).path("code").asText());
    }

    @Test
    void givingMedicinesReducesStockOnceOrNotAtAll() throws Exception {
        long paracetamol = medicine("Pantoprazole 40 mg");
        long scarce = medicine("Calamine lotion");
        setStock(paracetamol, 50);
        setStock(scarce, 5);
        String body = """
                {"appointmentId":%d,"diagnosis":"Secret","items":[
                 {"medicineId":%d,"dosage":"one","days":1,"quantity":10},
                 {"medicineId":%d,"dosage":"two","days":1,"quantity":10}]}""".formatted(visit, paracetamol, scarce);
        long id = call(doctor, "POST", "/prescriptions", body, 201).path("id").asLong();
        Account pharmacist = staff(Role.PHARMACIST);
        String give = "/pharmacy/prescriptions/" + id + "/dispense";

        JsonNode waiting = call(pharmacist, "GET", "/pharmacy/prescriptions?status=ISSUED", null, 200);
        assertFalse(waiting.toString().contains("Secret"));
        assertFalse(waiting.toString().contains("Fever for two days"));
        assertEquals("VISIT_OPEN", call(pharmacist, "POST", give, "{}", 409).path("code").asText());
        changeStatus(doctor, visit, "COMPLETED", 200);

        assertEquals("LOW_STOCK", call(pharmacist, "POST", give, "{}", 409).path("code").asText());
        assertEquals(50, stock(paracetamol), "nothing is taken when one medicine is short");
        assertEquals(5, stock(scarce));

        call(pharmacist, "PATCH", "/pharmacy/medicines/" + scarce + "/stock", "{\"add\":0}", 400);
        call(pharmacist, "PATCH", "/pharmacy/medicines/999999/stock", "{\"add\":1}", 404);
        assertEquals(15, call(pharmacist, "PATCH", "/pharmacy/medicines/" + scarce + "/stock", "{\"add\":10}", 200)
                .path("stock").asInt());

        // Two clicks at the same moment
        Callable<Integer> click = () -> send(pharmacist, post("/api/v1" + give)).getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Integer> answers = pool.invokeAll(List.of(click, click)).stream().map(result -> {
                try {
                    return result.get();
                } catch (Exception exception) {
                    throw new IllegalStateException(exception);
                }
            }).sorted().toList();
            assertEquals(List.of(200, 409), answers);
        }
        assertEquals(40, stock(paracetamol));
        assertEquals(5, stock(scarce));
        assertEquals("DISPENSED",
                call(patient, "GET", "/prescriptions/" + id, null, 200).path("status").asText());
    }

    @Test
    void labReportGoesOnlyToThePatientAndTheirDoctor() throws Exception {
        long test = call(doctor, "GET", "/lab-tests", null, 200).get(0).path("id").asLong();
        String body = "{\"appointmentId\":%d,\"labTestId\":%d}".formatted(visit, test);
        long order = call(doctor, "POST", "/lab-orders", body, 201).path("id").asLong();
        assertEquals("ALREADY_ORDERED", call(doctor, "POST", "/lab-orders", body, 409).path("code").asText());
        call(otherDoctor, "POST", "/lab-orders", body, 403);

        Account lab = staff(Role.LAB);
        String report = "/lab-orders/" + order + "/report";
        assertTrue(call(lab, "GET", "/lab-orders?status=ORDERED", null, 200).findValuesAsText("id")
                .contains("" + order));
        call(patient, "GET", report, null, 404);
        upload(lab, report, "fake.pdf", "not a pdf".getBytes(StandardCharsets.UTF_8), 400);
        call(lab, "POST", report, null, 400);
        upload(lab, report, "blood.pdf", PDF, 200);
        upload(lab, report, "blood.pdf", PDF, 409);
        call(lab, "GET", report, null, 403);
        call(stranger, "GET", report, null, 403);
        call(otherDoctor, "GET", report, null, 403);
        for (Account allowed : List.of(patient, doctor)) {
            MockHttpServletResponse file = send(allowed, get("/api/v1" + report)).getResponse();
            assertEquals(200, file.getStatus());
            assertArrayEquals(PDF, file.getContentAsByteArray());
        }
        JsonNode mine = call(patient, "GET", "/patients/" + patientId + "/lab-orders", null, 200).get(0);
        assertEquals("REPORTED", mine.path("status").asText());
        assertEquals("blood.pdf", mine.path("fileName").asText());
    }

    @Test
    void recordsAreCheckedStoredUnderRandomNamesAndShared() throws Exception {
        byte[] large = new byte[6 * 1024 * 1024];
        System.arraycopy(PDF, 0, large, 0, PDF.length);
        upload(patient, "/records", "big.pdf", large, 400);
        upload(patient, "/records", "script.pdf", "<script>".getBytes(StandardCharsets.UTF_8), 400);
        JsonNode saved = upload(patient, "/records", "../../evil/जांच.pdf", PDF, 201);
        assertEquals("जांच.pdf", saved.path("fileName").asText());
        assertEquals("Old report", saved.path("type").asText());
        String path = jdbc.queryForObject("select file_path from medical_records where id = ?", String.class,
                saved.path("id").asLong());
        assertTrue(path.matches("[0-9a-f-]{36}\\.pdf"), path);
        assertTrue(Files.exists(Path.of("target/test-uploads", path)));

        String file = "/records/" + saved.path("id").asLong() + "/file";
        call(stranger, "GET", file, null, 403);
        call(otherDoctor, "GET", file, null, 403);
        assertArrayEquals(PDF, send(doctor, get("/api/v1" + file)).getResponse().getContentAsByteArray());
        assertEquals(1, call(doctor, "GET", "/patients/" + patientId + "/records", null, 200).size());
        assertEquals(1, audit.countByUserIdAndActionAndEntityAndEntityId(
                doctor.id(), "DOWNLOAD", "medical_records", saved.path("id").asLong()));
    }

    @Test
    void doctorLosesAccessWhenTheOnlyVisitIsCancelled() throws Exception {
        Account next = patient();
        long id = patientId(next);
        long later = book(next, slots(doctor, "2027-03-17").get(0));
        call(doctor, "GET", "/patients/" + id, null, 200);
        call(next, "PATCH", "/appointments/" + later + "/cancel", null, 200);
        call(doctor, "GET", "/patients/" + id, null, 403);
    }

    @Test
    void vitalsOutsideTheLimitsGiveAnAlert() throws Exception {
        JsonNode result = call(patient, "POST", "/vitals", """
                {"readings":[{"type":"BP_SYSTOLIC","value":165},{"type":"PULSE","value":72},
                 {"type":"TEMPERATURE","value":37.8}]}""", 201);
        assertEquals(1, result.path("alerts").size());
        assertEquals("BP_SYSTOLIC", result.path("alerts").get(0).path("type").asText());
        assertEquals(140, result.path("alerts").get(0).path("high").asInt());
        call(patient, "POST", "/vitals", "{\"readings\":[{\"type\":\"PULSE\",\"value\":999}]}", 400);
        call(patient, "POST", "/vitals", "{\"readings\":[{\"type\":\"NOPE\",\"value\":1}]}", 400);
        call(patient, "POST", "/vitals", "{\"readings\":[]}", 400);
        assertEquals(3, call(doctor, "GET", "/patients/" + patientId + "/vitals", null, 200).size());
    }

    @Test
    void noBillsWhilePaymentIsOff() throws Exception {
        changeStatus(doctor, visit, "COMPLETED", 200);
        assertEquals(0, call(patient, "GET", "/bills/me", null, 200).size());
        assertEquals("PAYMENT_OFF", call(patient, "POST", "/bills/1/pay", "{}", 409).path("code").asText());
        assertEquals(0, jdbc.queryForObject("select count(*) from bills where appointment_id = ?", Integer.class, visit));
    }
}
