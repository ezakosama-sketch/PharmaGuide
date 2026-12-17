package com.pharmaguide360.medical;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Medical history of one patient. The allergies are owned by the history (composition).
 */
public class MedicalHistory implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int historyId;
    private final int patientId;
    private final List<String> previousDiseases = new ArrayList<>();
    private final List<String> previousSurgeries = new ArrayList<>();
    private final List<String> medicalNotes = new ArrayList<>();
    private final List<Allergy> allergies = new ArrayList<>();

    public MedicalHistory(int historyId, int patientId) {
        this.historyId = historyId;
        this.patientId = patientId;
    }

    public int getHistoryId() {
        return historyId;
    }

    public int getPatientId() {
        return patientId;
    }

    public void addDisease(String disease) {
        previousDiseases.add(InputValidator.requireNonBlank("Disease", disease));
    }

    public void updateDisease(int index, String newDisease) {
        if (index < 0 || index >= previousDiseases.size()) {
            throw new ValidationException("Disease index out of range: " + index);
        }
        previousDiseases.set(index, InputValidator.requireNonBlank("Disease", newDisease));
    }

    public boolean removeDisease(String disease) {
        return previousDiseases.removeIf(d -> d.equalsIgnoreCase(disease == null ? "" : disease.trim()));
    }

    public void addSurgery(String surgery) {
        previousSurgeries.add(InputValidator.requireNonBlank("Surgery", surgery));
    }

    public void addMedicalNote(String note) {
        medicalNotes.add(InputValidator.requireNonBlank("Medical note", note));
    }

    public void updateMedicalNote(int index, String newNote) {
        if (index < 0 || index >= medicalNotes.size()) {
            throw new ValidationException("Medical note index out of range: " + index);
        }
        medicalNotes.set(index, InputValidator.requireNonBlank("Medical note", newNote));
    }

    public String removeMedicalNote(int index) {
        if (index < 0 || index >= medicalNotes.size()) {
            throw new ValidationException("Medical note index out of range: " + index);
        }
        return medicalNotes.remove(index);
    }

    /** Adds an allergy; the allergy must belong to the same patient as this history. */
    public void addAllergy(Allergy allergy) {
        if (allergy == null) {
            throw new ValidationException("Allergy is required.");
        }
        if (allergy.getPatientId() != patientId) {
            throw new ValidationException("Allergy belongs to patient " + allergy.getPatientId()
                    + ", not to patient " + patientId + ".");
        }
        allergies.add(allergy);
    }

    public Optional<Allergy> findAllergy(int allergyId) {
        return allergies.stream().filter(a -> a.getAllergyId() == allergyId).findFirst();
    }

    public boolean removeAllergy(int allergyId) {
        return allergies.removeIf(a -> a.getAllergyId() == allergyId);
    }

    public List<String> getPreviousDiseases() {
        return Collections.unmodifiableList(previousDiseases);
    }

    public List<String> getPreviousSurgeries() {
        return Collections.unmodifiableList(previousSurgeries);
    }

    public List<String> getMedicalNotes() {
        return Collections.unmodifiableList(medicalNotes);
    }

    public List<Allergy> getAllergies() {
        return Collections.unmodifiableList(allergies);
    }

    public String getMedicalHistory() {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder("Medical history #" + historyId + " (patient " + patientId + ")" + nl);
        sb.append("Previous diseases: ").append(previousDiseases.isEmpty() ? "none" : previousDiseases).append(nl);
        sb.append("Previous surgeries: ").append(previousSurgeries.isEmpty() ? "none" : previousSurgeries).append(nl);
        sb.append("Medical notes: ").append(medicalNotes.isEmpty() ? "none" : medicalNotes).append(nl);
        sb.append("Allergies: ");
        if (allergies.isEmpty()) {
            sb.append("none recorded");
        } else {
            for (Allergy a : allergies) {
                sb.append(nl).append("  - ").append(a.getAllergyDetails());
            }
        }
        return sb.toString();
    }
}
