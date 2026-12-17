package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.utilities.PasswordUtil;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthorizationSecurityTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-06T08:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate MONDAY = LocalDate.of(2030, 1, 7);

    private Database db;
    private SessionContext session;
    private UserService users;
    private AppointmentService appointments;
    private MedicalRecordService records;
    private MedicineService medicines;
    private PrescriptionService prescriptions;
    private PharmacyService pharmacies;

    private Admin admin;
    private Doctor doctor1;
    private Doctor doctor2;
    private Patient patient1;
    private Patient patient2;
    private Medicine medicine;
    private Pharmacy pharmacy;

    @BeforeEach
    void setUp() {
        db = new Database();
        session = new SessionContext();
        users = new UserService(db, session);
        appointments = new AppointmentService(db, CLOCK, session);
        records = new MedicalRecordService(db, session);
        medicines = new MedicineService(db, session);
        prescriptions = new PrescriptionService(db, CLOCK, session);
        pharmacies = new PharmacyService(db, CLOCK, session);

        String salt = PasswordUtil.generateSalt();
        admin = new Admin(db.getIdGenerator().nextId("user"), "Admin", "admin@test.com", "+10000000001",
                PasswordUtil.hashPassword("AdminPass1", salt), salt, "SUPER");
        db.getUsers().put(admin.getId(), admin);

        users.login("admin@test.com", "AdminPass1");
        doctor1 = users.registerDoctor("Dr. One", "doc1@test.com", "DoctorPass1", "+10000000002",
                "General Medicine", 10, new BigDecimal("30.00"));
        doctor2 = users.registerDoctor("Dr. Two", "doc2@test.com", "DoctorPass1", "+10000000003",
                "Cardiology", 8, new BigDecimal("50.00"));
        medicine = medicines.addMedicine("Para500", "Pain", "500mg", List.of("Paracetamol"),
                List.of("Fever"), List.of(), List.of());
        pharmacy = pharmacies.addPharmacy("Central", "1 Main St", "+10000000009");
        pharmacies.updateInventory(pharmacy.getPharmacyId(), medicine.getMedicineId(), 20,
                new BigDecimal("4.00"), 5);
        users.logout();

        patient1 = users.registerPatient("Patient One", "p1@test.com", "PatientPass1", "+10000000004",
                LocalDate.of(1990, 1, 1), "Female", "10 Road");
        patient2 = users.registerPatient("Patient Two", "p2@test.com", "PatientPass1", "+10000000005",
                LocalDate.of(1992, 2, 2), "Male", "20 Road");
    }

    @Test
    void unauthenticatedCallsAreRejectedAcrossServices() {
        assertThrows(UnauthorizedException.class, () -> users.getAllUsers());
        assertThrows(UnauthorizedException.class, () -> users.registerDoctor("X", "x@test.com",
                "DoctorPass1", "+10000000099", "ENT", 2, BigDecimal.TEN));
        assertThrows(UnauthorizedException.class, () -> appointments.searchDoctors(""));
        assertThrows(UnauthorizedException.class, () -> appointments.bookAppointment(
                patient1.getId(), doctor1.getId(), MONDAY, LocalTime.of(9, 0), ""));
        assertThrows(UnauthorizedException.class, () -> records.getHistory(patient1.getId()));
        assertThrows(UnauthorizedException.class, () -> medicines.getAllMedicines());
        assertThrows(UnauthorizedException.class, () -> prescriptions.getPatientPrescriptions(patient1.getId()));
        assertThrows(UnauthorizedException.class, () -> pharmacies.getAllPharmacies());
    }

    @Test
    void patientCanOnlyAccessOwnRecordsPrescriptionsAppointmentsAndOrders() {
        users.login("p1@test.com", "PatientPass1");
        Appointment appt = appointments.bookAppointment(patient1.getId(), doctor1.getId(), MONDAY,
                LocalTime.of(9, 0), "check");
        Order order = pharmacies.createOrder(patient1.getId(), pharmacy.getPharmacyId(),
                Map.of(medicine.getMedicineId(), 1));

        assertEquals(0, records.getAllergies(patient1.getId()).size());
        assertThrows(UnauthorizedException.class, () -> records.getHistory(patient2.getId()));
        assertThrows(UnauthorizedException.class, () -> records.addAllergy(patient1.getId(), "Dust", "Sneeze", "MILD"));
        assertThrows(UnauthorizedException.class, () -> prescriptions.getPatientPrescriptions(patient2.getId()));
        assertThrows(UnauthorizedException.class, () -> prescriptions.checkRecordedAllergies(
                patient2.getId(), List.of(medicine.getMedicineId())));
        assertThrows(UnauthorizedException.class, () -> appointments.bookAppointment(
                patient2.getId(), doctor1.getId(), MONDAY, LocalTime.of(10, 0), ""));
        assertThrows(UnauthorizedException.class, () -> appointments.confirmAppointment(appt.getAppointmentId()));
        assertThrows(UnauthorizedException.class, () -> pharmacies.createOrder(
                patient2.getId(), pharmacy.getPharmacyId(), Map.of(medicine.getMedicineId(), 1)));
        assertThrows(UnauthorizedException.class, () -> users.getAllUsers());
        assertThrows(UnauthorizedException.class, () -> medicines.addMedicine("New", "", "", List.of("X"),
                null, null, null));

        users.logout();
        users.login("p2@test.com", "PatientPass1");
        assertThrows(UnauthorizedException.class, () -> appointments.getAppointmentById(appt.getAppointmentId()));
        assertThrows(UnauthorizedException.class, () -> appointments.cancelAppointment(appt.getAppointmentId()));
        assertThrows(UnauthorizedException.class, () -> appointments.rescheduleAppointment(
                appt.getAppointmentId(), MONDAY, LocalTime.of(11, 0)));
        assertThrows(UnauthorizedException.class, () -> pharmacies.getOrderById(order.getOrderId()));
        assertThrows(UnauthorizedException.class, () -> pharmacies.cancelOrder(order.getOrderId()));
    }

    @Test
    void doctorCanOnlyAccessAuthorizedPatientsAndOwnAppointments() {
        users.login("p1@test.com", "PatientPass1");
        Appointment appt = appointments.bookAppointment(patient1.getId(), doctor1.getId(), MONDAY,
                LocalTime.of(9, 0), "check");
        users.logout();

        users.login("doc2@test.com", "DoctorPass1");
        assertThrows(UnauthorizedException.class, () -> records.getHistory(patient1.getId()));
        assertThrows(UnauthorizedException.class, () -> records.addAllergy(patient1.getId(), "Penicillin", "Rash", "SEVERE"));
        assertThrows(UnauthorizedException.class, () -> prescriptions.createPrescription(
                doctor2.getId(), patient1.getId(), "rx"));
        assertThrows(UnauthorizedException.class, () -> appointments.confirmAppointment(appt.getAppointmentId()));
        assertThrows(UnauthorizedException.class, () -> appointments.getDoctorAppointments(doctor1.getId()));
        users.logout();

        users.login("doc1@test.com", "DoctorPass1");
        appointments.confirmAppointment(appt.getAppointmentId());
        var allergy = records.addAllergy(patient1.getId(), "Penicillin", "Rash", "SEVERE");
        records.updateAllergy(patient1.getId(), allergy.getAllergyId(), "Hives", "MODERATE");
        records.addDisease(patient1.getId(), "Asthma");
        records.removeDisease(patient1.getId(), "Asthma");
        records.addMedicalNote(patient1.getId(), "Follow up");
        records.updateMedicalNote(patient1.getId(), 0, "Follow up 2");
        records.removeMedicalNote(patient1.getId(), 0);
        Prescription rx = prescriptions.createPrescription(doctor1.getId(), patient1.getId(), "ok");
        var item = prescriptions.addPrescriptionItem(rx.getPrescriptionId(), medicine.getMedicineId(), "1", "daily", 3, "");
        prescriptions.updatePrescriptionItem(rx.getPrescriptionId(), item.getItemId(), "2", "daily", 4, "with food");
        var rem = prescriptions.createMedicationReminder(rx.getPrescriptionId(), item.getItemId(), LocalTime.of(8, 0));
        assertEquals(1, prescriptions.getPatientPrescriptions(patient1.getId()).size());
        users.logout();

        users.login("p2@test.com", "PatientPass1");
        assertThrows(UnauthorizedException.class, () -> prescriptions.disableMedicationReminder(rem.getReminderId()));
        assertThrows(UnauthorizedException.class, () -> prescriptions.getActivePatientReminders(patient1.getId()));
        assertThrows(UnauthorizedException.class, () -> prescriptions.getDueReminders(patient1.getId()));
        users.logout();

        users.login("p1@test.com", "PatientPass1");
        prescriptions.disableMedicationReminder(rem.getReminderId());
    }

    @Test
    void adminHasManagementPermissions() {
        users.login("admin@test.com", "AdminPass1");
        assertEquals(5, users.getAllUsers().size());
        assertEquals(0, appointments.getAllAppointments().size());
        assertEquals(0, pharmacies.getAllOrders().size());
        assertThrows(UnauthorizedException.class, () -> records.addDisease(patient1.getId(), "Flu"));

        users.deactivateUser(patient2.getId());
        assertThrows(UnauthorizedException.class, () -> users.changePassword(
                patient1.getId(), "PatientPass1", "NewPass123"));
        users.reactivateUser(patient2.getId());
        users.logout();

        users.login("p1@test.com", "PatientPass1");
        assertThrows(UnauthorizedException.class, () -> users.reactivateUser(patient2.getId()));
        users.changePassword(patient1.getId(), "PatientPass1", "NewPass123");
        assertThrows(UnauthorizedException.class, () -> pharmacies.updatePharmacy(
                pharmacy.getPharmacyId(), "Hack", "Nowhere", "+10000000099"));
        assertThrows(UnauthorizedException.class, () -> pharmacies.removeInventoryItem(
                pharmacy.getPharmacyId(), medicine.getMedicineId()));
        Order p1Order = pharmacies.createOrder(patient1.getId(), pharmacy.getPharmacyId(),
                Map.of(medicine.getMedicineId(), 1));
        pharmacies.updateOrderItemQuantity(p1Order.getOrderId(), medicine.getMedicineId(), 2);
        users.logout();

        users.login("p2@test.com", "PatientPass1");
        assertThrows(UnauthorizedException.class, () -> pharmacies.updateOrderItemQuantity(
                p1Order.getOrderId(), medicine.getMedicineId(), 1));
        assertThrows(UnauthorizedException.class, () -> pharmacies.removeOrderItem(
                p1Order.getOrderId(), medicine.getMedicineId()));
    }
}
