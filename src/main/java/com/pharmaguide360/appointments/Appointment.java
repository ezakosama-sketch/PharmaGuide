package com.pharmaguide360.appointments;

import com.pharmaguide360.exceptions.ValidationException;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A booking between one patient and one doctor. Status changes follow a strict state machine:
 * PENDING -> CONFIRMED -> COMPLETED, and PENDING/CONFIRMED -> CANCELLED.
 */
public class Appointment implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int appointmentId;
    private final int patientId;
    private final int doctorId;
    private LocalDate date;
    private LocalTime time;
    private AppointmentStatus status;
    private String notes;

    public Appointment(int appointmentId, int patientId, int doctorId, LocalDate date, LocalTime time,
                       String notes) {
        if (date == null || time == null) {
            throw new ValidationException("Appointment date and time are required.");
        }
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.date = date;
        this.time = time;
        this.notes = notes == null ? "" : notes.trim();
        this.status = AppointmentStatus.PENDING;
    }

    public int getAppointmentId() {
        return appointmentId;
    }

    public int getPatientId() {
        return patientId;
    }

    public int getDoctorId() {
        return doctorId;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getTime() {
        return time;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes == null ? "" : notes.trim();
    }

    /** PENDING -> CONFIRMED. */
    public void confirmAppointment() {
        if (status != AppointmentStatus.PENDING) {
            throw new ValidationException("Only a PENDING appointment can be confirmed (current: "
                    + status + ").");
        }
        status = AppointmentStatus.CONFIRMED;
    }

    /** PENDING or CONFIRMED -> CANCELLED. Completed appointments can never be cancelled. */
    public void cancelAppointment() {
        if (status == AppointmentStatus.COMPLETED) {
            throw new ValidationException("A completed appointment cannot be cancelled.");
        }
        if (status == AppointmentStatus.CANCELLED) {
            throw new ValidationException("The appointment is already cancelled.");
        }
        status = AppointmentStatus.CANCELLED;
    }

    /** CONFIRMED -> COMPLETED. */
    public void completeAppointment() {
        if (status != AppointmentStatus.CONFIRMED) {
            throw new ValidationException("Only a CONFIRMED appointment can be completed (current: "
                    + status + ").");
        }
        status = AppointmentStatus.COMPLETED;
    }

    /** Reschedules a PENDING or CONFIRMED appointment to a new date and time. */
    public void reschedule(LocalDate newDate, LocalTime newTime) {
        if (!isActiveBooking()) {
            throw new ValidationException("Only PENDING or CONFIRMED appointments can be rescheduled (current: "
                    + status + ").");
        }
        if (newDate == null || newTime == null) {
            throw new ValidationException("Appointment date and time are required.");
        }
        this.date = newDate;
        this.time = newTime;
    }

    /** True while the appointment still occupies the doctor's slot. */
    public boolean isActiveBooking() {
        return status == AppointmentStatus.PENDING || status == AppointmentStatus.CONFIRMED;
    }

    public String getAppointmentDetails() {
        return "Appointment #" + appointmentId + " | patient " + patientId + " | doctor " + doctorId
                + " | " + date + " " + time + " | " + status
                + (notes.isEmpty() ? "" : " | notes: " + notes);
    }
}
