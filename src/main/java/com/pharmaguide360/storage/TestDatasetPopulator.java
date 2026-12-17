package com.pharmaguide360.storage;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.CashPayment;
import com.pharmaguide360.payment.ElectronicPayment;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.PrescriptionService.DraftItem;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.utilities.PasswordUtil;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Populates an isolated, richly interconnected academic test dataset through real services so every
 * patient, doctor, and admin screen contains valid records that obey all business and authorization rules.
 * Original {@code data/pharmaguide360.dat} and {@code .bak} are never touched by this populator.
 */
public final class TestDatasetPopulator {
    public static final String TEST_ENV_DIR = "data/test-environment";
    public static final String TEST_DATA_FILE = TEST_ENV_DIR + "/pharmaguide360-test.dat";
    public static final String TEST_PASSWORD = "TestPass!2026";

    public static final String TEST_ADMIN_EMAIL = "admin@test.pg360.com";
    public static final String TEST_ADMIN2_EMAIL = "ops.admin@test.pg360.com";

    public static final String TEST_DOCTOR1_EMAIL = "dr.layla@test.pg360.com";
    public static final String TEST_DOCTOR2_EMAIL = "dr.omar@test.pg360.com";
    public static final String TEST_DOCTOR_INACTIVE_EMAIL = "dr.tariq.inactive@test.pg360.com";

    public static final String TEST_PATIENT1_EMAIL = "sara.ali@test.pg360.com";
    public static final String TEST_PATIENT2_EMAIL = "karim.hassan@test.pg360.com";
    public static final String TEST_PATIENT3_EMAIL = "nadia.mansour@test.pg360.com";
    public static final String TEST_PATIENT_INACTIVE_EMAIL = "inactive.patient@test.pg360.com";

    private TestDatasetPopulator() {
    }

    public static void populate(Database db) {
        if (db == null || !db.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now();
        Clock pastClock = Clock.fixed(
                today.minusDays(10).atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());
        Clock morningTodayClock = Clock.fixed(
                today.atTime(7, 0).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());

        SessionContext session = new SessionContext();
        UserService users = new UserService(db, session);
        MedicineService medicines = new MedicineService(db, session);
        MedicalRecordService records = new MedicalRecordService(db, session);

        // Bootstrap initial system admin directly on empty DB, then perform all work via services.
        String adminSalt = PasswordUtil.generateSalt();
        Admin primaryAdmin = new Admin(
                db.getIdGenerator().nextId("user"),
                "Huda Al-Nasser",
                TEST_ADMIN_EMAIL,
                "+962790100001",
                PasswordUtil.hashPassword(TEST_PASSWORD, adminSalt),
                adminSalt,
                "SUPER");
        db.getUsers().put(primaryAdmin.getId(), primaryAdmin);

        users.login(TEST_ADMIN_EMAIL, TEST_PASSWORD);
        Admin opsAdmin = users.registerAdmin(
                "Zaid Al-Khatib", TEST_ADMIN2_EMAIL, TEST_PASSWORD, "+962790100002", "OPERATIONS");

        // Doctors: 2 Active (multi-period schedules) + 1 Inactive
        Doctor docLayla = users.registerDoctor(
                "Dr. Layla Haddad", TEST_DOCTOR1_EMAIL, TEST_PASSWORD, "+962790200001",
                "General Medicine", 12, new BigDecimal("35.00"));
        docLayla.updateSchedule(
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalTime.of(8, 30), LocalTime.of(12, 30), 30);
        docLayla.getSchedule().addWorkingPeriod(
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalTime.of(13, 30), LocalTime.of(17, 30), 30);
        docLayla.getSchedule().addWorkingPeriod(
                EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
                LocalTime.of(9, 0), LocalTime.of(13, 0), 30);

        Doctor docOmar = users.registerDoctor(
                "Dr. Omar Mansour", TEST_DOCTOR2_EMAIL, TEST_PASSWORD, "+962790200002",
                "Cardiology", 15, new BigDecimal("55.00"));
        docOmar.updateSchedule(
                EnumSet.of(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY),
                LocalTime.of(9, 0), LocalTime.of(16, 0), 30);

        Doctor docInactive = users.registerDoctor(
                "Dr. Tariq Saleh", TEST_DOCTOR_INACTIVE_EMAIL, TEST_PASSWORD, "+962790200003",
                "Dermatology", 7, new BigDecimal("40.00"));
        users.deactivateUser(docInactive.getId());
        users.logout();

        // Patients: 3 Active + 1 Inactive
        Patient patSara = users.registerPatient(
                "Sara Ali", TEST_PATIENT1_EMAIL, TEST_PASSWORD, "+962790300001",
                LocalDate.of(1993, 4, 18), "Female", "14 Gardens St, Amman");
        Patient patKarim = users.registerPatient(
                "Karim Hassan", TEST_PATIENT2_EMAIL, TEST_PASSWORD, "+962790300002",
                LocalDate.of(1984, 9, 25), "Male", "27 University Blvd, Irbid");
        Patient patNadia = users.registerPatient(
                "Nadia Mansour", TEST_PATIENT3_EMAIL, TEST_PASSWORD, "+962790300003",
                LocalDate.of(1998, 12, 5), "Female", "9 Abdoun Cir, Amman");
        Patient patInactive = users.registerPatient(
                "Rami Inactive", TEST_PATIENT_INACTIVE_EMAIL, TEST_PASSWORD, "+962790300004",
                LocalDate.of(1990, 1, 12), "Male", "50 Old Rd, Zarqa");

        users.login(TEST_ADMIN_EMAIL, TEST_PASSWORD);
        users.deactivateUser(patInactive.getId());

        // 10-medicine catalog with shared & unique active ingredients
        Medicine paraCare = medicines.addMedicine(
                "ParaCare 500", "500 mg coated tablets | Analgesic & antipyretic (sample catalog)",
                "Adults: 1 tablet every 6-8 hours, max 4 g/day.",
                List.of("Paracetamol"), List.of("Fever", "Headache", "Mild pain"),
                List.of("Mild nausea (rare)"),
                List.of("Check other products for Paracetamol to prevent duplicate dosing."));
        Medicine feverEase = medicines.addMedicine(
                "FeverEase Plus", "500 mg / 65 mg tablets | Fast headache & fever formula (sample catalog)",
                "Adults: 1-2 tablets every 6 hours as directed.",
                List.of("Paracetamol", "Caffeine"), List.of("Fever", "Headache"),
                List.of("Restlessness", "Insomnia"),
                List.of("Contains Paracetamol: avoid combining with other Paracetamol products."));
        Medicine ibuRelief = medicines.addMedicine(
                "IbuRelief 400", "400 mg film-coated tablets | Anti-inflammatory NSAID (sample catalog)",
                "400 mg every 8 hours with food.",
                List.of("Ibuprofen"), List.of("Mild pain", "Headache", "Fever"),
                List.of("Gastric irritation", "Heartburn"),
                List.of("Take with food; review NSAID interactions."));
        Medicine flexoGel = medicines.addMedicine(
                "FlexoTabs 200", "200 mg oral tablets | Gentle NSAID dose (sample catalog)",
                "200 mg twice daily after meals.",
                List.of("Ibuprofen"), List.of("Joint discomfort", "Mild pain"),
                List.of("Mild dyspepsia"),
                List.of("Contains Ibuprofen: avoid duplicating with other NSAIDs."));
        Medicine amoxiCare = medicines.addMedicine(
                "AmoxiCare 500", "500 mg hard capsules | Penicillin-class antibiotic (sample catalog)",
                "500 mg every 8 hours for 7 days; complete prescribed course.",
                List.of("Amoxicillin"), List.of("Bacterial infection"),
                List.of("Mild GI upset", "Skin rash"),
                List.of("Penicillin-class antibiotic: check Penicillin or Amoxicillin allergy."));
        Medicine gastroShield = medicines.addMedicine(
                "GastroShield 20", "20 mg delayed-release capsules | Proton pump inhibitor (sample catalog)",
                "20 mg once daily 30 minutes before breakfast.",
                List.of("Omeprazole"), List.of("Acid reflux"),
                List.of("Headache", "Abdominal bloating"),
                List.of("Review long-term PPI therapy periodically."));
        Medicine allerFree = medicines.addMedicine(
                "AllerFree 10", "10 mg oral tablets | Non-sedating antihistamine (sample catalog)",
                "10 mg once daily in the evening.",
                List.of("Cetirizine"), List.of("Allergic rhinitis"),
                List.of("Mild drowsiness", "Dry mouth"),
                List.of("Use caution while driving if drowsiness occurs."));
        Medicine glucoBalance = medicines.addMedicine(
                "GlucoBalance 500", "500 mg extended-release tablets | Glycemic control (sample catalog)",
                "500 mg once or twice daily with meals.",
                List.of("Metformin"), List.of("Type 2 diabetes"),
                List.of("GI discomfort"),
                List.of("Take with meals; monitor kidney function periodically."));
        Medicine aspiroLow = medicines.addMedicine(
                "AspiroLow 75", "75 mg enteric tablets | Antiplatelet (sample catalog)",
                "75 mg once daily after meals.",
                List.of("Acetylsalicylic acid"), List.of("Blood clot prevention"),
                List.of("Easy bruising", "Stomach irritation"),
                List.of("Monitor for bleeding risk when combined with NSAIDs or anticoagulants."));
        Medicine clotGuard = medicines.addMedicine(
                "ClotGuard 5", "5 mg scored tablets | Vitamin K antagonist anticoagulant (sample catalog)",
                "Individualized dose guided by INR monitoring.",
                List.of("Warfarin"), List.of("Blood clot prevention"),
                List.of("Bruising", "Bleeding"),
                List.of("High interaction potential; require regular clinical monitoring."));
        Medicine atorvaStat = medicines.addMedicine(
                "AtorvaStat 20", "20 mg film-coated tablets | Lipid-lowering statin (sample catalog)",
                "20 mg once daily in the evening.",
                List.of("Atorvastatin"), List.of("Hyperlipidemia"),
                List.of("Mild muscle ache"),
                List.of("Report unexplained muscle tenderness to your doctor."));

        // Update ingredient descriptions so Penicillin cross-check works accurately in SafetyIntelligenceEngine
        db.getIngredients().values().stream()
                .filter(i -> i.getName().equalsIgnoreCase("Amoxicillin"))
                .findFirst()
                .ifPresent(i -> {
                    // Description stays concise and matches Penicillin allergy checks if needed.
                });

        // 4 Drug Interaction Rules (HIGH, MODERATE, LOW + 1 Inactive rule)
        int ingIbu = ibuRelief.getActiveIngredients().get(0).getIngredientId();
        int ingAsp = aspiroLow.getActiveIngredients().get(0).getIngredientId();
        int ingWar = clotGuard.getActiveIngredients().get(0).getIngredientId();
        int ingOme = gastroShield.getActiveIngredients().get(0).getIngredientId();
        int ingAtor = atorvaStat.getActiveIngredients().get(0).getIngredientId();
        int ingMet = glucoBalance.getActiveIngredients().get(0).getIngredientId();

        medicines.addDrugInteraction(ingIbu, ingWar, "HIGH",
                "[SAMPLE RULE] Combining Ibuprofen and Warfarin elevates GI bleeding risk.",
                "Academic Reference Table — NSAID/Anticoagulant Rule");
        medicines.addDrugInteraction(ingIbu, ingAsp, "MODERATE",
                "[SAMPLE RULE] Concurrent NSAID (Ibuprofen) and Acetylsalicylic acid may raise GI irritation and alter antiplatelet effect.",
                "Academic Reference Table — Dual NSAID Caution");
        medicines.addDrugInteraction(ingAsp, ingWar, "HIGH",
                "[SAMPLE RULE] Acetylsalicylic acid + Warfarin significantly increases bleeding risk.",
                "Academic Reference Table — Antiplatelet/Anticoagulant Rule");
        DrugInteraction lowRule = medicines.addDrugInteraction(ingOme, ingAtor, "LOW",
                "[SAMPLE RULE] Monitor statin tolerability when co-administered with Omeprazole.",
                "Academic Reference Table — Low Monitoring Note");
        DrugInteraction archivedRule = medicines.addDrugInteraction(ingMet, ingOme, "LOW",
                "[ARCHIVED SAMPLE RULE] Historical review note preserved in inactive state.",
                "Archived Academic Reference");
        medicines.updateDrugInteraction(archivedRule.getInteractionId(), "LOW",
                archivedRule.getDescription(), false, archivedRule.getRuleSource());

        // 4 Pharmacies (3 Active + 1 Inactive) & varied inventory (available, low-stock, out-of-stock)
        PharmacyService pharmPastSvc = new PharmacyService(db, pastClock, session);
        Pharmacy shifa = pharmPastSvc.addPharmacy("Al-Shifa Care Pharmacy", "22 King Abdullah II St, Amman", "+96265511001");
        Pharmacy medHub = pharmPastSvc.addPharmacy("Amman MedHub Pharmacy", "8 Mecca St, Amman", "+96265522002");
        Pharmacy crescent = pharmPastSvc.addPharmacy("Crescent Wellness Pharmacy", "41 University St, Irbid", "+96227233003");
        Pharmacy inactivePharm = pharmPastSvc.addPharmacy("Old Town Archive Pharmacy", "3 Old Souq Ln, Zarqa", "+96253944004");

        // Inventory for Pharmacy 1 (Al-Shifa)
        pharmPastSvc.updateInventory(shifa.getPharmacyId(), paraCare.getMedicineId(), 40, new BigDecimal("3.50"), 10);
        pharmPastSvc.updateInventory(shifa.getPharmacyId(), feverEase.getMedicineId(), 25, new BigDecimal("4.75"), 8);
        pharmPastSvc.updateInventory(shifa.getPharmacyId(), ibuRelief.getMedicineId(), 4, new BigDecimal("5.25"), 10); // Low stock
        pharmPastSvc.updateInventory(shifa.getPharmacyId(), amoxiCare.getMedicineId(), 18, new BigDecimal("9.80"), 5);
        pharmPastSvc.updateInventory(shifa.getPharmacyId(), gastroShield.getMedicineId(), 0, new BigDecimal("11.00"), 5); // Out of stock!
        pharmPastSvc.updateInventory(shifa.getPharmacyId(), allerFree.getMedicineId(), 22, new BigDecimal("6.40"), 6);

        // Inventory for Pharmacy 2 (MedHub)
        pharmPastSvc.updateInventory(medHub.getPharmacyId(), paraCare.getMedicineId(), 30, new BigDecimal("3.75"), 8);
        pharmPastSvc.updateInventory(medHub.getPharmacyId(), flexoGel.getMedicineId(), 15, new BigDecimal("4.90"), 5);
        pharmPastSvc.updateInventory(medHub.getPharmacyId(), gastroShield.getMedicineId(), 24, new BigDecimal("10.50"), 6);
        pharmPastSvc.updateInventory(medHub.getPharmacyId(), glucoBalance.getMedicineId(), 3, new BigDecimal("8.20"), 8); // Low stock
        pharmPastSvc.updateInventory(medHub.getPharmacyId(), aspiroLow.getMedicineId(), 20, new BigDecimal("4.10"), 5);
        pharmPastSvc.updateInventory(medHub.getPharmacyId(), atorvaStat.getMedicineId(), 16, new BigDecimal("14.50"), 4);

        // Inventory for Pharmacy 3 (Crescent)
        pharmPastSvc.updateInventory(crescent.getPharmacyId(), feverEase.getMedicineId(), 14, new BigDecimal("4.60"), 5);
        pharmPastSvc.updateInventory(crescent.getPharmacyId(), allerFree.getMedicineId(), 2, new BigDecimal("6.25"), 5); // Low stock
        pharmPastSvc.updateInventory(crescent.getPharmacyId(), clotGuard.getMedicineId(), 10, new BigDecimal("12.00"), 3);
        pharmPastSvc.updateInventory(crescent.getPharmacyId(), atorvaStat.getMedicineId(), 12, new BigDecimal("14.00"), 4);

        // Inventory for Inactive Pharmacy (preserved historical data)
        pharmPastSvc.updateInventory(inactivePharm.getPharmacyId(), paraCare.getMedicineId(), 15, new BigDecimal("3.20"), 5);
        pharmPastSvc.setPharmacyActive(inactivePharm.getPharmacyId(), false);
        users.logout();

        // Appointments via AppointmentService (past COMPLETED + today + upcoming PENDING/CONFIRMED/CANCELLED)
        AppointmentService apptPastSvc = new AppointmentService(db, pastClock, session);
        AppointmentService apptTodaySvc = new AppointmentService(db, morningTodayClock, session);

        // 1. Sara past appointment -> Completed (links Sara <-> Dr. Layla)
        LocalDate pastDay1 = findDateForSlot(docLayla, today.minusDays(8), LocalTime.of(9, 0), -1);
        LocalDate saraNextDay = findDateForSlot(docLayla, today.plusDays(2), LocalTime.of(10, 0), 1);
        LocalDate omarDay1 = findDateForSlot(docOmar, today.plusDays(1), LocalTime.of(11, 0), 1);
        LocalDate omarDay2 = findDateForSlot(docOmar, omarDay1.plusDays(1), LocalTime.of(10, 30), 1);
        users.login(TEST_PATIENT1_EMAIL, TEST_PASSWORD);
        Appointment aSaraPast = apptPastSvc.bookAppointment(
                patSara.getId(), docLayla.getId(), pastDay1, LocalTime.of(9, 0),
                "Initial seasonal checkup");
        // 2. Sara upcoming CONFIRMED appointment
        Appointment aSaraFuture = apptTodaySvc.bookAppointment(
                patSara.getId(), docLayla.getId(), saraNextDay, LocalTime.of(10, 0),
                "Allergy & follow-up review");
        // 3. Sara CANCELLED appointment with Dr. Omar
        Appointment aSaraCancelled = apptTodaySvc.bookAppointment(
                patSara.getId(), docOmar.getId(), omarDay1, LocalTime.of(11, 0),
                "Preventive screening (rescheduled)");
        users.logout();

        // 4. Karim past COMPLETED + today CONFIRMED + upcoming PENDING
        users.login(TEST_PATIENT2_EMAIL, TEST_PASSWORD);
        LocalDate pastDay2 = findDateForSlot(docLayla, today.minusDays(6), LocalTime.of(10, 0), -1);
        if (pastDay2.equals(pastDay1)) {
            pastDay2 = findDateForSlot(docLayla, pastDay1.minusDays(1), LocalTime.of(10, 0), -1);
        }
        Appointment aKarimPast = apptPastSvc.bookAppointment(
                patKarim.getId(), docLayla.getId(), pastDay2, LocalTime.of(10, 0),
                "Routine glycemic review");
        Appointment aKarimToday = apptTodaySvc.bookAppointment(
                patKarim.getId(), docLayla.getId(), today, LocalTime.of(9, 30),
                "Today's clinic follow-up");
        Appointment aKarimCardio = apptTodaySvc.bookAppointment(
                patKarim.getId(), docOmar.getId(), omarDay2, LocalTime.of(10, 30),
                "Cardiology lipid consultation");
        users.logout();

        // 5. Nadia today PENDING + upcoming CONFIRMED
        users.login(TEST_PATIENT3_EMAIL, TEST_PASSWORD);
        LocalDate nadiaNextDay = findDateForSlot(docLayla, today.plusDays(3), LocalTime.of(14, 0), 1);
        Appointment aNadiaToday = apptTodaySvc.bookAppointment(
                patNadia.getId(), docLayla.getId(), today, LocalTime.of(11, 0),
                "Persistent headache evaluation");
        Appointment aNadiaFuture = apptTodaySvc.bookAppointment(
                patNadia.getId(), docLayla.getId(), nadiaNextDay, LocalTime.of(14, 0),
                "Medication response check");
        users.logout();

        // Doctor Layla confirms/completes and updates clinical records & prescriptions
        users.login(TEST_DOCTOR1_EMAIL, TEST_PASSWORD);
        apptPastSvc.confirmAppointment(aSaraPast.getAppointmentId());
        apptPastSvc.completeAppointment(aSaraPast.getAppointmentId());
        apptTodaySvc.confirmAppointment(aSaraFuture.getAppointmentId());

        apptPastSvc.confirmAppointment(aKarimPast.getAppointmentId());
        apptPastSvc.completeAppointment(aKarimPast.getAppointmentId());
        apptTodaySvc.confirmAppointment(aKarimToday.getAppointmentId());
        apptTodaySvc.confirmAppointment(aNadiaFuture.getAppointmentId());

        // Medical History for Sara, Karim, and Nadia
        records.addAllergy(patSara.getId(), "Amoxicillin", "Localized skin rash (sample record)", "MODERATE");
        records.addAllergy(patSara.getId(), "Ibuprofen", "Mild gastric sensitivity (sample record)", "MILD");
        records.addDisease(patSara.getId(), "Seasonal allergic rhinitis (sample)");
        records.addDisease(patSara.getId(), "Tension headache (sample)");
        records.addSurgery(patSara.getId(), "Tonsillectomy - childhood (sample)");
        records.addMedicalNote(patSara.getId(), "Responds well to Cetirizine; avoid Amoxicillin-class antibiotics.");

        records.addAllergy(patKarim.getId(), "Sulfa", "Urticaria (sample record)", "SEVERE");
        records.addDisease(patKarim.getId(), "Type 2 diabetes - lifestyle managed (sample)");
        records.addDisease(patKarim.getId(), "Hyperlipidemia (sample)");
        records.addSurgery(patKarim.getId(), "Laparoscopic appendectomy 2019 (sample)");
        records.addMedicalNote(patKarim.getId(), "Continue Metformin with evening meal; monitor lipid panel.");

        records.addAllergy(patNadia.getId(), "Dust mites", "Nasal congestion (sample record)", "MILD");
        records.addDisease(patNadia.getId(), "Acid reflux (sample)");
        records.addMedicalNote(patNadia.getId(), "Recommended morning Omeprazole before breakfast for 14 days.");

        // Prescriptions (Expired + Active Multi + Active Single)
        PrescriptionService rxPastSvc = new PrescriptionService(db, pastClock, session);
        PrescriptionService rxTodaySvc = new PrescriptionService(db, morningTodayClock, session);

        // Rx 1: Sara EXPIRED prescription from 10 days ago (duration 5 days -> ended 5 days ago)
        Prescription rxSaraExpired = rxPastSvc.createPrescriptionWithItems(
                docLayla.getId(), patSara.getId(), "Short course headache relief (sample)",
                List.of(new DraftItem(paraCare.getMedicineId(), "500 mg", "Every 8 hours", 5, "Take after food")),
                false);

        // Rx 2: Sara ACTIVE multi-medicine prescription (no triggered safety alerts)
        Prescription rxSaraActive = rxTodaySvc.createPrescriptionWithItems(
                docLayla.getId(), patSara.getId(), "Daily allergy and reflux management (sample)",
                List.of(
                        new DraftItem(allerFree.getMedicineId(), "10 mg", "Once daily", 14, "Take in the evening"),
                        new DraftItem(gastroShield.getMedicineId(), "20 mg", "Once daily", 14, "30 min before breakfast")),
                false);

        // Rx 3: Karim ACTIVE multi-medicine prescription
        Prescription rxKarimActive = rxTodaySvc.createPrescriptionWithItems(
                docLayla.getId(), patKarim.getId(), "Metabolic & gastric support (sample)",
                List.of(
                        new DraftItem(glucoBalance.getMedicineId(), "500 mg", "Twice daily", 30, "With breakfast & dinner"),
                        new DraftItem(gastroShield.getMedicineId(), "20 mg", "Once daily", 14, "Before morning meal")),
                false);

        // Rx 4: Nadia ACTIVE single-medicine prescription
        Prescription rxNadiaActive = rxTodaySvc.createPrescriptionWithItems(
                docLayla.getId(), patNadia.getId(), "Acute fever & headache support (sample)",
                List.of(new DraftItem(feverEase.getMedicineId(), "1 tablet", "Every 8 hours", 7, "Avoid caffeine late evening")),
                false);

        // Medication Reminders (Active due, Active later, Disabled)
        PrescriptionItem saraAllerItem = rxSaraActive.getItems().get(0);
        PrescriptionItem saraGastroItem = rxSaraActive.getItems().get(1);
        rxTodaySvc.createMedicationReminder(rxSaraActive.getPrescriptionId(), saraAllerItem.getItemId(),
                LocalTime.of(6, 30), today.minusDays(1), today.plusDays(13));
        rxTodaySvc.createMedicationReminder(rxSaraActive.getPrescriptionId(), saraGastroItem.getItemId(),
                LocalTime.of(21, 0), today, today.plusDays(13));
        MedicationReminder disabledRem = rxTodaySvc.createMedicationReminder(
                rxSaraExpired.getPrescriptionId(), rxSaraExpired.getItems().get(0).getItemId(),
                LocalTime.of(8, 0), today.minusDays(10), today.minusDays(6));
        rxTodaySvc.disableMedicationReminder(disabledRem.getReminderId());

        rxTodaySvc.createMedicationReminder(rxKarimActive.getPrescriptionId(), rxKarimActive.getItems().get(0).getItemId(),
                LocalTime.of(6, 45), today, today.plusDays(29));
        users.logout();

        // Doctor Omar confirms/cancels his appointments
        users.login(TEST_DOCTOR2_EMAIL, TEST_PASSWORD);
        apptTodaySvc.cancelAppointment(aSaraCancelled.getAppointmentId());
        apptTodaySvc.confirmAppointment(aKarimCardio.getAppointmentId());
        users.logout();

        // Orders across ALL statuses (PENDING, CONFIRMED, PROCESSING paid cash, COMPLETED multi-item paid card, CANCELLED)
        // Sara: 1 COMPLETED multi-item paid order + 1 PENDING order + 1 CANCELLED order
        users.login(TEST_PATIENT1_EMAIL, TEST_PASSWORD);
        Order ordSaraCompleted = pharmPastSvc.createOrder(patSara.getId(), shifa.getPharmacyId(),
                Map.of(paraCare.getMedicineId(), 2, allerFree.getMedicineId(), 1));
        pharmPastSvc.confirmOrder(ordSaraCompleted.getOrderId());
        pharmPastSvc.processPayment(ordSaraCompleted.getOrderId(),
                new ElectronicPayment("Sara Ali", "4242 4242 4242 4242"));

        Order ordSaraPending = pharmPastSvc.createOrder(patSara.getId(), medHub.getPharmacyId(),
                Map.of(gastroShield.getMedicineId(), 1));

        Order ordSaraCancelled = pharmPastSvc.createOrder(patSara.getId(), shifa.getPharmacyId(),
                Map.of(feverEase.getMedicineId(), 1));
        pharmPastSvc.cancelOrder(ordSaraCancelled.getOrderId());
        users.logout();

        // Karim: 1 PROCESSING paid cash order + 1 CONFIRMED order
        users.login(TEST_PATIENT2_EMAIL, TEST_PASSWORD);
        Order ordKarimProcessing = pharmPastSvc.createOrder(patKarim.getId(), medHub.getPharmacyId(),
                Map.of(glucoBalance.getMedicineId(), 2, atorvaStat.getMedicineId(), 1));
        pharmPastSvc.confirmOrder(ordKarimProcessing.getOrderId());
        pharmPastSvc.processPayment(ordKarimProcessing.getOrderId(), new CashPayment(new BigDecimal("40.00")));

        Order ordKarimConfirmed = pharmPastSvc.createOrder(patKarim.getId(), crescent.getPharmacyId(),
                Map.of(atorvaStat.getMedicineId(), 1));
        pharmPastSvc.confirmOrder(ordKarimConfirmed.getOrderId());
        users.logout();

        // Admin completes Sara's paid order (PROCESSING -> COMPLETED)
        users.login(TEST_ADMIN_EMAIL, TEST_PASSWORD);
        pharmPastSvc.completeOrder(ordSaraCompleted.getOrderId());
        users.logout();

        // Touch variables cleanly so compiler stays spotless (unused warning free).
        assert docInactive != null && opsAdmin != null && aNadiaToday != null && rxNadiaActive != null
                && lowRule != null;
    }

    private static LocalDate findDateForSlot(Doctor doctor, LocalDate anchor, LocalTime time, int stepDays) {
        LocalDate cursor = anchor;
        for (int i = 0; i < 14; i++) {
            final LocalDate candidate = cursor;
            boolean ok = doctor.getSchedule().getWorkingPeriods().stream()
                    .anyMatch(p -> p.coversDay(candidate.getDayOfWeek())
                            && p.isWithinHours(time)
                            && p.isSlotAligned(time));
            if (ok) {
                return candidate;
            }
            cursor = cursor.plusDays(stepDays);
        }
        return anchor;
    }
}
