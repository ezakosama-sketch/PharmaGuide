package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PrescriptionServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-07T10:00:00Z"), ZoneOffset.UTC);

    private Database db;
    private PrescriptionService service;
    private MedicalRecordService records;
    private Patient patient;
    private Patient otherPatient;
    private Doctor doctor;
    private Medicine amoxicillin;
    private Medicine paracetamol;

    @BeforeEach
    void setUp() {
        db = new Database();
        UserService users = new UserService(db);
        MedicineService medicines = new MedicineService(db);
        service = new PrescriptionService(db, CLOCK);
        records = new MedicalRecordService(db);
        patient = users.registerPatient("Alex", "alex@test.com", "Secret123", "+10000000001",
                LocalDate.of(1990, 1, 1), "Female", "1 Test Street");
        otherPatient = users.registerPatient("Sam", "sam@test.com", "Secret123", "+10000000002",
                LocalDate.of(1991, 1, 1), "Male", "2 Test Street");
        doctor = users.registerDoctor("Dr. Test", "doc@test.com", "Doctor123", "+10000000003",
                "General Medicine", 5, new BigDecimal("25"));
        amoxicillin = medicines.addMedicine("AmoxTest", "antibiotic", "500 mg", List.of("Amoxicillin"),
                List.of("Bacterial infection"), List.of(), List.of());
        paracetamol = medicines.addMedicine("ParaTest", "pain", "500 mg", List.of("Paracetamol"),
                List.of("Fever"), List.of(), List.of());
    }

    @Test
    void prescriptionIsLinkedToPatientAndDoctorAndDated() {
        Prescription p = service.createPrescription(doctor.getId(), patient.getId(), "Take after meals");
        assertEquals(patient.getId(), p.getPatientId());
        assertEquals(doctor.getId(), p.getDoctorId());
        assertEquals(LocalDate.of(2030, 1, 7), p.getPrescriptionDate());
        assertEquals(0, p.getTotalItems());
        assertEquals(p, service.getPrescriptionById(p.getPrescriptionId()));
    }

    @Test
    void createPrescriptionRequiresExistingDoctorAndPatient() {
        assertThrows(UserNotFoundException.class, () -> service.createPrescription(999, patient.getId(), ""));
        assertThrows(UserNotFoundException.class, () -> service.createPrescription(doctor.getId(), 999, ""));
        assertThrows(UserNotFoundException.class,
                () -> service.createPrescription(patient.getId(), patient.getId(), ""), "a patient cannot prescribe");
    }

    @Test
    void multipleMedicinesCanBeAddedAndRemoved() {
        Prescription p = service.createPrescription(doctor.getId(), patient.getId(), "");
        PrescriptionItem a = service.addPrescriptionItem(p.getPrescriptionId(), paracetamol.getMedicineId(),
                "1 tablet", "3 times daily", 5, "after food");
        service.addPrescriptionItem(p.getPrescriptionId(), amoxicillin.getMedicineId(), "1 capsule", "twice daily", 7, "");
        assertEquals(2, p.getTotalItems());
        assertTrue(p.getPrescriptionDetails().contains("3 times daily"));
        service.removePrescriptionItem(p.getPrescriptionId(), a.getItemId());
        assertEquals(1, p.getTotalItems());
        assertThrows(ValidationException.class, () -> service.removePrescriptionItem(p.getPrescriptionId(), a.getItemId()));
    }

    @Test
    void itemValidationRejectsBadInput() {
        Prescription p = service.createPrescription(doctor.getId(), patient.getId(), "");
        int pid = p.getPrescriptionId();
        int med = paracetamol.getMedicineId();
        assertThrows(MedicineNotFoundException.class, () -> service.addPrescriptionItem(pid, 999, "1", "daily", 3, ""));
        assertThrows(ValidationException.class, () -> service.addPrescriptionItem(pid, med, " ", "daily", 3, ""));
        assertThrows(ValidationException.class, () -> service.addPrescriptionItem(pid, med, "1", "", 3, ""));
        assertThrows(ValidationException.class, () -> service.addPrescriptionItem(pid, med, "1", "daily", 0, ""));
        service.addPrescriptionItem(pid, med, "1", "daily", 3, "");
        assertThrows(ValidationException.class, () -> service.addPrescriptionItem(pid, med, "2", "daily", 3, ""),
                "the same medicine twice in one prescription");
        assertThrows(ValidationException.class, () -> service.getPrescriptionById(777));
    }

    @Test
    void patientsOnlySeeTheirOwnPrescriptions() {
        service.createPrescription(doctor.getId(), patient.getId(), "");
        service.createPrescription(doctor.getId(), patient.getId(), "");
        service.createPrescription(doctor.getId(), otherPatient.getId(), "");
        assertEquals(2, service.getPatientPrescriptions(patient.getId()).size());
        assertEquals(1, service.getPatientPrescriptions(otherPatient.getId()).size());
        assertEquals(3, service.getDoctorPrescriptions(doctor.getId()).size());
    }

    @Test
    void emptyPrescriptionCanBeDiscardedButFilledOneCannot() {
        Prescription empty = service.createPrescription(doctor.getId(), patient.getId(), "");
        service.discardEmptyPrescription(empty.getPrescriptionId());
        assertTrue(service.getPatientPrescriptions(patient.getId()).isEmpty());
        Prescription filled = service.createPrescription(doctor.getId(), patient.getId(), "");
        service.addPrescriptionItem(filled.getPrescriptionId(), paracetamol.getMedicineId(), "1", "daily", 3, "");
        assertThrows(ValidationException.class, () -> service.discardEmptyPrescription(filled.getPrescriptionId()));
    }

    @Test
    void reminderCoversTheDurationOfTheItemAndCanBeDisabled() {
        Prescription p = service.createPrescription(doctor.getId(), patient.getId(), "");
        PrescriptionItem item = service.addPrescriptionItem(p.getPrescriptionId(), paracetamol.getMedicineId(),
                "1", "daily", 5, "");
        MedicationReminder r = service.createMedicationReminder(p.getPrescriptionId(), item.getItemId(), LocalTime.of(8, 0));
        assertEquals(LocalDate.of(2030, 1, 7), r.getStartDate());
        assertEquals(LocalDate.of(2030, 1, 11), r.getEndDate());
        assertTrue(r.isActive());
        assertEquals(1, service.getPatientReminders(patient.getId()).size());
        service.removePrescriptionItem(p.getPrescriptionId(), item.getItemId());
        assertFalse(r.isActive(), "removing an item disables its reminders");
        assertThrows(ValidationException.class,
                () -> service.createMedicationReminder(p.getPrescriptionId(), 999, LocalTime.of(8, 0)));
        assertThrows(ValidationException.class,
                () -> MedicationReminder.createReminder(1, 1, LocalTime.NOON, LocalDate.of(2030, 1, 5), LocalDate.of(2030, 1, 1)));
    }

    @Test
    void allergyRecordsBelongToTheCorrectPatient() {
        Allergy a = records.addAllergy(patient.getId(), "Penicillin", "Rash", "moderate");
        assertEquals(patient.getId(), a.getPatientId());
        assertEquals("MODERATE", a.getSeverity());
        assertEquals(1, records.getAllergies(patient.getId()).size());
        assertTrue(records.getAllergies(otherPatient.getId()).isEmpty());
        assertThrows(ValidationException.class,
                () -> records.getHistory(otherPatient.getId()).addAllergy(a), "allergy of another patient");
        assertThrows(ValidationException.class, () -> records.addAllergy(patient.getId(), "Dust", "Sneezing", "HUGE"));
        assertThrows(UserNotFoundException.class, () -> records.getHistory(doctor.getId()));
        a.updateAllergy("Hives", "SEVERE");
        assertTrue(a.getAllergyDetails().contains("Hives") && a.getAllergyDetails().contains("SEVERE"));
    }

    @Test
    void recordedAllergyProducesWarningForMatchingMedicine() {
        records.addAllergy(patient.getId(), "Amoxicillin", "Rash", "MODERATE");
        List<String> warnings = service.checkRecordedAllergies(patient.getId(),
                List.of(amoxicillin.getMedicineId(), paracetamol.getMedicineId()));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("AmoxTest") && warnings.get(0).contains("ALLERGY WARNING"));
        assertTrue(service.checkRecordedAllergies(otherPatient.getId(), List.of(amoxicillin.getMedicineId())).isEmpty());
    }

    @Test
    void medicalHistoryStoresDiseasesSurgeriesAndNotes() {
        records.addDisease(patient.getId(), "Asthma");
        records.addSurgery(patient.getId(), "Appendectomy 2015");
        records.addMedicalNote(patient.getId(), "Needs yearly check");
        String text = records.getHistory(patient.getId()).getMedicalHistory();
        assertTrue(text.contains("Asthma") && text.contains("Appendectomy") && text.contains("yearly"));
        assertTrue(records.getHistory(patient.getId()).removeDisease("asthma"));
        assertThrows(ValidationException.class, () -> records.addDisease(patient.getId(), " "));
    }

    @Test
    void readOnlyHistoryLookupDoesNotMutateDatabase() {
        db.getMedicalHistories().remove(otherPatient.getId());
        int idBefore = db.getIdGenerator().currentId("history");

        assertTrue(records.findHistory(otherPatient.getId()).isEmpty());
        assertTrue(records.getAllergies(otherPatient.getId()).isEmpty());
        assertEquals(0, records.getHistory(otherPatient.getId()).getHistoryId());
        assertFalse(db.getMedicalHistories().containsKey(otherPatient.getId()));
        assertEquals(idBefore, db.getIdGenerator().currentId("history"));
    }

    @Test
    void allergyDiseaseAndNoteUpdateAndRemovalApisWork() {
        Allergy a = records.addAllergy(patient.getId(), "Sulfa", "Rash", "MILD");
        records.updateAllergy(patient.getId(), a.getAllergyId(), "Anaphylaxis", "SEVERE");
        assertEquals("SEVERE", records.getAllergies(patient.getId()).get(0).getSeverity());
        assertTrue(records.removeAllergy(patient.getId(), a.getAllergyId()));
        assertTrue(records.getAllergies(patient.getId()).isEmpty());
        assertThrows(ValidationException.class, () -> records.removeAllergy(patient.getId(), a.getAllergyId()));

        records.addDisease(patient.getId(), "Migraine");
        assertTrue(records.removeDisease(patient.getId(), "migraine"));
        assertFalse(records.removeDisease(patient.getId(), "migraine"));

        records.addMedicalNote(patient.getId(), "Initial note");
        records.updateMedicalNote(patient.getId(), 0, "Updated note");
        assertEquals(List.of("Updated note"), records.getHistory(patient.getId()).getMedicalNotes());
        records.removeMedicalNote(patient.getId(), 0);
        assertTrue(records.getHistory(patient.getId()).getMedicalNotes().isEmpty());
        assertThrows(ValidationException.class, () -> records.updateMedicalNote(patient.getId(), 0, "Nope"));
    }

    @Test
    void reminderUpdateDisableDuplicateGuardAndDueQueriesWork() {
        Prescription p = service.createPrescription(doctor.getId(), patient.getId(), "");
        PrescriptionItem item = service.addPrescriptionItem(p.getPrescriptionId(), paracetamol.getMedicineId(),
                "1 tablet", "twice daily", 5, "after meal");

        service.updatePrescriptionItem(p.getPrescriptionId(), item.getItemId(),
                "2 tablets", "once daily", 7, "with water");
        assertEquals("2 tablets", item.getDosage());
        assertEquals(7, item.getDurationDays());

        MedicationReminder r1 = service.createMedicationReminder(p.getPrescriptionId(), item.getItemId(),
                LocalTime.of(8, 0));
        MedicationReminder r2 = service.createMedicationReminder(p.getPrescriptionId(), item.getItemId(),
                LocalTime.of(20, 0));
        assertThrows(ValidationException.class,
                () -> service.createMedicationReminder(p.getPrescriptionId(), item.getItemId(), LocalTime.of(8, 0)));

        assertEquals(2, service.getActivePatientReminders(patient.getId()).size());
        assertEquals(1, service.getDueReminders(patient.getId()).size(), "only 08:00 is due at 10:00");
        assertEquals(2, service.getDueReminders(patient.getId(), LocalDate.of(2030, 1, 8), LocalTime.of(21, 0)).size());
        assertTrue(service.getDueReminders(patient.getId(), LocalDate.of(2030, 1, 20), LocalTime.of(23, 0)).isEmpty());

        service.updateMedicationReminder(r1.getReminderId(), LocalTime.of(9, 30),
                LocalDate.of(2030, 1, 7), LocalDate.of(2030, 1, 13));
        assertEquals(LocalTime.of(9, 30), r1.getReminderTime());

        service.disableMedicationReminder(r2.getReminderId());
        assertFalse(r2.isActive());
        assertEquals(1, service.getActivePatientReminders(patient.getId()).size());
        assertThrows(ValidationException.class, () -> service.updateMedicationReminder(
                r2.getReminderId(), LocalTime.of(10, 0), LocalDate.of(2030, 1, 7), LocalDate.of(2030, 1, 10)));

        assertEquals("ACTIVE", service.getPrescriptionStatus(p));
        MedicationReminder custom = service.createMedicationReminder(p.getPrescriptionId(), item.getItemId(),
                LocalTime.of(14, 0), LocalDate.of(2030, 1, 7), LocalDate.of(2030, 1, 9));
        service.deleteMedicationReminder(custom.getReminderId());
        assertEquals(2, service.getPatientReminders(patient.getId()).size());
    }
}
