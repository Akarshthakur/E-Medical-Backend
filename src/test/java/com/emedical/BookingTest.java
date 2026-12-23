package com.emedical;

import com.emedical.notification.NotificationRepository;
import com.emedical.notification.NotificationSender;
import com.emedical.notification.ReminderService;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class BookingTest extends IntegrationTest {

    private static final String NEXT_WEEK = "2027-03-17";

    @Autowired
    private ReminderService reminders;
    @Autowired
    private NotificationRepository notifications;
    @MockitoBean
    private NotificationSender sender;

    @Test
    void fiftyUsersBookTheSameSlotAndOnlyOneWins() throws Exception {
        JsonNode slot = slots(verifiedDoctor(), TODAY).get(0);
        List<Account> people = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            people.add(patient());
        }
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> answers = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(50)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Account person : people) {
                results.add(pool.submit(() -> {
                    start.await();
                    return send(person, post("/api/v1/appointments").contentType(MediaType.APPLICATION_JSON)
                            .content(bookBody(slot))).getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                answers.add(result.get());
            }
        }
        assertEquals(1, Collections.frequency(answers, 201), answers.toString());
        assertEquals(49, Collections.frequency(answers, 409), answers.toString());
    }

    @Test
    void bookedSlotDisappearsAndCancelledSlotCanBeBookedAgain() throws Exception {
        Account doctor = verifiedDoctor();
        String free = "/doctors/" + doctorId(doctor) + "/slots?date=" + NEXT_WEEK;
        JsonNode slot = slots(doctor, NEXT_WEEK).get(1);
        Account first = patient();
        Account second = patient();

        long visit = book(first, slot);
        assertEquals(3, call(second, "GET", free, null, 200).size());
        assertEquals("SLOT_TAKEN", call(second, "POST", "/appointments", bookBody(slot), 409).path("code").asText());

        call(second, "PATCH", "/appointments/" + visit + "/cancel", null, 403);
        assertEquals("CANCELLED",
                call(first, "PATCH", "/appointments/" + visit + "/cancel", null, 200).path("status").asText());
        assertEquals(4, call(second, "GET", free, null, 200).size());
        JsonNode again = call(second, "POST", "/appointments", bookBody(slot), 201);
        assertEquals(2, again.path("tokenNo").asInt());
        assertEquals("BOOKED", again.path("status").asText());
    }

    @Test
    void cancellingStopsTwoHoursBeforeTheStart() throws Exception {
        JsonNode slots = slots(verifiedDoctor(), NEXT_WEEK);
        Account patient = patient();
        long early = book(patient, slots.get(0));
        long late = book(patient, slots.get(1));

        clock.set(Instant.parse(slots.get(0).path("startTime").asText()).minus(Duration.ofHours(2)));
        call(patient, "PATCH", "/appointments/" + early + "/cancel", null, 200);
        clock.set(Instant.parse(slots.get(1).path("startTime").asText()).minus(Duration.ofHours(1)));
        assertEquals("TOO_LATE",
                call(patient, "PATCH", "/appointments/" + late + "/cancel", null, 409).path("code").asText());
    }

    @Test
    void unverifiedDoctorIsHiddenAndCannotBeBooked() throws Exception {
        Account doctor = doctor();
        long id = doctorId(doctor);
        JsonNode slot = slots(doctor, TODAY).get(0);
        Account patient = patient();
        assertFalse(call(patient, "GET", "/doctors", null, 200).findValuesAsText("id").contains("" + id));
        assertEquals(0, call(patient, "GET", "/doctors/" + id + "/slots?date=" + TODAY, null, 200).size());
        call(patient, "POST", "/appointments", bookBody(slot), 400);
    }

    @Test
    void searchAcceptsTheEmptyFiltersOfTheWebsite() throws Exception {
        long id = doctorId(verifiedDoctor());
        Account patient = patient();
        JsonNode all = call(patient, "GET", "/doctors?departmentId=&name=&maxFee=", null, 200);
        assertTrue(all.findValuesAsText("id").contains("" + id));
        assertTrue(all.get(0).path("fee").isNull(), "patients see no prices while payment is off");
        assertTrue(call(patient, "GET", "/doctors?departmentId=1&name=test%20DOC", null, 200).size() > 0);
        assertEquals(0, call(patient, "GET", "/doctors?departmentId=2&name=Test%20DOCTOR", null, 200).size());
        assertEquals(0, call(patient, "GET", "/doctors?name=%25", null, 200).size());
    }

    @Test
    void slotsKeepTokenOrderAndNeverOverlap() throws Exception {
        Account doctor = verifiedDoctor();
        JsonNode first = slots(doctor, NEXT_WEEK);
        assertEquals("[1, 2, 3, 4]", first.findValuesAsText("tokenNo").toString());
        assertEquals("2027-03-17T04:30:00Z", first.get(0).path("startTime").asText());
        String body = "{\"date\":\"" + NEXT_WEEK + "\",\"from\":\"%s\",\"to\":\"%s\",\"minutes\":%s}";
        assertEquals("SLOTS_EXIST",
                call(doctor, "POST", "/doctors/me/slots", body.formatted("10:05", "11:00", 20), 409)
                        .path("code").asText());
        assertEquals("[5, 6]", call(doctor, "POST", "/doctors/me/slots", body.formatted("10:00", "11:30", 15), 201)
                .findValuesAsText("tokenNo").toString());
        call(doctor, "POST", "/doctors/me/slots", body.formatted("12:00", "11:00", 15), 400);
        call(doctor, "POST", "/doctors/me/slots", body.formatted("10:00", "11:00", 0), 400);
        call(doctor, "POST", "/doctors/me/slots", body.formatted("bad", "11:00", 15), 400);
        call(doctor, "POST", "/doctors/me/slots", body.replace(NEXT_WEEK, "2027-03-09")
                .formatted("10:00", "11:00", 15), 400);
    }

    @Test
    void queueShowsTokenNumbersOnlyAndStatusFollowsTheDiagram() throws Exception {
        Account doctor = verifiedDoctor();
        JsonNode slots = slots(doctor, TODAY);
        Account patient = patient();
        long one = book(patient, slots.get(0));
        long two = book(patient(), slots.get(1));
        long three = book(patient(), slots.get(2));
        String queue = "/doctors/" + doctorId(doctor) + "/queue?date=" + TODAY;

        changeStatus(verifiedDoctor(), one, "IN_CONSULTATION", 403);
        changeStatus(doctor, one, "COMPLETED", 409);
        changeStatus(doctor, one, "CANCELLED", 409);
        changeStatus(doctor, one, "IN_CONSULTATION", 200);
        assertEquals("DOCTOR_BUSY", changeStatus(doctor, two, "IN_CONSULTATION", 409).path("code").asText());
        changeStatus(doctor, two, "NO_SHOW", 200);
        assertEquals("{\"nowServing\":1,\"waiting\":[3],\"done\":[]}",
                call(patient, "GET", queue, null, 200).toString());
        changeStatus(doctor, one, "COMPLETED", 200);
        changeStatus(doctor, one, "IN_CONSULTATION", 409);
        assertEquals("{\"nowServing\":null,\"waiting\":[3],\"done\":[1]}",
                call(patient, "GET", queue, null, 200).toString());
        call(patient, "GET", "/appointments/" + three, null, 403);
        assertEquals(1, call(patient, "GET", "/appointments/me", null, 200).size());
        assertEquals(3, call(doctor, "GET", "/appointments/me?date=" + TODAY, null, 200).size());
        assertEquals(0, call(doctor, "GET", "/appointments/me?date=" + NEXT_WEEK, null, 200).size());

        long later = book(patient, slots(doctor, NEXT_WEEK).get(0));
        assertEquals("TOO_EARLY", changeStatus(doctor, later, "IN_CONSULTATION", 409).path("code").asText());
    }

    @Test
    void reminderIsSentOnceOneDayBeforeAndNotAfterCancelling() throws Exception {
        when(sender.isReady()).thenReturn(true);
        JsonNode slots = slots(verifiedDoctor(), NEXT_WEEK);
        Account keeps = patient();
        Account cancels = patient();
        Account broken = patient();
        book(keeps, slots.get(0));
        long cancelled = book(cancels, slots.get(1));
        book(broken, slots.get(2));
        call(cancels, "PATCH", "/appointments/" + cancelled + "/cancel", null, 200);
        doThrow(new MailSendException("down")).when(sender)
                .send(argThat(user -> user != null && user.getEmail().equals(broken.email())), any());

        clock.set(Instant.parse("2027-03-16T04:29:00Z"));
        reminders.sendDue();
        verify(sender, never()).send(argThat(user -> user.getEmail().equals(keeps.email())), any());

        clock.set(Instant.parse("2027-03-16T05:10:00Z"));
        reminders.sendDue();
        reminders.sendDue();
        verify(sender, times(1)).send(argThat(user -> user.getEmail().equals(keeps.email())),
                contains("Wednesday 17 March 2027, 10:00"));
        verify(sender, times(1)).send(argThat(user -> user.getEmail().equals(broken.email())), any());
        verify(sender, never()).send(argThat(user -> user.getEmail().equals(cancels.email())), any());
        assertTrue(notifications.findDueIds(clock.instant()).isEmpty());
    }
}
