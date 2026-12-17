package com.pharmaguide360.services;

import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.intelligence.AlertCategory;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyIntelligenceEngine;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Prescription management. The doctor decides what to prescribe; this service only stores the
 * prescription and shows recorded allergy warnings. It never makes prescribing decisions.
 */
public class PrescriptionService {
    private final Database db;
    private final Clock clock;
    private final AuthorizationGuard guard;
    private final SafetyIntelligenceEngine intelligenceEngine = new SafetyIntelligenceEngine();

    public PrescriptionService(Database db) {
        this(db, Clock.systemDefaultZone());
    }

    public PrescriptionService(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
        this.guard = AuthorizationGuard.unenforced(db);
    }

    public PrescriptionService(Database db, SessionContext session) {
        this(db, Clock.systemDefaultZone(), session);
    }

    public PrescriptionService(Database db, Clock clock, SessionContext session) {
        this.db = db;
        this.clock = clock;
        this.guard = AuthorizationGuard.enforced(db, session);
    }

    private void requireDoctor(int doctorId) {
        User user = db.getUsers().get(doctorId);
        if (!(user instanceof Doctor) || !user.isActive()) {
            throw new UserNotFoundException("Doctor not found with id: " + doctorId);
        }
    }

    private void requirePatient(int patientId) {
        User user = db.getUsers().get(patientId);
        if (!(user instanceof Patient)) {
            throw new UserNotFoundException("Patient not found with id: " + patientId);
        }
        if (!user.isActive()) {
            throw new ValidationException("Cannot issue a prescription for an inactive patient account (#"
                    + patientId + ").");
        }
    }

    /** Draft line passed to {@link #createPrescriptionWithItems} for atomic validation and saving. */
    public static final class DraftItem {
        private final int medicineId;
        private final String dosage;
        private final String frequency;
        private final int durationDays;
        private final String instructions;

        public DraftItem(int medicineId, String dosage, String frequency,
                         int durationDays, String instructions) {
            this.medicineId = InputValidator.requirePositive("Medicine id", medicineId);
            this.dosage = InputValidator.requireNonBlank("Dosage", dosage);
            this.frequency = InputValidator.requireNonBlank("Frequency", frequency);
            this.durationDays = InputValidator.requirePositive("Duration (days)", durationDays);
            this.instructions = instructions == null ? "" : instructions.trim();
        }

        public int getMedicineId() {
            return medicineId;
        }

        public String getDosage() {
            return dosage;
        }

        public String getFrequency() {
            return frequency;
        }

        public int getDurationDays() {
            return durationDays;
        }

        public String getInstructions() {
            return instructions;
        }
    }

    /** Creates an empty prescription for the patient; add the medicines with addPrescriptionItem. */
    public Prescription createPrescription(int doctorId, int patientId, String notes) {
        guard.requireAuthorizedDoctorForPatient(doctorId, patientId);
        requireDoctor(doctorId);
        requirePatient(patientId);
        Prescription prescription = new Prescription(db.getIdGenerator().nextId("prescription"), patientId,
                doctorId, LocalDate.now(clock), notes);
        db.getPrescriptions().put(prescription.getPrescriptionId(), prescription);
        return prescription;
    }

    /**
     * Validates all draft lines and runs {@link #evaluatePrescriptionSafety(int, List)} before
     * creating the prescription atomically. Non-blocking safety alerts require explicit
     * doctor acknowledgement.
     */
    public Prescription createPrescriptionWithItems(int doctorId, int patientId, String notes,
                                                    List<DraftItem> draftItems,
                                                    boolean warningsAcknowledged) {
        User caller = guard.requireRole(UserRole.DOCTOR);
        if (caller != null && caller.getId() != doctorId) {
            throw new UnauthorizedException("Doctors can only create prescriptions under their own id.");
        }
        guard.requireAuthorizedDoctorForPatient(doctorId, patientId);
        requireDoctor(doctorId);
        requirePatient(patientId);
        if (draftItems == null || draftItems.isEmpty()) {
            throw new ValidationException("At least one prescription medicine item is required.");
        }
        Set<Integer> seenMedicines = new LinkedHashSet<>();
        List<Integer> medicineIds = new ArrayList<>();
        for (DraftItem draft : draftItems) {
            if (draft == null) {
                throw new ValidationException("Prescription item cannot be null.");
            }
            if (!db.getMedicines().containsKey(draft.getMedicineId())) {
                throw new MedicineNotFoundException(draft.getMedicineId());
            }
            if (!seenMedicines.add(draft.getMedicineId())) {
                throw new ValidationException("Medicine " + draft.getMedicineId()
                        + " cannot appear twice in the same prescription.");
            }
            medicineIds.add(draft.getMedicineId());
        }
        SafetyReport report = evaluatePrescriptionSafety(patientId, medicineIds);
        if (report.hasAlerts() && !warningsAcknowledged) {
            throw new ValidationException(
                    "Please review and acknowledge the safety warnings before saving this prescription.");
        }
        Prescription prescription = new Prescription(db.getIdGenerator().nextId("prescription"),
                patientId, doctorId, LocalDate.now(clock), notes);
        for (DraftItem draft : draftItems) {
            PrescriptionItem item = new PrescriptionItem(db.getIdGenerator().nextId("prescriptionItem"),
                    draft.getMedicineId(), draft.getDosage(), draft.getFrequency(),
                    draft.getDurationDays(), draft.getInstructions());
            prescription.addMedicine(item);
        }
        db.getPrescriptions().put(prescription.getPrescriptionId(), prescription);
        return prescription;
    }

    public Prescription getPrescriptionById(int prescriptionId) {
        guard.requireAuthenticated();
        Prescription prescription = db.getPrescriptions().get(prescriptionId);
        if (prescription == null) {
            throw new ValidationException("Prescription not found with id: " + prescriptionId);
        }
        guard.requirePrescriptionAccess(prescription, true);
        return prescription;
    }

    public PrescriptionItem addPrescriptionItem(int prescriptionId, int medicineId, String dosage,
                                                String frequency, int durationDays, String instructions) {
        User caller = guard.requireRole(UserRole.DOCTOR);
        Prescription prescription = getPrescriptionById(prescriptionId);
        if (caller != null && prescription.getDoctorId() != caller.getId()) {
            throw new UnauthorizedException("Doctors can only modify prescriptions they created.");
        }
        if (!db.getMedicines().containsKey(medicineId)) {
            throw new MedicineNotFoundException(medicineId);
        }
        PrescriptionItem item = new PrescriptionItem(db.getIdGenerator().nextId("prescriptionItem"),
                medicineId, dosage, frequency, durationDays, instructions);
        prescription.addMedicine(item);
        return item;
    }

    /** Updates dosage, frequency, duration, and instructions of an existing prescription line. */
    public PrescriptionItem updatePrescriptionItem(int prescriptionId, int itemId, String dosage,
                                                   String frequency, int durationDays, String instructions) {
        User caller = guard.requireRole(UserRole.DOCTOR);
        Prescription prescription = getPrescriptionById(prescriptionId);
        if (caller != null && prescription.getDoctorId() != caller.getId()) {
            throw new UnauthorizedException("Doctors can only modify prescriptions they created.");
        }
        PrescriptionItem item = prescription.findItem(itemId).orElseThrow(() ->
                new ValidationException("Item " + itemId + " is not part of prescription " + prescriptionId + "."));
        item.updateDetails(dosage, frequency, durationDays, instructions);
        return item;
    }

    /** Removes a line and disables the reminders that belonged to it. */
    public void removePrescriptionItem(int prescriptionId, int itemId) {
        User caller = guard.requireRole(UserRole.DOCTOR);
        Prescription prescription = getPrescriptionById(prescriptionId);
        if (caller != null && prescription.getDoctorId() != caller.getId()) {
            throw new UnauthorizedException("Doctors can only modify prescriptions they created.");
        }
        if (!prescription.removeMedicine(itemId)) {
            throw new ValidationException("Item " + itemId + " is not part of prescription " + prescriptionId + ".");
        }
        for (MedicationReminder r : db.getReminders().values()) {
            if (r.getPrescriptionItemId() == itemId) {
                r.disableReminder();
            }
        }
    }

    /** Deletes a prescription that has no items (used when a doctor abandons a new prescription). */
    public void discardEmptyPrescription(int prescriptionId) {
        User caller = guard.requireRole(UserRole.DOCTOR);
        Prescription prescription = getPrescriptionById(prescriptionId);
        if (caller != null && prescription.getDoctorId() != caller.getId()) {
            throw new UnauthorizedException("Doctors can only discard prescriptions they created.");
        }
        if (prescription.getTotalItems() > 0) {
            throw new ValidationException("Only an empty prescription can be discarded.");
        }
        db.getPrescriptions().remove(prescriptionId);
    }

    public List<Prescription> getPatientPrescriptions(int patientId) {
        guard.requirePatientDataAccess(patientId, true);
        List<Prescription> result = new ArrayList<>();
        for (Prescription p : db.getPrescriptions().values()) {
            if (p.getPatientId() == patientId) {
                result.add(p);
            }
        }
        return result;
    }

    public List<Prescription> getDoctorPrescriptions(int doctorId) {
        guard.requireSelfOrRoles(doctorId, UserRole.ADMIN);
        List<Prescription> result = new ArrayList<>();
        for (Prescription p : db.getPrescriptions().values()) {
            if (p.getDoctorId() == doctorId) {
                result.add(p);
            }
        }
        return result;
    }

    /** Creates a daily reminder that runs for the duration of the prescription item. */
    public MedicationReminder createMedicationReminder(int prescriptionId, int itemId, LocalTime time) {
        Prescription prescription = getPrescriptionById(prescriptionId);
        PrescriptionItem item = prescription.findItem(itemId).orElseThrow(() ->
                new ValidationException("Item " + itemId + " is not part of prescription " + prescriptionId + "."));
        LocalDate start = prescription.getPrescriptionDate();
        LocalDate end = start.plusDays(item.getDurationDays() - 1L);
        return createMedicationReminder(prescriptionId, itemId, time, start, end);
    }

    /** Creates a daily reminder with explicit start and end dates for a prescription item. */
    public MedicationReminder createMedicationReminder(int prescriptionId, int itemId, LocalTime time,
                                                       LocalDate startDate, LocalDate endDate) {
        User caller = guard.requireRole(UserRole.PATIENT, UserRole.DOCTOR);
        Prescription prescription = getPrescriptionById(prescriptionId);
        if (caller != null) {
            if (caller.getRole() == UserRole.PATIENT && prescription.getPatientId() != caller.getId()) {
                throw new UnauthorizedException("Patients can only create reminders for their own prescriptions.");
            }
            if (caller.getRole() == UserRole.DOCTOR && prescription.getDoctorId() != caller.getId()) {
                throw new UnauthorizedException("Doctors can only create reminders for their own prescriptions.");
            }
        }
        prescription.findItem(itemId).orElseThrow(() ->
                new ValidationException("Item " + itemId + " is not part of prescription " + prescriptionId + "."));
        if (time == null || startDate == null || endDate == null) {
            throw new ValidationException("Reminder time, start date and end date are required.");
        }
        boolean duplicateTime = db.getReminders().values().stream()
                .anyMatch(r -> r.getPrescriptionItemId() == itemId && r.isActive()
                        && r.getReminderTime().equals(time));
        if (duplicateTime) {
            throw new ValidationException("An active reminder already exists for item " + itemId
                    + " at " + time + ".");
        }
        MedicationReminder reminder = MedicationReminder.createReminder(
                db.getIdGenerator().nextId("reminder"), itemId, time, startDate, endDate);
        db.getReminders().put(reminder.getReminderId(), reminder);
        return reminder;
    }

    private Prescription findOwningPrescriptionForReminder(MedicationReminder reminder) {
        for (Prescription p : db.getPrescriptions().values()) {
            if (p.findItem(reminder.getPrescriptionItemId()).isPresent()) {
                return p;
            }
        }
        return null;
    }

    private MedicationReminder requireAuthorizedReminder(int reminderId) {
        User caller = guard.requireRole(UserRole.PATIENT, UserRole.DOCTOR);
        MedicationReminder reminder = db.getReminders().get(reminderId);
        if (reminder == null) {
            throw new ValidationException("Reminder not found with id: " + reminderId);
        }
        Prescription owner = findOwningPrescriptionForReminder(reminder);
        if (caller != null && owner != null) {
            if (caller.getRole() == UserRole.PATIENT && owner.getPatientId() != caller.getId()) {
                throw new UnauthorizedException("Patients can only manage their own reminders.");
            }
            if (caller.getRole() == UserRole.DOCTOR && owner.getDoctorId() != caller.getId()) {
                throw new UnauthorizedException("Doctors can only manage reminders for their own prescriptions.");
            }
        }
        return reminder;
    }

    public MedicationReminder updateMedicationReminder(int reminderId, LocalTime time,
                                                       LocalDate startDate, LocalDate endDate) {
        MedicationReminder reminder = requireAuthorizedReminder(reminderId);
        if (!reminder.isActive()) {
            throw new ValidationException("Disabled reminders cannot be updated.");
        }
        reminder.updateReminder(time, startDate, endDate);
        return reminder;
    }

    public MedicationReminder disableMedicationReminder(int reminderId) {
        MedicationReminder reminder = requireAuthorizedReminder(reminderId);
        reminder.disableReminder();
        return reminder;
    }

    public void deleteMedicationReminder(int reminderId) {
        requireAuthorizedReminder(reminderId);
        db.getReminders().remove(reminderId);
    }

    /**
     * Derives prescription status from its date and item durations against the service clock:
     * EMPTY (no items), ACTIVE (at least one item still within its duration), or EXPIRED (all ended).
     */
    public String getPrescriptionStatus(Prescription prescription) {
        if (prescription == null) {
            throw new ValidationException("Prescription is required.");
        }
        guard.requirePrescriptionAccess(prescription, true);
        if (prescription.getItems().isEmpty()) {
            return "EMPTY";
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate latestEnd = prescription.getPrescriptionDate();
        for (PrescriptionItem item : prescription.getItems()) {
            LocalDate itemEnd = prescription.getPrescriptionDate().plusDays(item.getDurationDays() - 1L);
            if (itemEnd.isAfter(latestEnd)) {
                latestEnd = itemEnd;
            }
        }
        return today.isAfter(latestEnd) ? "EXPIRED" : "ACTIVE";
    }

    /** Reminders that belong to the items of the patient's prescriptions. */
    public List<MedicationReminder> getPatientReminders(int patientId) {
        guard.requirePatientDataAccess(patientId, true);
        List<MedicationReminder> result = new ArrayList<>();
        for (Prescription p : getPatientPrescriptions(patientId)) {
            for (PrescriptionItem item : p.getItems()) {
                for (MedicationReminder r : db.getReminders().values()) {
                    if (r.getPrescriptionItemId() == item.getItemId()) {
                        result.add(r);
                    }
                }
            }
        }
        return result;
    }

    /** Active (non-disabled) reminders belonging to the patient. */
    public List<MedicationReminder> getActivePatientReminders(int patientId) {
        List<MedicationReminder> result = new ArrayList<>();
        for (MedicationReminder r : getPatientReminders(patientId)) {
            if (r.isActive()) {
                result.add(r);
            }
        }
        return result;
    }

    /** Active reminders for the patient that are due today up to the current clock time. */
    public List<MedicationReminder> getDueReminders(int patientId) {
        return getDueReminders(patientId, LocalDate.now(clock), LocalTime.now(clock));
    }

    /** Active reminders for the patient that fall on {@code date} and at or before {@code upToTime}. */
    public List<MedicationReminder> getDueReminders(int patientId, LocalDate date, LocalTime upToTime) {
        if (date == null || upToTime == null) {
            throw new ValidationException("Date and time are required.");
        }
        List<MedicationReminder> result = new ArrayList<>();
        for (MedicationReminder r : getActivePatientReminders(patientId)) {
            if (!date.isBefore(r.getStartDate()) && !date.isAfter(r.getEndDate())
                    && !r.getReminderTime().isAfter(upToTime)) {
                result.add(r);
            }
        }
        return result;
    }

    /** Evaluates safety alerts for all medicines currently attached to an existing prescription. */
    public SafetyReport evaluatePrescriptionSafety(int prescriptionId) {
        Prescription prescription = getPrescriptionById(prescriptionId);
        List<Integer> medicineIds = new ArrayList<>();
        for (PrescriptionItem item : prescription.getItems()) {
            medicineIds.add(item.getMedicineId());
        }
        return evaluatePrescriptionSafety(prescription.getPatientId(), medicineIds);
    }

    /**
     * Evaluates recorded allergies, duplicate active ingredients, and recorded pairwise drug
     * interactions across the selected medicines for the patient.
     */
    public SafetyReport evaluatePrescriptionSafety(int patientId, List<Integer> medicineIds) {
        guard.requirePatientDataAccess(patientId, true);
        requirePatient(patientId);
        return intelligenceEngine.evaluate(db, patientId, medicineIds);
    }

    /**
     * Compares the patient's recorded allergies with the selected medicines using safe exact and
     * word-bounded matching and returns warning texts for the prescribing doctor.
     */
    public List<String> checkRecordedAllergies(int patientId, List<Integer> medicineIds) {
        SafetyReport report = evaluatePrescriptionSafety(patientId, medicineIds);
        List<String> warnings = new ArrayList<>();
        for (SafetyAlert alert : report.getAlertsByCategory(AlertCategory.ALLERGY_MATCH)) {
            warnings.add(alert.getMessage());
        }
        return warnings;
    }
}
