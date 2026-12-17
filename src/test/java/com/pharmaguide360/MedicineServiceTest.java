package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.storage.Database;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MedicineServiceTest {
    private Database db;
    private MedicineService service;
    private Medicine paraA;
    private Medicine paraB;
    private Medicine ibu;
    private Medicine aspirin;

    @BeforeEach
    void setUp() {
        db = new Database();
        service = new MedicineService(db);
        paraA = service.addMedicine("ParaA", "Paracetamol tablets", "500 mg", List.of("Paracetamol"),
                List.of("Fever", "Headache"), List.of("Nausea"), List.of("Do not overdose"));
        paraB = service.addMedicine("ParaB Plus", "Paracetamol and caffeine", "tablet",
                List.of("Paracetamol", "Caffeine"), List.of("Fever"), List.of(), List.of());
        ibu = service.addMedicine("IbuTest", "Ibuprofen", "400 mg", List.of("Ibuprofen"),
                List.of("Pain"), List.of("Stomach upset"), List.of("Take with food"));
        aspirin = service.addMedicine("AspirinTest", "Aspirin", "75 mg", List.of("Acetylsalicylic acid"),
                List.of("Blood clot prevention"), List.of(), List.of());
        int ibuprofenId = firstIngredientId(ibu);
        int aspirinId = firstIngredientId(aspirin);
        service.addDrugInteraction(ibuprofenId, aspirinId, "moderate", "Increased stomach bleeding risk");
    }

    private int firstIngredientId(Medicine m) {
        return m.getActiveIngredients().get(0).getIngredientId();
    }

    @Test
    void searchByNameIsCaseInsensitiveAndAlsoMatchesIngredients() {
        assertEquals(1, service.searchMedicineByName("ibutest").size());
        assertEquals(2, service.searchMedicineByName("PARACETAMOL").size());
        assertEquals(2, service.searchMedicineByName("para").size());
        assertEquals(2, service.searchMedicineByActiveIngredient("paracetamol").size());
        assertEquals(2, service.searchMedicineByActiveIngredient("  PARACETAMOL  ").size());
        assertEquals(1, service.searchMedicineByActiveIngredient("caffeine").size());
        assertTrue(service.searchMedicineByActiveIngredient("para").isEmpty(),
                "partial ingredient fragments must not trigger false matches");
        assertTrue(service.searchMedicineByActiveIngredient("ParaA").isEmpty(),
                "active ingredient search must not match medicine brand name alone");
        assertTrue(service.searchMedicineByName("nothing-like-this").isEmpty());
        assertThrows(ValidationException.class, () -> service.searchMedicineByName("  "));
    }

    @Test
    void searchByDiseaseFindsRelatedMedicines() {
        List<Medicine> fever = service.searchMedicineByDisease("fever");
        assertEquals(2, fever.size());
        assertTrue(fever.contains(paraA) && fever.contains(paraB));
        assertEquals(1, service.searchMedicineByDisease("Pain").size());
        assertTrue(service.searchMedicineByDisease("unknown disease").isEmpty());
        assertTrue(paraA.isRelatedToDisease("headache"));
        assertFalse(ibu.isRelatedToDisease("headache"));
    }

    @Test
    void diseaseKeepsIdsOfRelatedMedicines() {
        assertTrue(db.getDiseases().values().stream().filter(d -> d.getName().equals("Fever")).findFirst()
                .orElseThrow().getRelatedMedicines().containsAll(List.of(paraA.getMedicineId(), paraB.getMedicineId())));
    }

    @Test
    void alternativesShareAtLeastOneIngredientAndExcludeTheMedicineItself() {
        List<Medicine> alternatives = service.findAlternativesByIngredient(paraA.getMedicineId());
        assertEquals(List.of(paraB), alternatives);
        List<ActiveIngredient> shared = service.findSharedIngredients(paraA.getMedicineId(), paraB.getMedicineId());
        assertEquals(1, shared.size());
        assertEquals("Paracetamol", shared.get(0).getName());
        assertTrue(service.findAlternativesByIngredient(ibu.getMedicineId()).isEmpty());
        assertThrows(MedicineNotFoundException.class, () -> service.findAlternativesByIngredient(999));
    }

    @Test
    void duplicateActiveIngredientsAreDetected() {
        Map<ActiveIngredient, List<Medicine>> duplicates =
                service.checkDuplicateIngredients(List.of(paraA.getMedicineId(), paraB.getMedicineId(), ibu.getMedicineId()));
        assertEquals(1, duplicates.size());
        ActiveIngredient shared = duplicates.keySet().iterator().next();
        assertEquals("Paracetamol", shared.getName());
        assertEquals(List.of(paraA, paraB), duplicates.get(shared));
        assertTrue(service.checkDuplicateIngredients(List.of(paraA.getMedicineId(), ibu.getMedicineId())).isEmpty());
        assertEquals(1, service.checkDuplicateIngredients(List.of(paraA.getMedicineId(), paraA.getMedicineId())).size(),
                "the same medicine selected twice is a duplicate too");
    }

    @Test
    void drugInteractionsAreMatchedInAnyOrder() {
        List<DrugInteraction> found = service.checkDrugInteractions(List.of(aspirin.getMedicineId(), ibu.getMedicineId()));
        assertEquals(1, found.size());
        assertEquals("MODERATE", found.get(0).getSeverity());
        assertTrue(found.get(0).checkInteraction(firstIngredientId(aspirin), firstIngredientId(ibu)));
        String text = service.describeInteraction(found.get(0));
        assertTrue(text.contains("Ibuprofen") && text.contains("Acetylsalicylic acid") && text.contains("MODERATE"));
        assertTrue(service.checkDrugInteractions(List.of(paraA.getMedicineId(), ibu.getMedicineId())).isEmpty());
        assertTrue(service.checkDrugInteractions(List.of(ibu.getMedicineId())).isEmpty());
    }

    @Test
    void invalidInteractionDataIsRejected() {
        int id = firstIngredientId(ibu);
        assertThrows(ValidationException.class, () -> service.addDrugInteraction(id, id, "HIGH", "same ingredient"));
        assertThrows(ValidationException.class, () -> service.addDrugInteraction(id, 9999, "HIGH", "missing"));
        assertThrows(ValidationException.class,
                () -> service.addDrugInteraction(id, firstIngredientId(aspirin), "EXTREME", "bad severity"));
        assertThrows(ValidationException.class,
                () -> service.addDrugInteraction(firstIngredientId(aspirin), id, "HIGH", "duplicate pair"));
    }

    @Test
    void medicineDetailsShowSideEffectsAndWarnings() {
        Medicine m = service.getMedicineDetails(paraA.getMedicineId());
        String info = m.getMedicineInfo();
        assertTrue(info.contains("Nausea") && info.contains("Do not overdose"));
        assertEquals(List.of("Nausea"), m.getSideEffects());
        assertEquals(List.of("Do not overdose"), m.getWarnings());
        assertTrue(m.hasIngredient("paracetamol"));
        assertFalse(m.hasIngredient("Ibuprofen"));
        assertThrows(MedicineNotFoundException.class, () -> service.getMedicineDetails(4242));
        assertEquals(4, service.getAllMedicines().size());
    }

    @Test
    void addingDuplicateOrIncompleteMedicineIsRejectedAndIngredientsAreReused() {
        assertThrows(ValidationException.class, () -> service.addMedicine("parab plus", "", "", List.of("X"), null, null, null));
        assertThrows(ValidationException.class, () -> service.addMedicine("NoIngredients", "", "", List.of(), null, null, null));
        int before = service.getAllIngredients().size();
        service.addMedicine("ParaC", "", "", List.of("paracetamol"), null, null, null);
        assertEquals(before, service.getAllIngredients().size(), "existing ingredient is reused");
    }
}
