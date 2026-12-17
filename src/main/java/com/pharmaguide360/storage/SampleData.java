package com.pharmaguide360.storage;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Disease;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.utilities.IDGenerator;
import com.pharmaguide360.utilities.PasswordUtil;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Fills an empty database with demo accounts and SAMPLE EDUCATIONAL medical data.
 * The medicines use invented brand names and contain no real patient information.
 * The information is for demonstration only and is NOT medical advice.
 */
public final class SampleData {
    public static final String ADMIN_EMAIL = "admin@pharmaguide.test";
    public static final String ADMIN_PASSWORD = "Admin@123";
    public static final String DOCTOR_EMAIL = "dr.sara@pharmaguide.test";
    public static final String DOCTOR2_EMAIL = "dr.omar@pharmaguide.test";
    public static final String DOCTOR_PASSWORD = "Doctor@123";
    public static final String PATIENT_EMAIL = "patient1@pharmaguide.test";
    public static final String PATIENT2_EMAIL = "patient2@pharmaguide.test";
    public static final String PATIENT_PASSWORD = "Patient@123";

    private SampleData() {
    }

    public static void populate(Database db) {
        createUsers(db);
        createMedicines(db);
        createPharmacies(db);
        createAppointment(db);
    }

    /** One pending appointment on the next working day, so the doctor menus can be tried at once. */
    private static void createAppointment(Database db) {
        LocalDate date = LocalDate.now().plusDays(1);
        while (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            date = date.plusDays(1);
        }
        int doctorId = db.getUsers().values().stream()
                .filter(u -> u instanceof Doctor).findFirst().map(User::getId).orElseThrow();
        int patientId = db.getUsers().values().stream()
                .filter(u -> u instanceof Patient).findFirst().map(User::getId).orElseThrow();
        Appointment a = new Appointment(db.getIdGenerator().nextId("appointment"), patientId, doctorId, date,
                LocalTime.of(9, 0), "Sample appointment");
        db.getAppointments().put(a.getAppointmentId(), a);
    }

    private static void addUser(Database db, User user) {
        db.getUsers().put(user.getId(), user);
    }

    private static void createUsers(Database db) {
        IDGenerator ids = db.getIdGenerator();
        String salt = PasswordUtil.generateSalt();
        addUser(db, new Admin(ids.nextId("user"), "System Admin", ADMIN_EMAIL, "+10000000001",
                PasswordUtil.hashPassword(ADMIN_PASSWORD, salt), salt, "SUPER"));

        salt = PasswordUtil.generateSalt();
        addUser(db, new Doctor(ids.nextId("user"), "Dr. Sara Demo", DOCTOR_EMAIL, "+10000000002",
                PasswordUtil.hashPassword(DOCTOR_PASSWORD, salt), salt, "General Medicine", 12,
                new BigDecimal("30.00")));
        salt = PasswordUtil.generateSalt();
        addUser(db, new Doctor(ids.nextId("user"), "Dr. Omar Demo", DOCTOR2_EMAIL, "+10000000003",
                PasswordUtil.hashPassword(DOCTOR_PASSWORD, salt), salt, "Dermatology", 8,
                new BigDecimal("45.00")));

        salt = PasswordUtil.generateSalt();
        Patient p1 = new Patient(ids.nextId("user"), "Alex Patient", PATIENT_EMAIL, "+10000000004",
                PasswordUtil.hashPassword(PATIENT_PASSWORD, salt), salt, LocalDate.of(1990, 5, 20),
                "Female", "1 Demo Street, Sample City");
        addUser(db, p1);
        salt = PasswordUtil.generateSalt();
        Patient p2 = new Patient(ids.nextId("user"), "Sam Patient", PATIENT2_EMAIL, "+10000000005",
                PasswordUtil.hashPassword(PATIENT_PASSWORD, salt), salt, LocalDate.of(1985, 11, 3),
                "Male", "2 Demo Street, Sample City");
        addUser(db, p2);

        for (Patient p : new Patient[] {p1, p2}) {
            db.getMedicalHistories().put(p.getId(), new MedicalHistory(ids.nextId("history"), p.getId()));
        }
        MedicalHistory h1 = db.getMedicalHistories().get(p1.getId());
        h1.addDisease("Seasonal allergic rhinitis (sample record)");
        h1.addAllergy(new Allergy(ids.nextId("allergy"), p1.getId(), "Penicillin",
                "Skin rash (sample record)", "MODERATE"));
    }

    private static ActiveIngredient ingredient(Database db, String name, String description) {
        ActiveIngredient i = new ActiveIngredient(db.getIdGenerator().nextId("ingredient"), name, description);
        db.getIngredients().put(i.getIngredientId(), i);
        return i;
    }

    private static Disease disease(Database db, String name, String description) {
        Disease d = new Disease(db.getIdGenerator().nextId("disease"), name, description);
        db.getDiseases().put(d.getDiseaseId(), d);
        return d;
    }

    private static Medicine medicine(Database db, String name, String description, String dosage,
                                     ActiveIngredient[] ingredients, Disease[] diseases,
                                     String[] sideEffects, String[] warnings) {
        Medicine m = new Medicine(db.getIdGenerator().nextId("medicine"), name,
                "[SAMPLE DATA] " + description, "[SAMPLE] " + dosage);
        for (ActiveIngredient i : ingredients) {
            m.addActiveIngredient(i);
        }
        for (Disease d : diseases) {
            m.addRelatedDisease(d);
        }
        for (String s : sideEffects) {
            m.addSideEffect(s);
        }
        for (String w : warnings) {
            m.addWarning(w);
        }
        db.getMedicines().put(m.getMedicineId(), m);
        return m;
    }

    private static void interaction(Database db, ActiveIngredient a, ActiveIngredient b, String severity,
                                    String description) {
        DrugInteraction x = new DrugInteraction(db.getIdGenerator().nextId("interaction"),
                a.getIngredientId(), b.getIngredientId(), severity, "[SAMPLE DATA] " + description);
        db.getInteractions().put(x.getInteractionId(), x);
    }

    private static void createMedicines(Database db) {
        ActiveIngredient paracetamol = ingredient(db, "Paracetamol", "Pain reliever and fever reducer");
        ActiveIngredient ibuprofen = ingredient(db, "Ibuprofen", "Anti-inflammatory pain reliever (NSAID)");
        ActiveIngredient aspirin = ingredient(db, "Acetylsalicylic acid", "Pain reliever and antiplatelet (NSAID)");
        ActiveIngredient amoxicillin = ingredient(db, "Amoxicillin", "Penicillin-class antibiotic");
        ActiveIngredient omeprazole = ingredient(db, "Omeprazole", "Reduces stomach acid production");
        ActiveIngredient cetirizine = ingredient(db, "Cetirizine", "Antihistamine for allergy symptoms");
        ActiveIngredient metformin = ingredient(db, "Metformin", "Lowers blood glucose in type 2 diabetes");
        ActiveIngredient warfarin = ingredient(db, "Warfarin", "Anticoagulant (blood thinner)");
        ActiveIngredient caffeine = ingredient(db, "Caffeine", "Mild stimulant");

        Disease fever = disease(db, "Fever", "Raised body temperature");
        Disease headache = disease(db, "Headache", "Pain in the head");
        Disease pain = disease(db, "Mild to moderate pain", "General pain");
        Disease infection = disease(db, "Bacterial infection", "Infection caused by bacteria");
        Disease reflux = disease(db, "Acid reflux", "Stomach acid flowing back into the esophagus");
        Disease rhinitis = disease(db, "Allergic rhinitis", "Allergic inflammation of the nose");
        Disease diabetes = disease(db, "Type 2 diabetes", "Long-term high blood sugar");
        Disease clots = disease(db, "Blood clot prevention", "Reducing the risk of harmful clots");

        medicine(db, "ParaCare 500", "Paracetamol tablets (invented brand)", "500 mg tablets; follow the leaflet.",
                new ActiveIngredient[] {paracetamol}, new Disease[] {fever, headache, pain},
                new String[] {"Nausea (rare)", "Skin rash (rare)"},
                new String[] {"Do not exceed the maximum daily dose on the leaflet.",
                    "Check other products for paracetamol to avoid duplicates."});
        medicine(db, "FeverEase Plus", "Paracetamol with caffeine (invented brand)", "Tablets; follow the leaflet.",
                new ActiveIngredient[] {paracetamol, caffeine}, new Disease[] {fever, headache},
                new String[] {"Restlessness", "Difficulty sleeping"},
                new String[] {"Contains paracetamol: do not combine with other paracetamol products."});
        medicine(db, "IbuRelief 400", "Ibuprofen tablets (invented brand)", "400 mg tablets; take with food.",
                new ActiveIngredient[] {ibuprofen}, new Disease[] {pain, headache, fever},
                new String[] {"Stomach upset", "Heartburn"},
                new String[] {"May irritate the stomach.", "Ask a pharmacist if you take blood thinners."});
        medicine(db, "AspiroLow 75", "Low-dose acetylsalicylic acid (invented brand)", "75 mg tablets; as directed.",
                new ActiveIngredient[] {aspirin}, new Disease[] {clots},
                new String[] {"Stomach irritation", "Easier bruising"},
                new String[] {"Increases bleeding risk.", "Not for children without medical advice."});
        medicine(db, "AmoxiCare 500", "Amoxicillin capsules (invented brand)", "500 mg capsules; complete the course.",
                new ActiveIngredient[] {amoxicillin}, new Disease[] {infection},
                new String[] {"Diarrhoea", "Nausea", "Rash"},
                new String[] {"Penicillin-class antibiotic: tell your doctor about any penicillin allergy."});
        medicine(db, "GastroShield 20", "Omeprazole capsules (invented brand)", "20 mg capsules; before a meal.",
                new ActiveIngredient[] {omeprazole}, new Disease[] {reflux},
                new String[] {"Headache", "Abdominal pain"},
                new String[] {"Long-term use should be reviewed by a doctor."});
        medicine(db, "AllerFree 10", "Cetirizine tablets (invented brand)", "10 mg tablets; once daily.",
                new ActiveIngredient[] {cetirizine}, new Disease[] {rhinitis},
                new String[] {"Drowsiness", "Dry mouth"},
                new String[] {"May cause drowsiness; be careful when driving."});
        medicine(db, "GlucoBalance 500", "Metformin tablets (invented brand)", "500 mg tablets; with meals.",
                new ActiveIngredient[] {metformin}, new Disease[] {diabetes},
                new String[] {"Nausea", "Diarrhoea"},
                new String[] {"Only to be used under medical supervision."});
        medicine(db, "ClotGuard 5", "Warfarin tablets (invented brand)", "Dose set individually by a doctor.",
                new ActiveIngredient[] {warfarin}, new Disease[] {clots},
                new String[] {"Bleeding", "Bruising"},
                new String[] {"Many medicines interact with warfarin; regular monitoring is needed."});

        interaction(db, ibuprofen, aspirin, "MODERATE",
                "Taking two NSAIDs together may increase the risk of stomach bleeding.");
        interaction(db, warfarin, aspirin, "HIGH",
                "Combined blood-thinning effects may greatly increase bleeding risk.");
        interaction(db, warfarin, ibuprofen, "HIGH",
                "NSAIDs can increase bleeding risk in people taking warfarin.");
    }

    private static void createPharmacies(Database db) {
        IDGenerator ids = db.getIdGenerator();
        Pharmacy central = new Pharmacy(ids.nextId("pharmacy"), "Central Demo Pharmacy",
                "10 Main Street, Sample City", "+10000000101");
        Pharmacy north = new Pharmacy(ids.nextId("pharmacy"), "Northside Demo Pharmacy",
                "55 North Avenue, Sample City", "+10000000102");
        db.getPharmacies().put(central.getPharmacyId(), central);
        db.getPharmacies().put(north.getPharmacyId(), north);

        int[] medicineIds = db.getMedicines().keySet().stream().mapToInt(Integer::intValue).toArray();
        String[] prices = {"3.50", "4.75", "5.20", "2.90", "8.40", "6.10", "4.30", "7.25", "9.80"};
        for (int i = 0; i < medicineIds.length; i++) {
            central.addInventoryItem(new InventoryItem(ids.nextId("inventory"), medicineIds[i],
                    20 + i * 5, new BigDecimal(prices[i]), 10));
            if (i % 2 == 0) {
                north.addInventoryItem(new InventoryItem(ids.nextId("inventory"), medicineIds[i],
                        i == 4 ? 3 : 15, new BigDecimal(prices[i]).add(new BigDecimal("0.50")), 5));
            }
        }
    }
}
