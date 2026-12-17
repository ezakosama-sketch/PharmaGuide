package com.pharmaguide360.users;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * A doctor account. The working schedule is part of the doctor (composition).
 */
public class Doctor extends User {
    private static final long serialVersionUID = 1L;

    private String specialization;
    private int experienceYears;
    private BigDecimal consultationFee;
    private final DoctorSchedule schedule;

    public Doctor(int id, String name, String email, String phone, String passwordHash,
                  String passwordSalt, String specialization, int experienceYears,
                  BigDecimal consultationFee) {
        super(id, name, email, phone, passwordHash, passwordSalt);
        this.specialization = InputValidator.requireNonBlank("Specialization", specialization);
        if (experienceYears < 0 || experienceYears > 70) {
            throw new ValidationException("Experience years must be between 0 and 70.");
        }
        this.experienceYears = experienceYears;
        this.consultationFee = InputValidator.requireMoney("Consultation fee", consultationFee);
        this.schedule = new DoctorSchedule();
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = InputValidator.requireNonBlank("Specialization", specialization);
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = InputValidator.requireMoney("Consultation fee", consultationFee);
    }

    public DoctorSchedule getSchedule() {
        return schedule;
    }

    /** Replaces the working days and hours of this doctor's schedule. */
    public void updateSchedule(Set<DayOfWeek> days, LocalTime start, LocalTime end, int slotMinutes) {
        if (days == null || days.isEmpty()) {
            throw new ValidationException("At least one working day is required.");
        }
        schedule.updateWorkingHours(start, end, slotMinutes);
        for (DayOfWeek d : DayOfWeek.values()) {
            if (days.contains(d)) {
                schedule.addWorkingDay(d);
            }
        }
        for (DayOfWeek d : DayOfWeek.values()) {
            if (!days.contains(d)) {
                schedule.removeWorkingDay(d);
            }
        }
    }

    @Override
    public String displayInfo() {
        return baseInfo() + System.lineSeparator()
                + "Specialization: " + specialization + System.lineSeparator()
                + "Experience: " + experienceYears + " years" + System.lineSeparator()
                + "Consultation fee: " + consultationFee + System.lineSeparator()
                + "Schedule: " + schedule.describe();
    }

    @Override
    public UserRole getRole() {
        return UserRole.DOCTOR;
    }

    /** Formats the given appointments (already filtered for this doctor). */
    public String viewAppointments(List<Appointment> appointments) {
        if (appointments.isEmpty()) {
            return "You have no appointments.";
        }
        StringBuilder sb = new StringBuilder();
        for (Appointment a : appointments) {
            sb.append(a.getAppointmentDetails()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }
}
