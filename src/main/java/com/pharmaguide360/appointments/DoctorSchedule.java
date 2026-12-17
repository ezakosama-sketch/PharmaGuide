package com.pharmaguide360.appointments;

import com.pharmaguide360.exceptions.ValidationException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Weekly working pattern of a doctor: working days, working periods and slot lengths.
 * Supports one or more non-overlapping {@link WorkingPeriod} blocks while keeping legacy fields
 * synchronized for backward-compatible serialization.
 */
public class DoctorSchedule implements Serializable {
    private static final long serialVersionUID = 1L;

    /** One contiguous daily working window associated with one or more days of the week. */
    public static class WorkingPeriod implements Serializable {
        private static final long serialVersionUID = 1L;

        private final Set<DayOfWeek> workingDays = EnumSet.noneOf(DayOfWeek.class);
        private final LocalTime startTime;
        private final LocalTime endTime;
        private final int slotDurationMinutes;

        public WorkingPeriod(Set<DayOfWeek> days, LocalTime startTime, LocalTime endTime,
                             int slotDurationMinutes) {
            if (days == null || days.isEmpty()) {
                throw new ValidationException("At least one working day is required.");
            }
            validateHours(startTime, endTime, slotDurationMinutes);
            this.workingDays.addAll(days);
            this.startTime = startTime;
            this.endTime = endTime;
            this.slotDurationMinutes = slotDurationMinutes;
        }

        public Set<DayOfWeek> getWorkingDays() {
            return Collections.unmodifiableSet(EnumSet.copyOf(workingDays));
        }

        public LocalTime getStartTime() {
            return startTime;
        }

        public LocalTime getEndTime() {
            return endTime;
        }

        public int getSlotDurationMinutes() {
            return slotDurationMinutes;
        }

        public boolean coversDay(DayOfWeek day) {
            return day != null && workingDays.contains(day);
        }

        public boolean overlaps(WorkingPeriod other) {
            if (other == null) {
                return false;
            }
            boolean sharedDay = workingDays.stream().anyMatch(other.workingDays::contains);
            return sharedDay && startTime.isBefore(other.endTime) && other.startTime.isBefore(endTime);
        }

        public boolean isWithinHours(LocalTime time) {
            if (time == null) {
                return false;
            }
            long offset = Duration.between(startTime, time).toMinutes();
            long total = Duration.between(startTime, endTime).toMinutes();
            return offset >= 0 && offset + slotDurationMinutes <= total;
        }

        public boolean isSlotAligned(LocalTime time) {
            if (time == null || time.getSecond() != 0 || time.getNano() != 0) {
                return false;
            }
            long offset = Duration.between(startTime, time).toMinutes();
            return offset >= 0 && offset % slotDurationMinutes == 0;
        }

        public void collectSlots(Collection<LocalTime> bookedTimes, Set<LocalTime> target) {
            long total = Duration.between(startTime, endTime).toMinutes();
            for (long offset = 0; offset + slotDurationMinutes <= total; offset += slotDurationMinutes) {
                LocalTime slot = startTime.plusMinutes(offset);
                if (bookedTimes == null || !bookedTimes.contains(slot)) {
                    target.add(slot);
                }
            }
        }
    }

    private final Set<DayOfWeek> workingDays = EnumSet.noneOf(DayOfWeek.class);
    private LocalTime startTime;
    private LocalTime endTime;
    private int slotDurationMinutes;
    private List<WorkingPeriod> workingPeriods = new ArrayList<>();

    /** Default schedule: Monday to Friday, 09:00-17:00, 30 minute slots. */
    public DoctorSchedule() {
        this(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalTime.of(9, 0),
                LocalTime.of(17, 0), 30);
    }

    public DoctorSchedule(Set<DayOfWeek> days, LocalTime startTime, LocalTime endTime,
                          int slotDurationMinutes) {
        if (days == null || days.isEmpty()) {
            throw new ValidationException("At least one working day is required.");
        }
        validateHours(startTime, endTime, slotDurationMinutes);
        this.workingPeriods.add(new WorkingPeriod(days, startTime, endTime, slotDurationMinutes));
        syncLegacyFields();
    }

    /** Creates a schedule initialized with an existing list of working periods (used for validation copies). */
    public DoctorSchedule(List<WorkingPeriod> periods) {
        if (periods == null || periods.isEmpty()) {
            throw new ValidationException("At least one working period is required.");
        }
        for (WorkingPeriod period : periods) {
            addWorkingPeriod(period.getWorkingDays(), period.getStartTime(),
                    period.getEndTime(), period.getSlotDurationMinutes());
        }
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        ensurePeriodsInitialized();
    }

    private List<WorkingPeriod> ensurePeriodsInitialized() {
        if (workingPeriods == null) {
            workingPeriods = new ArrayList<>();
        }
        if (workingPeriods.isEmpty() && !workingDays.isEmpty()
                && startTime != null && endTime != null && slotDurationMinutes > 0) {
            workingPeriods.add(new WorkingPeriod(workingDays, startTime, endTime, slotDurationMinutes));
        }
        return workingPeriods;
    }

    private void syncLegacyFields() {
        List<WorkingPeriod> periods = ensurePeriodsInitialized();
        workingDays.clear();
        LocalTime earliest = null;
        LocalTime latest = null;
        int firstSlot = 30;
        for (int i = 0; i < periods.size(); i++) {
            WorkingPeriod p = periods.get(i);
            workingDays.addAll(p.getWorkingDays());
            if (earliest == null || p.getStartTime().isBefore(earliest)) {
                earliest = p.getStartTime();
            }
            if (latest == null || p.getEndTime().isAfter(latest)) {
                latest = p.getEndTime();
            }
            if (i == 0) {
                firstSlot = p.getSlotDurationMinutes();
            }
        }
        this.startTime = earliest != null ? earliest : LocalTime.of(9, 0);
        this.endTime = latest != null ? latest : LocalTime.of(17, 0);
        this.slotDurationMinutes = firstSlot;
    }

    private static void validateHours(LocalTime start, LocalTime end, int slotMinutes) {
        if (start == null || end == null) {
            throw new ValidationException("Start and end time are required.");
        }
        if (!start.isBefore(end)) {
            throw new ValidationException("Start time must be before end time.");
        }
        if (slotMinutes < 5 || slotMinutes > 240) {
            throw new ValidationException("Slot duration must be between 5 and 240 minutes.");
        }
        if (slotMinutes > Duration.between(start, end).toMinutes()) {
            throw new ValidationException("Slot duration is longer than the working period.");
        }
    }

    public boolean isWorkingDay(DayOfWeek day) {
        if (day == null) {
            return false;
        }
        return ensurePeriodsInitialized().stream().anyMatch(p -> p.coversDay(day));
    }

    public boolean isWorkingDay(LocalDate date) {
        return date != null && isWorkingDay(date.getDayOfWeek());
    }

    /** True when a whole slot starting at {@code time} fits inside at least one working period. */
    public boolean isWithinWorkingHours(LocalTime time) {
        return ensurePeriodsInitialized().stream().anyMatch(p -> p.isWithinHours(time));
    }

    /** True when a whole slot starting at {@code time} fits inside a working period for {@code day}. */
    public boolean isWithinWorkingHours(DayOfWeek day, LocalTime time) {
        return day != null && ensurePeriodsInitialized().stream()
                .anyMatch(p -> p.coversDay(day) && p.isWithinHours(time));
    }

    /** True when {@code time} matches the slot grid of at least one working period. */
    public boolean isSlotAligned(LocalTime time) {
        return ensurePeriodsInitialized().stream().anyMatch(p -> p.isSlotAligned(time));
    }

    /** True when {@code time} fits inside and aligns with at least one period covering {@code day}. */
    public boolean isSlotValidForDay(DayOfWeek day, LocalTime time) {
        return day != null && ensurePeriodsInitialized().stream()
                .anyMatch(p -> p.coversDay(day) && p.isWithinHours(time) && p.isSlotAligned(time));
    }

    /** All slot start times of the given day that are not in {@code bookedTimes}. */
    public List<LocalTime> getAvailableSlots(LocalDate date, Collection<LocalTime> bookedTimes) {
        if (!isWorkingDay(date)) {
            return new ArrayList<>();
        }
        DayOfWeek day = date.getDayOfWeek();
        Set<LocalTime> slots = new TreeSet<>();
        for (WorkingPeriod period : ensurePeriodsInitialized()) {
            if (period.coversDay(day)) {
                period.collectSlots(bookedTimes, slots);
            }
        }
        return new ArrayList<>(slots);
    }

    public WorkingPeriod addWorkingPeriod(Set<DayOfWeek> days, LocalTime start, LocalTime end,
                                          int slotMinutes) {
        WorkingPeriod candidate = new WorkingPeriod(days, start, end, slotMinutes);
        List<WorkingPeriod> periods = ensurePeriodsInitialized();
        for (WorkingPeriod existing : periods) {
            if (existing.overlaps(candidate)) {
                throw new ValidationException("Working period overlaps with existing period ("
                        + existing.getStartTime() + "-" + existing.getEndTime() + ").");
            }
        }
        periods.add(candidate);
        periods.sort(Comparator.comparing(WorkingPeriod::getStartTime)
                .thenComparing(WorkingPeriod::getEndTime));
        syncLegacyFields();
        return candidate;
    }

    public WorkingPeriod updateWorkingPeriod(int index, Set<DayOfWeek> days, LocalTime start,
                                             LocalTime end, int slotMinutes) {
        List<WorkingPeriod> periods = ensurePeriodsInitialized();
        if (index < 0 || index >= periods.size()) {
            throw new ValidationException("Working period index out of range: " + index);
        }
        WorkingPeriod candidate = new WorkingPeriod(days, start, end, slotMinutes);
        for (int i = 0; i < periods.size(); i++) {
            if (i != index && periods.get(i).overlaps(candidate)) {
                throw new ValidationException("Working period overlaps with existing period ("
                        + periods.get(i).getStartTime() + "-" + periods.get(i).getEndTime() + ").");
            }
        }
        periods.set(index, candidate);
        periods.sort(Comparator.comparing(WorkingPeriod::getStartTime)
                .thenComparing(WorkingPeriod::getEndTime));
        syncLegacyFields();
        return candidate;
    }

    public void removeWorkingPeriod(int index) {
        List<WorkingPeriod> periods = ensurePeriodsInitialized();
        if (index < 0 || index >= periods.size()) {
            throw new ValidationException("Working period index out of range: " + index);
        }
        if (periods.size() <= 1) {
            throw new ValidationException("A doctor must keep at least one working period.");
        }
        periods.remove(index);
        syncLegacyFields();
    }

    public List<WorkingPeriod> getWorkingPeriods() {
        return Collections.unmodifiableList(new ArrayList<>(ensurePeriodsInitialized()));
    }

    /** Creates an isolated copy of this schedule so candidate changes can be validated safely. */
    public DoctorSchedule copy() {
        return new DoctorSchedule(ensurePeriodsInitialized());
    }

    public void addWorkingDay(DayOfWeek day) {
        if (day == null) {
            throw new ValidationException("Day is required.");
        }
        List<WorkingPeriod> periods = ensurePeriodsInitialized();
        if (periods.stream().anyMatch(p -> p.coversDay(day))) {
            return;
        }
        if (periods.isEmpty()) {
            periods.add(new WorkingPeriod(EnumSet.of(day), LocalTime.of(9, 0), LocalTime.of(17, 0), 30));
        } else {
            WorkingPeriod primary = periods.get(0);
            Set<DayOfWeek> mergedDays = EnumSet.copyOf(primary.getWorkingDays());
            mergedDays.add(day);
            updateWorkingPeriod(0, mergedDays, primary.getStartTime(), primary.getEndTime(),
                    primary.getSlotDurationMinutes());
            return;
        }
        syncLegacyFields();
    }

    public void removeWorkingDay(DayOfWeek day) {
        if (day == null) {
            return;
        }
        ensurePeriodsInitialized();
        if (workingDays.contains(day) && workingDays.size() == 1) {
            throw new ValidationException("A doctor must keep at least one working day.");
        }
        List<WorkingPeriod> updated = new ArrayList<>();
        for (WorkingPeriod period : workingPeriods) {
            if (!period.coversDay(day)) {
                updated.add(period);
                continue;
            }
            Set<DayOfWeek> remaining = EnumSet.copyOf(period.getWorkingDays());
            remaining.remove(day);
            if (!remaining.isEmpty()) {
                updated.add(new WorkingPeriod(remaining, period.getStartTime(), period.getEndTime(),
                        period.getSlotDurationMinutes()));
            }
        }
        if (updated.isEmpty()) {
            throw new ValidationException("A doctor must keep at least one working day.");
        }
        workingPeriods.clear();
        workingPeriods.addAll(updated);
        syncLegacyFields();
    }

    public void updateWorkingHours(LocalTime start, LocalTime end, int slotMinutes) {
        validateHours(start, end, slotMinutes);
        ensurePeriodsInitialized();
        Set<DayOfWeek> days = workingDays.isEmpty()
                ? EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
                : EnumSet.copyOf(workingDays);
        workingPeriods.clear();
        workingPeriods.add(new WorkingPeriod(days, start, end, slotMinutes));
        syncLegacyFields();
    }

    public Set<DayOfWeek> getWorkingDays() {
        ensurePeriodsInitialized();
        return Collections.unmodifiableSet(EnumSet.copyOf(workingDays));
    }

    public LocalTime getStartTime() {
        ensurePeriodsInitialized();
        return startTime;
    }

    public LocalTime getEndTime() {
        ensurePeriodsInitialized();
        return endTime;
    }

    public int getSlotDurationMinutes() {
        ensurePeriodsInitialized();
        return slotDurationMinutes;
    }

    public String describe() {
        List<WorkingPeriod> periods = ensurePeriodsInitialized();
        if (periods.size() <= 1) {
            return getWorkingDays() + " " + getStartTime() + "-" + getEndTime()
                    + ", " + getSlotDurationMinutes() + " min slots";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < periods.size(); i++) {
            WorkingPeriod p = periods.get(i);
            if (i > 0) {
                sb.append("; ");
            }
            sb.append(p.getWorkingDays()).append(" ").append(p.getStartTime())
                    .append("-").append(p.getEndTime())
                    .append(" (").append(p.getSlotDurationMinutes()).append("m)");
        }
        return sb.toString();
    }
}
