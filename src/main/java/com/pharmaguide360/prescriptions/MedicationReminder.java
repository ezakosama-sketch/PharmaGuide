package com.pharmaguide360.prescriptions;

import com.pharmaguide360.exceptions.ValidationException;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A daily reminder to take one prescription item between a start and an end date.
 */
public class MedicationReminder implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int reminderId;
    private final int prescriptionItemId;
    private LocalTime reminderTime;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean active;

    private MedicationReminder(int reminderId, int prescriptionItemId) {
        this.reminderId = reminderId;
        this.prescriptionItemId = prescriptionItemId;
        this.active = true;
    }

    /** Factory method that validates the arguments and returns an active reminder. */
    public static MedicationReminder createReminder(int reminderId, int prescriptionItemId,
                                                    LocalTime time, LocalDate start, LocalDate end) {
        MedicationReminder reminder = new MedicationReminder(reminderId, prescriptionItemId);
        reminder.updateReminder(time, start, end);
        return reminder;
    }

    public void updateReminder(LocalTime time, LocalDate start, LocalDate end) {
        if (time == null || start == null || end == null) {
            throw new ValidationException("Reminder time, start date and end date are required.");
        }
        if (end.isBefore(start)) {
            throw new ValidationException("Reminder end date must not be before the start date.");
        }
        this.reminderTime = time;
        this.startDate = start;
        this.endDate = end;
    }

    public void disableReminder() {
        this.active = false;
    }

    public int getReminderId() {
        return reminderId;
    }

    public int getPrescriptionItemId() {
        return prescriptionItemId;
    }

    public LocalTime getReminderTime() {
        return reminderTime;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public boolean isActive() {
        return active;
    }

    public String getReminderDetails() {
        return "Reminder #" + reminderId + " | item " + prescriptionItemId + " | daily at " + reminderTime
                + " | " + startDate + " to " + endDate + " | " + (active ? "ACTIVE" : "DISABLED");
    }
}
