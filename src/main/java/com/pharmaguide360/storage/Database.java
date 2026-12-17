package com.pharmaguide360.storage;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Disease;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.users.User;
import com.pharmaguide360.utilities.IDGenerator;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The whole in-memory data of the application. It is the single root object that is written to
 * disk, so every reference between objects (for example Medicine -> ActiveIngredient) is saved
 * and restored consistently. All services share one Database instance.
 */
public class Database implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Map<Integer, User> users = new LinkedHashMap<>();
    private final Map<Integer, Appointment> appointments = new LinkedHashMap<>();
    private final Map<Integer, Medicine> medicines = new LinkedHashMap<>();
    private final Map<Integer, ActiveIngredient> ingredients = new LinkedHashMap<>();
    private final Map<Integer, Disease> diseases = new LinkedHashMap<>();
    private final Map<Integer, DrugInteraction> interactions = new LinkedHashMap<>();
    private final Map<Integer, Prescription> prescriptions = new LinkedHashMap<>();
    private final Map<Integer, MedicationReminder> reminders = new LinkedHashMap<>();
    /** Medical histories, keyed by patient id. */
    private final Map<Integer, MedicalHistory> medicalHistories = new LinkedHashMap<>();
    private final Map<Integer, Pharmacy> pharmacies = new LinkedHashMap<>();
    private final Map<Integer, Order> orders = new LinkedHashMap<>();
    private List<AuditEntry> auditTrail = new ArrayList<>();
    private final IDGenerator idGenerator = new IDGenerator();

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (auditTrail == null) {
            auditTrail = new ArrayList<>();
        }
    }

    public Map<Integer, User> getUsers() {
        return users;
    }

    public Map<Integer, Appointment> getAppointments() {
        return appointments;
    }

    public Map<Integer, Medicine> getMedicines() {
        return medicines;
    }

    public Map<Integer, ActiveIngredient> getIngredients() {
        return ingredients;
    }

    public Map<Integer, Disease> getDiseases() {
        return diseases;
    }

    public Map<Integer, DrugInteraction> getInteractions() {
        return interactions;
    }

    public Map<Integer, Prescription> getPrescriptions() {
        return prescriptions;
    }

    public Map<Integer, MedicationReminder> getReminders() {
        return reminders;
    }

    public Map<Integer, MedicalHistory> getMedicalHistories() {
        return medicalHistories;
    }

    public Map<Integer, Pharmacy> getPharmacies() {
        return pharmacies;
    }

    public Map<Integer, Order> getOrders() {
        return orders;
    }

    public IDGenerator getIdGenerator() {
        return idGenerator;
    }

    /** Append-only audit log storage; callers receive an unmodifiable snapshot. */
    public void appendAuditEntry(AuditEntry entry) {
        if (entry == null) {
            return;
        }
        if (auditTrail == null) {
            auditTrail = new ArrayList<>();
        }
        auditTrail.add(entry);
    }

    public List<AuditEntry> getAuditTrail() {
        if (auditTrail == null) {
            return List.of();
        }
        return Collections.unmodifiableList(new ArrayList<>(auditTrail));
    }

    /** True when nothing has been stored yet (used to decide whether to create sample data). */
    public boolean isEmpty() {
        return users.isEmpty();
    }

    /** Counts of the stored entities, used by the administrator's statistics screen. */
    public Map<String, Integer> getStatistics() {
        Map<String, Integer> stats = new LinkedHashMap<>();
        stats.put("Users", users.size());
        stats.put("Appointments", appointments.size());
        stats.put("Medicines", medicines.size());
        stats.put("Active ingredients", ingredients.size());
        stats.put("Recorded drug interactions", interactions.size());
        stats.put("Prescriptions", prescriptions.size());
        stats.put("Medication reminders", reminders.size());
        stats.put("Pharmacies", pharmacies.size());
        stats.put("Orders", orders.size());
        return stats;
    }
}
