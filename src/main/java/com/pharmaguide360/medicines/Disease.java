package com.pharmaguide360.medicines;

import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A disease or condition. It stores only the ids of related medicines, which avoids
 * circular object graphs (Medicine -> Disease -> Medicine) during serialization.
 */
public class Disease implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int diseaseId;
    private final String name;
    private final String description;
    private final Set<Integer> relatedMedicineIds = new LinkedHashSet<>();

    public Disease(int diseaseId, String name, String description) {
        this.diseaseId = diseaseId;
        this.name = InputValidator.requireNonBlank("Disease name", name);
        this.description = description == null ? "" : description.trim();
    }

    public int getDiseaseId() {
        return diseaseId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public void addRelatedMedicine(int medicineId) {
        relatedMedicineIds.add(medicineId);
    }

    /** Ids of the medicines linked to this disease. */
    public Set<Integer> getRelatedMedicines() {
        return Collections.unmodifiableSet(relatedMedicineIds);
    }

    public String getDiseaseInfo() {
        return "Disease #" + diseaseId + ": " + name + (description.isEmpty() ? "" : " - " + description);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Disease && ((Disease) o).diseaseId == diseaseId;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(diseaseId);
    }

    @Override
    public String toString() {
        return name;
    }
}
