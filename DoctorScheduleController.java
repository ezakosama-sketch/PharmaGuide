package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * Coordinates doctor schedule management actions through {@link com.pharmaguide360.services.AppointmentService}
 * and persists confirmed changes via {@link AppContext}.
 */
public class DoctorScheduleController {
    private final AppContext context;

    public DoctorScheduleController(AppContext context) {
        this.context = context;
    }

    public Doctor requireCurrentDoctor() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Doctor doctor) || current.getRole() != UserRole.DOCTOR) {
            throw new UnauthorizedException("Doctor role required.");
        }
        return doctor;
    }

    public List<DoctorSchedule.WorkingPeriod> loadWorkingPeriods() {
        Doctor doctor = requireCurrentDoctor();
        return context.getAppointmentService().getDoctorWorkingPeriods(doctor.getId());
    }

    public String getScheduleDescription() {
        return requireCurrentDoctor().getSchedule().describe();
    }

    public DoctorSchedule.WorkingPeriod addWorkingPeriod(Set<DayOfWeek> days, LocalTime start,
                                                         LocalTime end, int slotMinutes) {
        Doctor doctor = requireCurrentDoctor();
        DoctorSchedule.WorkingPeriod added = context.getAppointmentService()
                .addDoctorWorkingPeriod(doctor.getId(), days, start, end, slotMinutes);
        persist();
        return added;
    }

    public DoctorSchedule.WorkingPeriod updateWorkingPeriod(int periodIndex, Set<DayOfWeek> days,
                                                            LocalTime start, LocalTime end,
                                                            int slotMinutes) {
        Doctor doctor = requireCurrentDoctor();
        DoctorSchedule.WorkingPeriod updated = context.getAppointmentService()
                .updateDoctorWorkingPeriod(doctor.getId(), periodIndex, days, start, end, slotMinutes);
        persist();
        return updated;
    }

    public void removeWorkingPeriod(int periodIndex) {
        Doctor doctor = requireCurrentDoctor();
        context.getAppointmentService().removeDoctorWorkingPeriod(doctor.getId(), periodIndex);
        persist();
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException ex) {
            throw new ValidationException("Saved in memory, but failed to write data file: " + ex.getMessage());
        }
    }
}
