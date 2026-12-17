package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.util.List;

/**
 * Provides read-only access to the authenticated patient's medical history and allergies
 * via {@link com.pharmaguide360.services.MedicalRecordService}.
 */
public class PatientMedicalHistoryController {
    private final AppContext context;

    public PatientMedicalHistoryController(AppContext context) {
        this.context = context;
    }

    private Patient requirePatient() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Patient patient) || current.getRole() != UserRole.PATIENT || !current.isActive()) {
            throw new UnauthorizedException("Patient role required.");
        }
        return patient;
    }

    public MedicalHistory getMyMedicalHistory() {
        Patient patient = requirePatient();
        return context.getMedicalRecordService().getHistory(patient.getId());
    }

    public List<Allergy> getMyAllergies() {
        Patient patient = requirePatient();
        return context.getMedicalRecordService().getAllergies(patient.getId());
    }
}
