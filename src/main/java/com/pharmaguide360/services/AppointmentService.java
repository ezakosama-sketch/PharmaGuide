package com.pharmaguide360.services;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.exceptions.AppointmentConflictException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Appointment booking and life-cycle management. A {@link Clock} is injected so that the
 * "no bookings in the past" rule can be tested with a fixed time.
 */
public class AppointmentService {
    private final Database db;
    private final Clock clock;
    private final AuthorizationGuard guard;

    public AppointmentService(Database db) {
        this(db, Clock.systemDefaultZone());
    }

    public AppointmentService(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
        this.guard = AuthorizationGuard.unenforced(db);
    }

    public AppointmentService(Database db, SessionContext session) {
        this(db, Clock.systemDefaultZone(), session);
    }

    public AppointmentService(Database db, Clock clock, SessionContext session) {
        this.db = db;
        this.clock = clock;
        this.guard = AuthorizationGuard.enforced(db, session);
    }

    private Patient requirePatient(int patientId) {
        User user = db.getUsers().get(patientId);
        if (!(user instanceof Patient) || !user.isActive()) {
            throw new UserNotFoundException("Patient not found with id: " + patientId);
        }
        return (Patient) user;
    }

    private Doctor requireDoctor(int doctorId) {
        User user = db.getUsers().get(doctorId);
        if (!(user instanceof Doctor) || !user.isActive()) {
            throw new UserNotFoundException("Doctor not found with id: " + doctorId);
        }
        return (Doctor) user;
    }

    public Appointment bookAppointment(int patientId, int doctorId, LocalDate date, LocalTime time,
                                       String notes) {
        User caller = guard.requireRole(UserRole.PATIENT, UserRole.ADMIN);
        if (caller != null && caller.getRole() == UserRole.PATIENT && caller.getId() != patientId) {
            throw new UnauthorizedException("Patients can only book appointments for themselves.");
        }
        requirePatient(patientId);
        Doctor doctor = requireDoctor(doctorId);
        validateSlotAndConflicts(doctor, patientId, date, time, null);
        Appointment appointment = new Appointment(db.getIdGenerator().nextId("appointment"), patientId,
                doctorId, date, time, notes);
        db.getAppointments().put(appointment.getAppointmentId(), appointment);
        return appointment;
    }

    /**
     * Reschedules an existing PENDING or CONFIRMED appointment after checking ownership,
     * doctor availability, and doctor/patient scheduling conflicts.
     */
    public Appointment rescheduleAppointment(int appointmentId, LocalDate newDate, LocalTime newTime) {
        Appointment appointment = getAppointmentById(appointmentId);
        if (!appointment.isActiveBooking()) {
            throw new ValidationException("Only PENDING or CONFIRMED appointments can be rescheduled (current: "
                    + appointment.getStatus() + ").");
        }
        requirePatient(appointment.getPatientId());
        Doctor doctor = requireDoctor(appointment.getDoctorId());
        validateSlotAndConflicts(doctor, appointment.getPatientId(), newDate, newTime, appointmentId);
        appointment.reschedule(newDate, newTime);
        return appointment;
    }

    private void validateSlotAndConflicts(Doctor doctor, int patientId, LocalDate date, LocalTime time,
                                          Integer excludeAppointmentId) {
        if (date == null || time == null) {
            throw new ValidationException("Appointment date and time are required.");
        }
        if (!LocalDateTime.of(date, time).isAfter(LocalDateTime.now(clock))) {
            throw new ValidationException("Appointments cannot be booked in the past.");
        }
        DoctorSchedule schedule = doctor.getSchedule();
        if (!schedule.isWorkingDay(date)) {
            throw new ValidationException("Dr. " + doctor.getName() + " does not work on "
                    + date.getDayOfWeek() + ".");
        }
        List<DoctorSchedule.WorkingPeriod> dayPeriods = schedule.getWorkingPeriods().stream()
                .filter(p -> p.coversDay(date.getDayOfWeek()))
                .toList();
        List<DoctorSchedule.WorkingPeriod> matchingHours = dayPeriods.stream()
                .filter(p -> p.isWithinHours(time))
                .toList();
        if (matchingHours.isEmpty()) {
            throw new ValidationException("Time " + time + " is outside the working hours "
                    + schedule.getStartTime() + "-" + schedule.getEndTime() + ".");
        }
        boolean aligned = matchingHours.stream().anyMatch(p -> p.isSlotAligned(time));
        if (!aligned) {
            int slotMinutes = matchingHours.get(0).getSlotDurationMinutes();
            LocalTime periodStart = matchingHours.get(0).getStartTime();
            throw new ValidationException("Time " + time + " does not match a "
                    + slotMinutes + "-minute slot starting at "
                    + periodStart + ".");
        }
        boolean doctorBusy = db.getAppointments().values().stream().anyMatch(a ->
                (excludeAppointmentId == null || a.getAppointmentId() != excludeAppointmentId)
                        && a.getDoctorId() == doctor.getId() && a.isActiveBooking()
                        && a.getDate().equals(date) && a.getTime().equals(time));
        if (doctorBusy) {
            throw new AppointmentConflictException("The doctor is already booked on " + date + " at " + time + ".");
        }
        boolean patientBusy = db.getAppointments().values().stream().anyMatch(a ->
                (excludeAppointmentId == null || a.getAppointmentId() != excludeAppointmentId)
                        && a.getPatientId() == patientId && a.isActiveBooking()
                        && a.getDate().equals(date) && a.getTime().equals(time));
        if (patientBusy) {
            throw new AppointmentConflictException("The patient already has an appointment on " + date
                    + " at " + time + ".");
        }
    }

    public Appointment getAppointmentById(int appointmentId) {
        guard.requireAuthenticated();
        Appointment appointment = db.getAppointments().get(appointmentId);
        if (appointment == null) {
            throw new ValidationException("Appointment not found with id: " + appointmentId);
        }
        guard.requireAppointmentParticipantOrAdmin(appointment);
        return appointment;
    }

    public Appointment cancelAppointment(int appointmentId) {
        Appointment appointment = getAppointmentById(appointmentId);
        appointment.cancelAppointment();
        return appointment;
    }

    public Appointment confirmAppointment(int appointmentId) {
        User caller = guard.requireRole(UserRole.DOCTOR, UserRole.ADMIN);
        Appointment appointment = getAppointmentById(appointmentId);
        if (caller != null && caller.getRole() == UserRole.DOCTOR && appointment.getDoctorId() != caller.getId()) {
            throw new UnauthorizedException("Doctors can only confirm their own appointments.");
        }
        appointment.confirmAppointment();
        return appointment;
    }

    public Appointment completeAppointment(int appointmentId) {
        User caller = guard.requireRole(UserRole.DOCTOR, UserRole.ADMIN);
        Appointment appointment = getAppointmentById(appointmentId);
        if (caller != null && caller.getRole() == UserRole.DOCTOR && appointment.getDoctorId() != caller.getId()) {
            throw new UnauthorizedException("Doctors can only complete their own appointments.");
        }
        appointment.completeAppointment();
        return appointment;
    }

    /** Free slots of a doctor on a day; slots that are booked or already in the past are removed. */
    public List<LocalTime> getAvailableSlots(int doctorId, LocalDate date) {
        return getAvailableSlotsInternal(doctorId, date, null);
    }

    /** Free slots for rescheduling an existing appointment, excluding that appointment's current slot. */
    public List<LocalTime> getAvailableSlotsForReschedule(int appointmentId, LocalDate date) {
        Appointment appointment = getAppointmentById(appointmentId);
        return getAvailableSlotsInternal(appointment.getDoctorId(), date, appointmentId);
    }

    private List<LocalTime> getAvailableSlotsInternal(int doctorId, LocalDate date,
                                                      Integer excludeAppointmentId) {
        guard.requireAuthenticated();
        Doctor doctor = requireDoctor(doctorId);
        if (date == null) {
            throw new ValidationException("Date is required.");
        }
        Set<LocalTime> booked = new TreeSet<>();
        for (Appointment a : db.getAppointments().values()) {
            if ((excludeAppointmentId == null || a.getAppointmentId() != excludeAppointmentId)
                    && a.getDoctorId() == doctorId && a.getDate().equals(date) && a.isActiveBooking()) {
                booked.add(a.getTime());
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<LocalTime> result = new ArrayList<>();
        for (LocalTime slot : doctor.getSchedule().getAvailableSlots(date, booked)) {
            if (LocalDateTime.of(date, slot).isAfter(now)) {
                result.add(slot);
            }
        }
        return result;
    }

    public List<DoctorSchedule.WorkingPeriod> getDoctorWorkingPeriods(int doctorId) {
        guard.requireSelfOrRoles(doctorId, UserRole.ADMIN);
        return requireDoctor(doctorId).getSchedule().getWorkingPeriods();
    }

    public DoctorSchedule.WorkingPeriod addDoctorWorkingPeriod(int doctorId, Set<DayOfWeek> days,
                                                             LocalTime start, LocalTime end,
                                                             int slotMinutes) {
        requireDoctorScheduleOwner(doctorId);
        Doctor doctor = requireDoctor(doctorId);
        return doctor.getSchedule().addWorkingPeriod(days, start, end, slotMinutes);
    }

    public DoctorSchedule.WorkingPeriod updateDoctorWorkingPeriod(int doctorId, int periodIndex,
                                                                Set<DayOfWeek> days, LocalTime start,
                                                                LocalTime end, int slotMinutes) {
        requireDoctorScheduleOwner(doctorId);
        Doctor doctor = requireDoctor(doctorId);
        DoctorSchedule candidate = doctor.getSchedule().copy();
        candidate.updateWorkingPeriod(periodIndex, days, start, end, slotMinutes);
        ensureUpcomingBookingsSupported(doctorId, candidate);
        return doctor.getSchedule().updateWorkingPeriod(periodIndex, days, start, end, slotMinutes);
    }

    public void removeDoctorWorkingPeriod(int doctorId, int periodIndex) {
        requireDoctorScheduleOwner(doctorId);
        Doctor doctor = requireDoctor(doctorId);
        DoctorSchedule candidate = doctor.getSchedule().copy();
        candidate.removeWorkingPeriod(periodIndex);
        ensureUpcomingBookingsSupported(doctorId, candidate);
        doctor.getSchedule().removeWorkingPeriod(periodIndex);
    }

    /** Returns unique patients who have an appointment history with the given doctor. */
    public List<Patient> getAuthorizedPatientsForDoctor(int doctorId) {
        guard.requireSelfOrRoles(doctorId, UserRole.ADMIN);
        requireDoctor(doctorId);
        Map<Integer, Patient> unique = new LinkedHashMap<>();
        for (Appointment a : db.getAppointments().values()) {
            if (a.getDoctorId() == doctorId) {
                User user = db.getUsers().get(a.getPatientId());
                if (user instanceof Patient) {
                    unique.putIfAbsent(user.getId(), (Patient) user);
                }
            }
        }
        List<Patient> patients = new ArrayList<>(unique.values());
        patients.sort(Comparator.comparing(Patient::getName, String.CASE_INSENSITIVE_ORDER));
        return patients;
    }

    private void requireDoctorScheduleOwner(int doctorId) {
        if (guard.isEnforced()) {
            User caller = guard.requireRole(UserRole.DOCTOR);
            if (caller.getId() != doctorId) {
                throw new UnauthorizedException("Doctors can only modify their own schedule.");
            }
        }
    }

    private void ensureUpcomingBookingsSupported(int doctorId, DoctorSchedule candidate) {
        LocalDateTime now = LocalDateTime.now(clock);
        for (Appointment a : db.getAppointments().values()) {
            if (a.getDoctorId() == doctorId && a.isActiveBooking()
                    && !LocalDateTime.of(a.getDate(), a.getTime()).isBefore(now)) {
                if (!candidate.isWorkingDay(a.getDate())
                        || !candidate.isSlotValidForDay(a.getDate().getDayOfWeek(), a.getTime())) {
                    throw new ValidationException(
                            "Cannot change schedule: active appointment #" + a.getAppointmentId()
                                    + " on " + a.getDate() + " at " + a.getTime()
                                    + " would no longer fit the working hours.");
                }
            }
        }
    }

    public List<Appointment> getPatientAppointments(int patientId) {
        guard.requireSelfOrRoles(patientId, UserRole.ADMIN);
        List<Appointment> result = new ArrayList<>();
        for (Appointment a : db.getAppointments().values()) {
            if (a.getPatientId() == patientId) {
                result.add(a);
            }
        }
        result.sort(Comparator.comparing(Appointment::getDate).thenComparing(Appointment::getTime));
        return result;
    }

    public List<Appointment> getDoctorAppointments(int doctorId) {
        guard.requireSelfOrRoles(doctorId, UserRole.ADMIN);
        List<Appointment> result = new ArrayList<>();
        for (Appointment a : db.getAppointments().values()) {
            if (a.getDoctorId() == doctorId) {
                result.add(a);
            }
        }
        result.sort(Comparator.comparing(Appointment::getDate).thenComparing(Appointment::getTime));
        return result;
    }

    public List<Appointment> getAllAppointments() {
        guard.requireRole(UserRole.ADMIN);
        return new ArrayList<>(db.getAppointments().values());
    }

    /** Active doctors whose name or specialization contains the keyword (blank = all doctors). */
    public List<Doctor> searchDoctors(String keyword) {
        guard.requireAuthenticated();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Doctor> result = new ArrayList<>();
        for (User u : db.getUsers().values()) {
            if (u instanceof Doctor && u.isActive()) {
                Doctor d = (Doctor) u;
                if (needle.isEmpty() || d.getName().toLowerCase().contains(needle)
                        || d.getSpecialization().toLowerCase().contains(needle)) {
                    result.add(d);
                }
            }
        }
        return result;
    }

    /** True when the doctor already has a PENDING or CONFIRMED appointment at that date and time. */
    public boolean checkAppointmentConflict(int doctorId, LocalDate date, LocalTime time) {
        guard.requireAuthenticated();
        return db.getAppointments().values().stream().anyMatch(a ->
                a.getDoctorId() == doctorId && a.isActiveBooking()
                        && a.getDate().equals(date) && a.getTime().equals(time));
    }
}
