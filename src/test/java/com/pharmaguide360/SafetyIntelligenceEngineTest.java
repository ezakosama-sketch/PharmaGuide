package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.intelligence.AlertCategory;
import com.pharmaguide360.intelligence.AlertSeverity;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyIntelligenceEngine;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Patient;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SafetyIntelligenceEngineTest {
    private Database db;
    private MedicineService medicines;
    private MedicalRecordService records;
    private PrescriptionService prescriptions;
    private SafetyIntelligenceEngine engine;
    private Patient patient;
    private Medicine para1;
    private Medicine para2;
    private Medicine ibu;
    private Medicine warfarin;
    private Medicine amoxicillin;

    @BeforeEach
    void setUp() {
        db = new Database();
        UserService users = new UserService(db);
        medicines = new MedicineService(db);
        records = new MedicalRecordService(db);
        prescriptions = new PrescriptionService(db);
        engine = new SafetyIntelligenceEngine();

        patient = users.registerPatient("Alex", "alex@test.com", "Secret123", "+10000000001",
                LocalDate.of(1990, 1, 1), "Female", "1 Test St");

        para1 = medicines.addMedicine("ParaCare", "Pain reliever", "500mg",
                List.of("Paracetamol"), List.of("Pain"), List.of(), List.of());
        para2 = medicines.addMedicine("FeverPlus", "Combo pain reliever", "500mg",
                List.of("Paracetamol", "Caffeine"), List.of("Fever"), List.of(), List.of());
        ibu = medicines.addMedicine("IbuRelief", "NSAID pain reliever", "400mg",
                List.of("Ibuprofen"), List.of("Pain"), List.of(), List.of());
        warfarin = medicines.addMedicine("ClotGuard", "Blood thinner", "5mg",
                List.of("Warfarin"), List.of("Clots"), List.of(), List.of());
        amoxicillin = medicines.addMedicine("AmoxiCare", "Antibiotic", "500mg",
                List.of("Amoxicillin"), List.of("Infection"), List.of(), List.of());

        db.getIngredients().values().stream()
                .filter(i -> i.getName().equals("Amoxicillin"))
                .findFirst()
                .ifPresent(i -> {
                    int id = i.getIngredientId();
                    db.getIngredients().put(id, new com.pharmaguide360.medicines.ActiveIngredient(
                            id, "Amoxicillin", "Penicillin-class antibiotic"));
                    amoxicillin = medicines.addMedicine("AmoxiPen", "Antibiotic", "500mg",
                            List.of("Amoxicillin"), List.of("Infection"), List.of(), List.of());
                });

        int ibuId = ibu.getActiveIngredients().get(0).getIngredientId();
        int warfId = warfarin.getActiveIngredients().get(0).getIngredientId();
        medicines.addDrugInteraction(ibuId, warfId, "HIGH", "Increased bleeding risk");
    }

    @Test
    void avoidsUnsafeSubstringFalsePositivesInAllergyMatching() {
        records.addAllergy(patient.getId(), "in", "Mild rash", "MILD");
        records.addAllergy(patient.getId(), "Pen", "Hives", "MODERATE");

        SafetyReport report = engine.evaluate(db, patient.getId(),
                List.of(amoxicillin.getMedicineId(), para1.getMedicineId()));
        assertTrue(report.getAlertsByCategory(AlertCategory.ALLERGY_MATCH).isEmpty(),
                "short or partial fragments must not substring-match 'Penicillin' or 'Paracetamol'");
    }

    @Test
    void matchesExactAndWholeWordDrugClassAllergies() {
        records.addAllergy(patient.getId(), "Penicillin", "Skin rash", "SEVERE");
        SafetyReport report = prescriptions.evaluatePrescriptionSafety(patient.getId(),
                List.of(amoxicillin.getMedicineId()));
        List<SafetyAlert> allergyAlerts = report.getAlertsByCategory(AlertCategory.ALLERGY_MATCH);
        assertEquals(1, allergyAlerts.size());
        assertEquals(AlertSeverity.HIGH, allergyAlerts.get(0).getSeverity());
        assertEquals(List.of(amoxicillin.getMedicineId()), allergyAlerts.get(0).getAffectedMedicineIds());
    }

    @Test
    void detectsDuplicateIngredientsAndInteractionsAcrossMultipleMedicines() {
        records.addAllergy(patient.getId(), "Penicillin", "Rash", "MODERATE");
        SafetyReport report = prescriptions.evaluatePrescriptionSafety(patient.getId(),
                List.of(para1.getMedicineId(), para2.getMedicineId(), ibu.getMedicineId(),
                        warfarin.getMedicineId(), amoxicillin.getMedicineId()));

        assertTrue(report.hasAlerts());
        assertTrue(report.hasHighSeverityAlerts());
        assertEquals(1, report.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT).size());
        assertEquals(1, report.getAlertsByCategory(AlertCategory.DRUG_INTERACTION).size());
        assertEquals(1, report.getAlertsByCategory(AlertCategory.ALLERGY_MATCH).size());
        assertTrue(report.getAlerts().stream().allMatch(a -> !a.getRuleSource().isBlank()),
                "every alert must identify the stored rule that triggered it");
        assertTrue(report.getDisclaimer().contains("NOT medically validated"));

        SafetyReport medicineOnly = medicines.analyzeMedicineSafety(
                List.of(ibu.getMedicineId(), warfarin.getMedicineId()));
        assertEquals(1, medicineOnly.getAlertsByCategory(AlertCategory.DRUG_INTERACTION).size());
        assertFalse(medicineOnly.getAlertsByCategory(AlertCategory.DRUG_INTERACTION).get(0)
                .getAffectedMedicineIds().isEmpty());
    }

    @Test
    void duplicateIngredientRuleCoversSingleAndMultiMedicineScenariosAccurately() {
        // 1. One medicine with one ingredient (even if ID repeated) -> no duplicate alert
        SafetyReport singleOneIng = engine.evaluate(db, null, List.of(para1.getMedicineId()));
        assertTrue(singleOneIng.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT).isEmpty());
        SafetyReport singleRepeated = engine.evaluate(db, null, List.of(para1.getMedicineId(), para1.getMedicineId()));
        assertTrue(singleRepeated.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT).isEmpty());

        // 2. One medicine with multiple different ingredients (Paracetamol + Caffeine) -> no duplicate alert
        SafetyReport singleMultiIng = engine.evaluate(db, null, List.of(para2.getMedicineId()));
        assertTrue(singleMultiIng.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT).isEmpty());

        // 3. Two distinct medicines sharing one ingredient -> 1 duplicate alert
        SafetyReport twoShared = engine.evaluate(db, null, List.of(para1.getMedicineId(), para2.getMedicineId()));
        List<SafetyAlert> dupAlerts = twoShared.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT);
        assertEquals(1, dupAlerts.size());
        assertEquals(AlertSeverity.MODERATE, dupAlerts.get(0).getSeverity());
        assertTrue(dupAlerts.get(0).getRuleSource().contains("Paracetamol"));

        // 4. Two medicines with no shared ingredients -> 0 duplicate alerts
        SafetyReport twoDisjoint = engine.evaluate(db, null, List.of(para1.getMedicineId(), ibu.getMedicineId()));
        assertTrue(twoDisjoint.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT).isEmpty());
    }
}
