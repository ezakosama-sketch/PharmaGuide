package com.pharmaguide360.gui.navigation;

import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.util.EnumSet;
import java.util.Set;

/**
 * Identifiers and role access metadata for all application screens.
 */
public enum ScreenId {
    LOGIN("auth.login.title"),
    REGISTER("auth.register.title"),
    FORGOT_PASSWORD("auth.forgot.title"),
    PATIENT_DASHBOARD("patient.dash.title", UserRole.PATIENT),
    PATIENT_APPOINTMENTS("appt.title", UserRole.PATIENT),
    PATIENT_MEDICINES("med.title", UserRole.PATIENT),
    PATIENT_MEDICAL_HISTORY("history.title", UserRole.PATIENT),
    PATIENT_PRESCRIPTIONS("rx.title", UserRole.PATIENT),
    PATIENT_PHARMACY("pharm.title", UserRole.PATIENT),
    DOCTOR_DASHBOARD("doctor.dash.title", UserRole.DOCTOR),
    DOCTOR_SCHEDULE("doc.sched.title", UserRole.DOCTOR),
    DOCTOR_APPOINTMENTS("doc.appt.title", UserRole.DOCTOR),
    DOCTOR_PATIENTS("doc.patients.title", UserRole.DOCTOR),
    DOCTOR_PRESCRIPTIONS("doc.rx.title", UserRole.DOCTOR),
    ADMIN_DASHBOARD("admin.dash.title", UserRole.ADMIN),
    ADMIN_USERS("adm.users.title", UserRole.ADMIN),
    ADMIN_DOCTORS("adm.doctors.title", UserRole.ADMIN),
    ADMIN_PHARMACIES("adm.pharm.title", UserRole.ADMIN),
    ADMIN_MEDICINES("adm.meds.title", UserRole.ADMIN),
    ADMIN_INVENTORY("adm.inv.title", UserRole.ADMIN),
    ADMIN_ORDERS("adm.orders.title", UserRole.ADMIN),
    ADMIN_RULES("adm.rules.title", UserRole.ADMIN),
    ADMIN_REPORTS("adm.reports.title", UserRole.ADMIN),
    ADMIN_AUDIT("adm.audit.title", UserRole.ADMIN),
    ADMIN_SYSTEM("adm.sys.title", UserRole.ADMIN),
    PROFILE("profile.title", UserRole.PATIENT, UserRole.DOCTOR, UserRole.ADMIN);

    private final String titleKey;
    private final Set<UserRole> allowedRoles;

    ScreenId(String titleKey, UserRole... roles) {
        this.titleKey = titleKey;
        this.allowedRoles = roles.length == 0
                ? EnumSet.noneOf(UserRole.class)
                : EnumSet.of(roles[0], roles);
    }

    public String getTitleKey() {
        return titleKey;
    }

    public boolean isPublic() {
        return allowedRoles.isEmpty();
    }

    public boolean isAllowedFor(User user) {
        if (isPublic()) {
            return true;
        }
        return user != null && user.isActive() && allowedRoles.contains(user.getRole());
    }

    public static ScreenId dashboardForRole(UserRole role) {
        return switch (role) {
            case PATIENT -> PATIENT_DASHBOARD;
            case DOCTOR -> DOCTOR_DASHBOARD;
            case ADMIN -> ADMIN_DASHBOARD;
        };
    }
}
