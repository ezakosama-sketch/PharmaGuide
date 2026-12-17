package com.pharmaguide360.services;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderItem;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Pure-Java analytics and reporting service computing live statistics exclusively from stored
 * {@link Database} records (administrator role required).
 */
public class AdminAnalyticsService {
    public record PharmacySummaryRow(
            int pharmacyId,
            String pharmacyName,
            boolean active,
            int inventoryLines,
            int lowStockCount,
            int orderCount,
            BigDecimal paidRevenue) {
    }

    public record TopMedicineRow(
            int medicineId,
            String medicineName,
            int totalUnitsOrdered,
            int orderCount) {
    }

    public record AnalyticsSnapshot(
            int totalUsers,
            int activeUsers,
            int inactiveUsers,
            Map<UserRole, Integer> usersByRole,
            int totalAppointments,
            Map<AppointmentStatus, Integer> appointmentsByStatus,
            Map<LocalDate, Integer> appointmentsByDate,
            int totalPrescriptions,
            int totalPrescriptionItems,
            int totalPharmacies,
            int totalMedicines,
            int totalOrders,
            Map<OrderStatus, Integer> ordersByStatus,
            Map<LocalDate, Integer> ordersByDate,
            BigDecimal totalPaidRevenue,
            int paidOrdersCount,
            List<PharmacySummaryRow> pharmacySummaries,
            List<TopMedicineRow> topMedicines) {
    }

    private final Database db;
    private final AuthorizationGuard guard;

    public AdminAnalyticsService(Database db) {
        this.db = db;
        this.guard = AuthorizationGuard.unenforced(db);
    }

    public AdminAnalyticsService(Database db, SessionContext session) {
        this.db = db;
        this.guard = AuthorizationGuard.enforced(db, session);
    }

    public AnalyticsSnapshot computeSnapshot(LocalDate fromDate, LocalDate toDate) {
        guard.requireRole(UserRole.ADMIN);
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ValidationException("From date must not be after To date.");
        }

        Map<UserRole, Integer> usersByRole = new EnumMap<>(UserRole.class);
        for (UserRole role : UserRole.values()) {
            usersByRole.put(role, 0);
        }
        int activeUsers = 0;
        int inactiveUsers = 0;
        for (User u : db.getUsers().values()) {
            usersByRole.merge(u.getRole(), 1, Integer::sum);
            if (u.isActive()) {
                activeUsers++;
            } else {
                inactiveUsers++;
            }
        }

        Map<AppointmentStatus, Integer> apptsByStatus = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            apptsByStatus.put(status, 0);
        }
        Map<LocalDate, Integer> apptsByDate = new TreeMap<>();
        int totalAppointments = 0;
        for (Appointment a : db.getAppointments().values()) {
            if (!withinRange(a.getDate(), fromDate, toDate)) {
                continue;
            }
            totalAppointments++;
            apptsByStatus.merge(a.getStatus(), 1, Integer::sum);
            apptsByDate.merge(a.getDate(), 1, Integer::sum);
        }

        int totalPrescriptions = 0;
        int totalPrescriptionItems = 0;
        for (Prescription p : db.getPrescriptions().values()) {
            if (!withinRange(p.getPrescriptionDate(), fromDate, toDate)) {
                continue;
            }
            totalPrescriptions++;
            totalPrescriptionItems += p.getTotalItems();
        }

        Map<OrderStatus, Integer> ordersByStatus = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            ordersByStatus.put(status, 0);
        }
        Map<LocalDate, Integer> ordersByDate = new TreeMap<>();
        int totalOrders = 0;
        int paidOrders = 0;
        BigDecimal paidRevenue = BigDecimal.ZERO.setScale(2);

        Map<Integer, Integer> orderCountByPharmacy = new LinkedHashMap<>();
        Map<Integer, BigDecimal> revenueByPharmacy = new LinkedHashMap<>();
        Map<Integer, int[]> medStats = new LinkedHashMap<>(); // [0]=units, [1]=orders

        for (Order o : db.getOrders().values()) {
            LocalDate orderDate = o.getOrderDate().toLocalDate();
            if (!withinRange(orderDate, fromDate, toDate)) {
                continue;
            }
            totalOrders++;
            ordersByStatus.merge(o.getStatus(), 1, Integer::sum);
            ordersByDate.merge(orderDate, 1, Integer::sum);
            orderCountByPharmacy.merge(o.getPharmacyId(), 1, Integer::sum);
            if (o.isPaid() && o.getStatus() != OrderStatus.CANCELLED) {
                paidOrders++;
                paidRevenue = paidRevenue.add(o.getTotalAmount());
                revenueByPharmacy.merge(o.getPharmacyId(), o.getTotalAmount(), BigDecimal::add);
            }
            if (o.getStatus() != OrderStatus.CANCELLED) {
                for (OrderItem line : o.getOrderItems()) {
                    int[] arr = medStats.computeIfAbsent(line.getMedicineId(), k -> new int[2]);
                    arr[0] += line.getQuantity();
                    arr[1] += 1;
                }
            }
        }

        List<PharmacySummaryRow> pharmacySummaries = new ArrayList<>();
        for (Pharmacy p : db.getPharmacies().values()) {
            int lowCount = (int) p.getInventory().stream().filter(InventoryItem::isLowStock).count();
            pharmacySummaries.add(new PharmacySummaryRow(
                    p.getPharmacyId(),
                    p.getName(),
                    p.isActive(),
                    p.getInventory().size(),
                    lowCount,
                    orderCountByPharmacy.getOrDefault(p.getPharmacyId(), 0),
                    revenueByPharmacy.getOrDefault(p.getPharmacyId(), BigDecimal.ZERO.setScale(2))
            ));
        }

        List<TopMedicineRow> topMedicines = new ArrayList<>();
        for (Map.Entry<Integer, int[]> entry : medStats.entrySet()) {
            Medicine med = db.getMedicines().get(entry.getKey());
            String name = med != null ? med.getName() : "#" + entry.getKey();
            topMedicines.add(new TopMedicineRow(
                    entry.getKey(), name, entry.getValue()[0], entry.getValue()[1]));
        }
        topMedicines.sort(Comparator.comparingInt(TopMedicineRow::totalUnitsOrdered).reversed()
                .thenComparing(Comparator.comparingInt(TopMedicineRow::orderCount).reversed())
                .thenComparingInt(TopMedicineRow::medicineId));

        return new AnalyticsSnapshot(
                db.getUsers().size(),
                activeUsers,
                inactiveUsers,
                Collections.unmodifiableMap(usersByRole),
                totalAppointments,
                Collections.unmodifiableMap(apptsByStatus),
                Collections.unmodifiableMap(new LinkedHashMap<>(apptsByDate)),
                totalPrescriptions,
                totalPrescriptionItems,
                db.getPharmacies().size(),
                db.getMedicines().size(),
                totalOrders,
                Collections.unmodifiableMap(ordersByStatus),
                Collections.unmodifiableMap(new LinkedHashMap<>(ordersByDate)),
                paidRevenue,
                paidOrders,
                Collections.unmodifiableList(pharmacySummaries),
                Collections.unmodifiableList(topMedicines)
        );
    }

    private boolean withinRange(LocalDate date, LocalDate fromDate, LocalDate toDate) {
        if (date == null) {
            return false;
        }
        if (fromDate != null && date.isBefore(fromDate)) {
            return false;
        }
        return toDate == null || !date.isAfter(toDate);
    }
}
