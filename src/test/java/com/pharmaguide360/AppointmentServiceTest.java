package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.exceptions.AppointmentConflictException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AppointmentServiceTest {
    /** Fixed "today": Sunday 2030-01-06 at 08:00 UTC. The next Monday is 2030-01-07. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-06T08:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate MONDAY = LocalDate.of(2030, 1, 7);
    private static final LocalDate SATURDAY = LocalDate.of(2030, 1, 12);

    private Database db;
    private AppointmentService service;
    private Patient patient;
    private Patient patient2;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        db = new Database();
        UserService users = new UserService(db);
        service = new AppointmentService(db, CLOCK);
        patient = users.registerPatient("Alex", "alex@test.com", "Secret123", "+10000000001",
                LocalDate.of(1990, 1, 1), "Female", "1 Test Street");
        patient2 = users.registerPatient("Sam", "sam@test.com", "Secret123", "+10000000002",
                LocalDate.of(1991, 1, 1), "Male", "2 Test Street");
        doctor = users.registerDoctor("Dr. Test", "doc@test.com", "Doctor123", "+10000000003",
                "General Medicine", 5, new BigDecimal("25"));
    }

    @Test
    void mondayIsAWorkingDayInTheFixture() {
        assertEquals(DayOfWeek.MONDAY, MONDAY.getDayOfWeek());
        assertEquals(DayOfWeek.SATURDAY, SATURDAY.getDayOfWeek());
    }

    @Test
    void bookingCreatesPendingAppointment() {
        Appointment a = service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(9, 30), "checkup");
        assertEquals(AppointmentStatus.PENDING, a.getStatus());
        assertEquals(a, service.getAppointmentById(a.getAppointmentId()));
        assertEquals(1, service.getPatientAppointments(patient.getId()).size());
        assertEquals(1, service.getDoctorAppointments(doctor.getId()).size());
    }

    @Test
    void doubleBookingIsDetectedAndRejected() {
        service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(10, 0), "");
        assertTrue(service.checkAppointmentConflict(doctor.getId(), MONDAY, LocalTime.of(10, 0)));
        assertFalse(service.checkAppointmentConflict(doctor.getId(), MONDAY, LocalTime.of(10, 30)));
        assertThrows(AppointmentConflictException.class,
                () -> service.bookAppointment(patient2.getId(), doctor.getId(), MONDAY, LocalTime.of(10, 0), ""));
    }

    @Test
    void patientCannotHaveTwoAppointmentsAtTheSameTime() {
        UserService users = new UserService(db);
        Doctor other = users.registerDoctor("Dr. Two", "two@test.com", "Doctor123", "+10000000004",
                "Dermatology", 3, new BigDecimal("30"));
        service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(10, 0), "");
        assertThrows(AppointmentConflictException.class,
                () -> service.bookAppointment(patient.getId(), other.getId(), MONDAY, LocalTime.of(10, 0), ""));
    }

    @Test
    void cancelledSlotCanBeBookedAgain() {
        Appointment a = service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(11, 0), "");
        service.cancelAppointment(a.getAppointmentId());
        assertEquals(AppointmentStatus.CANCELLED, a.getStatus());
        assertFalse(service.checkAppointmentConflict(doctor.getId(), MONDAY, LocalTime.of(11, 0)));
        service.bookAppointment(patient2.getId(), doctor.getId(), MONDAY, LocalTime.of(11, 0), "");
    }

    @Test
    void bookingInThePastIsRejected() {
        assertThrows(ValidationException.class, () -> service.bookAppointment(patient.getId(), doctor.getId(),
                LocalDate.of(2030, 1, 4), LocalTime.of(9, 0), ""));
    }

    @Test
    void nonWorkingDayOutsideHoursAndMisalignedTimeAreRejected() {
        assertThrows(ValidationException.class, () -> service.bookAppointment(patient.getId(), doctor.getId(),
                SATURDAY, LocalTime.of(9, 0), ""));
        assertThrows(ValidationException.class, () -> service.bookAppointment(patient.getId(), doctor.getId(),
                MONDAY, LocalTime.of(8, 30), ""));
    }

    @Test
    void lastSlotOfTheDayFitsButTimeAfterEndDoesNot() {
        service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(16, 30), "");
        assertThrows(ValidationException.class, () -> service.bookAppointment(patient2.getId(), doctor.getId(),
                MONDAY, LocalTime.of(17, 0), ""));
        assertThrows(ValidationException.class, () -> service.bookAppointment(patient2.getId(), doctor.getId(),
                MONDAY, LocalTime.of(9, 15), ""));
    }

    @Test
    void unknownPatientOrDoctorIsRejected() {
        assertThrows(UserNotFoundException.class, () -> service.bookAppointment(999, doctor.getId(), MONDAY,
                LocalTime.of(9, 0), ""));
        assertThrows(UserNotFoundException.class, () -> service.bookAppointment(patient.getId(), 999, MONDAY,
                LocalTime.of(9, 0), ""));
        // a patient id is not a doctor id
        assertThrows(UserNotFoundException.class, () -> service.bookAppointment(patient.getId(), patient2.getId(),
                MONDAY, LocalTime.of(9, 0), ""));
    }

    @Test
    void statusChangesFollowTheStateMachine() {
        Appointment a = service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(12, 0), "");
        assertThrows(ValidationException.class, () -> service.completeAppointment(a.getAppointmentId()));
        service.confirmAppointment(a.getAppointmentId());
        assertThrows(ValidationException.class, () -> service.confirmAppointment(a.getAppointmentId()));
        service.completeAppointment(a.getAppointmentId());
        assertEquals(AppointmentStatus.COMPLETED, a.getStatus());
        assertThrows(ValidationException.class, () -> service.cancelAppointment(a.getAppointmentId()),
                "completed appointments cannot be cancelled");
    }

    @Test
    void cancellingTwiceFails() {
        Appointment a = service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(12, 30), "");
        service.cancelAppointment(a.getAppointmentId());
        assertThrows(ValidationException.class, () -> service.cancelAppointment(a.getAppointmentId()));
        assertThrows(ValidationException.class, () -> service.getAppointmentById(12345));
    }

    @Test
    void availableSlotsExcludeBookedAndPastSlots() {
        List<LocalTime> before = service.getAvailableSlots(doctor.getId(), MONDAY);
        assertEquals(16, before.size());
        service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(9, 0), "");
        List<LocalTime> after = service.getAvailableSlots(doctor.getId(), MONDAY);
        assertEquals(15, after.size());
        assertFalse(after.contains(LocalTime.of(9, 0)));
        assertTrue(service.getAvailableSlots(doctor.getId(), SATURDAY).isEmpty());
    }

    @Test
    void searchDoctorsFindsByNameAndSpecialization() {
        assertEquals(1, service.searchDoctors("general").size());
        assertEquals(1, service.searchDoctors("TEST").size());
        assertTrue(service.searchDoctors("zzz").isEmpty());
        assertEquals(1, service.searchDoctors("").size());
    }

    @Test
    void doctorScheduleValidation() {
        DoctorSchedule schedule = new DoctorSchedule();
        assertTrue(schedule.isWorkingDay(DayOfWeek.MONDAY));
        assertFalse(schedule.isWorkingDay(DayOfWeek.SUNDAY));
        assertTrue(schedule.isWithinWorkingHours(LocalTime.of(9, 0)));
        assertTrue(schedule.isWithinWorkingHours(LocalTime.of(16, 30)));
        assertFalse(schedule.isWithinWorkingHours(LocalTime.of(17, 0)));
        assertFalse(schedule.isWithinWorkingHours(LocalTime.of(8, 59)));
        assertTrue(schedule.isSlotAligned(LocalTime.of(9, 30)));
        assertFalse(schedule.isSlotAligned(LocalTime.of(9, 10)));
        assertThrows(ValidationException.class, () -> schedule.updateWorkingHours(LocalTime.of(17, 0),
                LocalTime.of(9, 0), 30));
        assertThrows(ValidationException.class, () -> schedule.updateWorkingHours(LocalTime.of(9, 0),
                LocalTime.of(9, 20), 30));
        assertThrows(ValidationException.class, () -> new DoctorSchedule(EnumSet.noneOf(DayOfWeek.class),
                LocalTime.of(9, 0), LocalTime.of(17, 0), 30));
        schedule.addWorkingDay(DayOfWeek.SATURDAY);
        assertTrue(schedule.isWorkingDay(LocalDate.of(2030, 1, 12)));
        schedule.removeWorkingDay(DayOfWeek.SATURDAY);
        assertFalse(schedule.isWorkingDay(LocalDate.of(2030, 1, 12)));
    }

    @Test
    void lastWorkingDayCannotBeRemoved() {
        DoctorSchedule schedule = new DoctorSchedule(EnumSet.of(DayOfWeek.MONDAY), LocalTime.of(9, 0),
                LocalTime.of(12, 0), 60);
        assertThrows(ValidationException.class, () -> schedule.removeWorkingDay(DayOfWeek.MONDAY));
        assertEquals(List.of(LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0)),
                schedule.getAvailableSlots(MONDAY, List.of()));
    }

    @Test
    void doctorUpdateScheduleChangesBookingRules() {
        doctor.updateSchedule(EnumSet.of(DayOfWeek.SATURDAY), LocalTime.of(10, 0), LocalTime.of(12, 0), 20);
        assertThrows(ValidationException.class, () -> service.bookAppointment(patient.getId(), doctor.getId(),
                MONDAY, LocalTime.of(10, 0), ""));
        Appointment a = service.bookAppointment(patient.getId(), doctor.getId(), SATURDAY, LocalTime.of(10, 40), "");
        assertEquals(LocalTime.of(10, 40), a.getTime());
    }

    @Test
    void rescheduleValidatesAvailabilityConflictsAndFreesOldSlot() {
        Appointment a1 = service.bookAppointment(patient.getId(), doctor.getId(), MONDAY, LocalTime.of(9, 0), "");
        Appointment a2 = service.bookAppointment(patient2.getId(), doctor.getId(), MONDAY, LocalTime.of(10, 0), "");

        assertThrows(AppointmentConflictException.class,
                () -> service.rescheduleAppointment(a1.getAppointmentId(), MONDAY, LocalTime.of(10, 0)));
        assertThrows(ValidationException.class,
                () -> service.rescheduleAppointment(a1.getAppointmentId(), SATURDAY, LocalTime.of(9, 0)));
        assertThrows(ValidationException.class,
                () -> service.rescheduleAppointment(a1.getAppointmentId(), LocalDate.of(2030, 1, 4), LocalTime.of(9, 0)));

        service.rescheduleAppointment(a1.getAppointmentId(), MONDAY, LocalTime.of(11, 0));
        assertEquals(LocalTime.of(11, 0), a1.getTime());
        assertFalse(service.checkAppointmentConflict(doctor.getId(), MONDAY, LocalTime.of(9, 0)));

        service.cancelAppointment(a2.getAppointmentId());
        assertThrows(ValidationException.class,
                () -> service.rescheduleAppointment(a2.getAppointmentId(), MONDAY, LocalTime.of(12, 0)));
    }
}
