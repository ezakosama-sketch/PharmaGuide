package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.CashPayment;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.DataStorage;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataStorageTest {
    @TempDir
    Path tempDir;

    @Test
    void loadReturnsEmptyWhenNoFileExists() throws IOException {
        assertTrue(new DataStorage(tempDir.resolve("none.dat")).load().isEmpty());
    }

    @Test
    void sampleDataIsCompleteAndPasswordsAreHashed() {
        Database db = new Database();
        SampleData.populate(db);
        assertEquals(5, db.getUsers().size());
        assertFalse(db.getMedicines().isEmpty());
        assertEquals(2, db.getPharmacies().size());
        assertEquals(1, db.getAppointments().size());
        for (User u : db.getUsers().values()) {
            assertFalse(u.getPasswordHash().contains("123"), "no plaintext password stored");
            assertTrue(u.getPasswordHash().length() >= 40);
        }
        UserService users = new UserService(db);
        assertEquals(SampleData.ADMIN_EMAIL, users.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD).getEmail());
        assertTrue(users.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD) instanceof Patient);
        assertTrue(users.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD) instanceof Doctor);
    }

    @Test
    void sampleAllergyMatchesPenicillinClassAntibiotic() {
        Database db = new Database();
        SampleData.populate(db);
        int patientId = new UserService(db).findUserByEmail(SampleData.PATIENT_EMAIL).getId();
        Medicine amoxicillin = db.getMedicines().values().stream()
                .filter(m -> m.getName().startsWith("AmoxiCare")).findFirst().orElseThrow();
        List<String> warnings = new PrescriptionService(db).checkRecordedAllergies(patientId,
                List.of(amoxicillin.getMedicineId()));
        assertEquals(1, warnings.size());
    }

    @Test
    void savedDataIsRestoredIncludingAllModules() throws IOException {
        Database db = new Database();
        SampleData.populate(db);
        UserService users = new UserService(db);
        Patient patient = (Patient) users.findUserByEmail(SampleData.PATIENT_EMAIL);
        Doctor doctor = (Doctor) users.findUserByEmail(SampleData.DOCTOR_EMAIL);

        LocalDate day = LocalDate.now().plusDays(30);
        while (!doctor.getSchedule().isWorkingDay(day)) {
            day = day.plusDays(1);
        }
        Appointment booked = new AppointmentService(db).bookAppointment(patient.getId(), doctor.getId(), day,
                LocalTime.of(10, 0), "persist me");
        int medicineId = db.getMedicines().keySet().iterator().next();
        PrescriptionService prescriptions = new PrescriptionService(db);
        int prescriptionId = prescriptions.createPrescription(doctor.getId(), patient.getId(), "n").getPrescriptionId();
        prescriptions.addPrescriptionItem(prescriptionId, medicineId, "1", "daily", 3, "");
        PharmacyService pharmacies = new PharmacyService(db);
        int pharmacyId = pharmacies.getAllPharmacies().get(0).getPharmacyId();
        Order order = pharmacies.createOrder(patient.getId(), pharmacyId, Map.of(medicineId, 2));
        pharmacies.confirmOrder(order.getOrderId());
        pharmacies.processPayment(order.getOrderId(), new CashPayment(new BigDecimal("1000")));

        DataStorage storage = new DataStorage(tempDir.resolve("data").resolve("test.dat"));
        storage.save(db);
        Optional<Database> loaded = storage.load();
        assertTrue(loaded.isPresent());
        Database copy = loaded.get();

        assertEquals(db.getStatistics(), copy.getStatistics());
        assertEquals("persist me", copy.getAppointments().get(booked.getAppointmentId()).getNotes());
        Patient copyPatient = (Patient) copy.getUsers().get(patient.getId());
        assertTrue(copyPatient.checkPassword(SampleData.PATIENT_PASSWORD), "password hash survives a restart");
        Doctor copyDoctor = (Doctor) copy.getUsers().get(doctor.getId());
        assertEquals(doctor.getSchedule().describe(), copyDoctor.getSchedule().describe());
        assertEquals(1, copy.getPrescriptions().get(prescriptionId).getTotalItems());
        assertEquals(1, copy.getMedicalHistories().get(patient.getId()).getAllergies().size());
        assertEquals(db.getOrders().get(order.getOrderId()).getTotalAmount(),
                copy.getOrders().get(order.getOrderId()).getTotalAmount());
        assertEquals(db.getPharmacies().get(pharmacyId).searchMedicine(medicineId).orElseThrow().getQuantity(),
                copy.getPharmacies().get(pharmacyId).searchMedicine(medicineId).orElseThrow().getQuantity());

        Medicine m = copy.getMedicines().get(medicineId);
        assertSame(copy.getIngredients().get(m.getActiveIngredients().get(0).getIngredientId()),
                m.getActiveIngredients().get(0), "shared references are preserved");
        assertEquals(db.getIdGenerator().currentId("appointment"), copy.getIdGenerator().currentId("appointment"));
    }

    @Test
    void secondSaveKeepsBackupAndBrokenMainFileFallsBackToIt() throws IOException {
        Database db = new Database();
        SampleData.populate(db);
        DataStorage storage = new DataStorage(tempDir.resolve("test.dat"));
        storage.save(db);
        new UserService(db).registerAdmin("Second", "second@test.com", "Admin1234", "+10000000099", "BASIC");
        storage.save(db);
        assertTrue(Files.exists(storage.getBackupFile()));

        Files.writeString(storage.getFile(), "this is not a serialized database");
        Database restored = storage.load().orElseThrow();
        assertEquals(5, restored.getUsers().size(), "the backup contains the previous save");
    }

    @Test
    void corruptFilesWithoutBackupThrowIoExceptionAndCanBeQuarantined() throws IOException {
        DataStorage storage = new DataStorage(tempDir.resolve("broken.dat"));
        Files.writeString(storage.getFile(), "garbage");
        assertThrows(IOException.class, storage::load);
        storage.quarantineCorruptFiles();
        assertFalse(Files.exists(storage.getFile()));
        assertTrue(storage.load().isEmpty());
        try (var files = Files.list(tempDir)) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().contains(".corrupt-")));
        }
    }

    @Test
    void serializationFilterRejectsForeignClasses() throws IOException {
        DataStorage storage = new DataStorage(tempDir.resolve("evil.dat"));
        try (java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(Files.newOutputStream(storage.getFile()))) {
            out.writeObject(new javax.swing.DefaultListModel<String>());
        }
        assertThrows(IOException.class, storage::load);
        assertNotNull(storage.getFile());
    }
}
