package com.pharmaguide360.services;

import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.util.List;
import java.util.Optional;

/**
 * Manages medical histories and allergy records. Every record is stored under the patient it
 * belongs to, so one patient can never see or change another patient's record by mistake.
 */
public class MedicalRecordService {
    private final Database db;
    private final AuthorizationGuard guard;
    private final AuditService audit;

    public MedicalRecordService(Database db) {
        this.db = db;
        this.guard = AuthorizationGuard.unenforced(db);
        this.audit = new AuditService(db);
    }

    public MedicalRecordService(Database db, SessionContext session) {
        this.db = db;
        this.guard = AuthorizationGuard.enforced(db, session);
        this.audit = new AuditService(db, session);
    }

    private void requirePatient(int patientId) {
        if (!(db.getUsers().get(patientId) instanceof Patient)) {
            throw new UserNotFoundException("Patient not found with id: " + patientId);
        }
    }

    private void requireAuthorizedDoctor(int patientId) {
        if (!guard.isEnforced()) {
            return;
        }
        User caller = guard.requireRole(UserRole.DOCTOR);
        guard.requireAuthorizedDoctorForPatient(caller.getId(), patientId);
    }

    private MedicalHistory getOrCreateHistory(int patientId) {
        requirePatient(patientId);
        return db.getMedicalHistories().computeIfAbsent(patientId,
                id -> new MedicalHistory(db.getIdGenerator().nextId("history"), id));
    }

    /** Strictly read-only lookup; never creates or modifies database state. */
    public Optional<MedicalHistory> findHistory(int patientId) {
        guard.requirePatientDataAccess(patientId, true);
        requirePatient(patientId);
        return Optional.ofNullable(db.getMedicalHistories().get(patientId));
    }

    /**
     * Read-only retrieval of the patient's medical history. If no history has been persisted yet,
     * returns an empty transient view without mutating the database.
     */
    public MedicalHistory getHistory(int patientId) {
        return findHistory(patientId).orElseGet(() -> new MedicalHistory(0, patientId));
    }

    public Allergy addAllergy(int patientId, String allergen, String reaction, String severity) {
        requireAuthorizedDoctor(patientId);
        MedicalHistory history = getOrCreateHistory(patientId);
        Allergy allergy = new Allergy(db.getIdGenerator().nextId("allergy"), patientId, allergen,
                reaction, severity);
        history.addAllergy(allergy);
        audit.record("MEDICAL_ALLERGY_ADD", "Allergy", allergy.getAllergyId(),
                "Added allergy record for patient #" + patientId, true);
        return allergy;
    }

    public Allergy updateAllergy(int patientId, int allergyId, String reaction, String severity) {
        requireAuthorizedDoctor(patientId);
        MedicalHistory history = findHistory(patientId).orElseThrow(() ->
                new ValidationException("No medical history found for patient " + patientId + "."));
        Allergy allergy = history.findAllergy(allergyId).orElseThrow(() ->
                new ValidationException("Allergy not found with id: " + allergyId));
        allergy.updateAllergy(reaction, severity);
        audit.record("MEDICAL_ALLERGY_UPDATE", "Allergy", allergyId,
                "Updated allergy record for patient #" + patientId, true);
        return allergy;
    }

    public boolean removeAllergy(int patientId, int allergyId) {
        requireAuthorizedDoctor(patientId);
        MedicalHistory history = findHistory(patientId).orElseThrow(() ->
                new ValidationException("No medical history found for patient " + patientId + "."));
        boolean removed = history.removeAllergy(allergyId);
        if (!removed) {
            throw new ValidationException("Allergy not found with id: " + allergyId);
        }
        audit.record("MEDICAL_ALLERGY_REMOVE", "Allergy", allergyId,
                "Removed allergy record for patient #" + patientId, true);
        return true;
    }

    public List<Allergy> getAllergies(int patientId) {
        return findHistory(patientId).map(MedicalHistory::getAllergies).orElse(List.of());
    }

    public void addDisease(int patientId, String disease) {
        requireAuthorizedDoctor(patientId);
        getOrCreateHistory(patientId).addDisease(disease);
        audit.record("MEDICAL_CONDITION_ADD", "MedicalHistory", patientId,
                "Added diagnosed condition record for patient #" + patientId, true);
    }

    public void updateDisease(int patientId, int diseaseIndex, String newDisease) {
        requireAuthorizedDoctor(patientId);
        MedicalHistory history = findHistory(patientId).orElseThrow(() ->
                new ValidationException("No medical history found for patient " + patientId + "."));
        history.updateDisease(diseaseIndex, newDisease);
        audit.record("MEDICAL_CONDITION_UPDATE", "MedicalHistory", patientId,
                "Updated diagnosed condition entry #" + diseaseIndex + " for patient #" + patientId, true);
    }

    public boolean removeDisease(int patientId, String disease) {
        requireAuthorizedDoctor(patientId);
        InputValidator.requireNonBlank("Disease", disease);
        boolean removed = findHistory(patientId).map(h -> h.removeDisease(disease)).orElse(false);
        if (removed) {
            audit.record("MEDICAL_CONDITION_REMOVE", "MedicalHistory", patientId,
                    "Removed diagnosed condition record for patient #" + patientId, true);
        }
        return removed;
    }

    public void addSurgery(int patientId, String surgery) {
        requireAuthorizedDoctor(patientId);
        getOrCreateHistory(patientId).addSurgery(surgery);
        audit.record("MEDICAL_SURGERY_ADD", "MedicalHistory", patientId,
                "Added surgery record for patient #" + patientId, true);
    }

    public void addMedicalNote(int patientId, String note) {
        requireAuthorizedDoctor(patientId);
        getOrCreateHistory(patientId).addMedicalNote(note);
        audit.record("MEDICAL_NOTE_ADD", "MedicalHistory", patientId,
                "Added clinical note for patient #" + patientId, true);
    }

    public void updateMedicalNote(int patientId, int noteIndex, String newNote) {
        requireAuthorizedDoctor(patientId);
        MedicalHistory history = findHistory(patientId).orElseThrow(() ->
                new ValidationException("No medical history found for patient " + patientId + "."));
        history.updateMedicalNote(noteIndex, newNote);
        audit.record("MEDICAL_NOTE_UPDATE", "MedicalHistory", patientId,
                "Updated clinical note #" + noteIndex + " for patient #" + patientId, true);
    }

    public void removeMedicalNote(int patientId, int noteIndex) {
        requireAuthorizedDoctor(patientId);
        MedicalHistory history = findHistory(patientId).orElseThrow(() ->
                new ValidationException("No medical history found for patient " + patientId + "."));
        history.removeMedicalNote(noteIndex);
        audit.record("MEDICAL_NOTE_REMOVE", "MedicalHistory", patientId,
                "Removed clinical note #" + noteIndex + " for patient #" + patientId, true);
    }
}
