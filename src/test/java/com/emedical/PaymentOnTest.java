package com.emedical;

import com.emedical.auth.Role;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@TestPropertySource(properties = "emedical.payment.enabled=true")
class PaymentOnTest extends IntegrationTest {

    @Test
    void billAddsFeeTestsAndMedicines() throws Exception {
        Account doctor = verifiedDoctor();
        Account patient = patient();
        long visit = book(patient, slots(doctor, TODAY).get(0));
        changeStatus(doctor, visit, "IN_CONSULTATION", 200);
        JsonNode test = call(doctor, "GET", "/lab-tests", null, 200).get(0);
        call(doctor, "POST", "/lab-orders",
                "{\"appointmentId\":%d,\"labTestId\":%d}".formatted(visit, test.path("id").asLong()), 201);
        long ibuprofen = medicine("Ibuprofen 400 mg");
        long paper = call(doctor, "POST", "/prescriptions", prescription(visit, ibuprofen, 7, ""), 201)
                .path("id").asLong();
        changeStatus(doctor, visit, "COMPLETED", 200);

        JsonNode bill = call(patient, "GET", "/bills/me", null, 200).get(0);
        assertEquals(300 + test.path("price").asInt(), bill.path("total").asInt());
        String pay = "/bills/" + bill.path("id").asLong() + "/pay";
        call(patient(), "POST", pay, "{}", 403);
        assertEquals("PAID", call(patient, "POST", pay, "{}", 200).path("status").asText());
        assertEquals("ALREADY_PAID", call(patient, "POST", pay, "{}", 409).path("code").asText());

        Account pharmacist = staff(Role.PHARMACIST);
        call(pharmacist, "PATCH", "/pharmacy/medicines/" + ibuprofen + "/stock", "{\"add\":20}", 200);
        call(pharmacist, "POST", "/pharmacy/prescriptions/" + paper + "/dispense", "{}", 200);
        bill = call(patient, "GET", "/bills/me", null, 200).get(0);
        assertEquals(14, bill.path("medicineTotal").asInt());
        assertEquals("UNPAID", bill.path("status").asText());
        assertEquals(14, bill.path("total").asInt() - bill.path("paidAmount").asInt());
    }
}
