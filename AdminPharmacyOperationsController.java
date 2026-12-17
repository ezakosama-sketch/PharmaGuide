package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Coordinates administrator pharmacy, inventory, and order operations strictly through
 * {@link com.pharmaguide360.services.PharmacyService},
 * {@link com.pharmaguide360.services.MedicineService}, and
 * {@link com.pharmaguide360.services.UserService}.
 */
public class AdminPharmacyOperationsController {
    public record PharmacySummary(
            Pharmacy pharmacy,
            int inventoryCount,
            int lowStockCount,
            int orderCount,
            BigDecimal paidRevenue) {
    }

    private final AppContext context;

    public AdminPharmacyOperationsController(AppContext context) {
        this.context = context;
    }

    public Admin requireCurrentAdmin() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Admin admin) || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        return admin;
    }

    public List<PharmacySummary> searchPharmacies(String keyword) {
        requireCurrentAdmin();
        List<Pharmacy> list = context.getPharmacyService().searchPharmacy(keyword);
        List<Order> allOrders = context.getPharmacyService().getAllOrders();
        return list.stream().map(p -> {
            int lowStock = context.getPharmacyService().getLowStockItems(p.getPharmacyId()).size();
            List<Order> pOrders = allOrders.stream()
                    .filter(o -> o.getPharmacyId() == p.getPharmacyId())
                    .toList();
            BigDecimal rev = pOrders.stream()
                    .filter(Order::isPaid)
                    .map(Order::getTotalAmount)
                    .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
            return new PharmacySummary(p, p.getInventory().size(), lowStock, pOrders.size(), rev);
        }).toList();
    }

    public Pharmacy addPharmacy(String name, String address, String phone) {
        requireCurrentAdmin();
        Pharmacy created = context.getPharmacyService().addPharmacy(name, address, phone);
        persist();
        return created;
    }

    public Pharmacy updatePharmacy(int pharmacyId, String name, String address, String phone) {
        requireCurrentAdmin();
        Pharmacy updated = context.getPharmacyService().updatePharmacy(pharmacyId, name, address, phone);
        persist();
        return updated;
    }

    public Pharmacy setPharmacyActive(int pharmacyId, boolean active) {
        requireCurrentAdmin();
        Pharmacy updated = context.getPharmacyService().setPharmacyActive(pharmacyId, active);
        persist();
        return updated;
    }

    public List<Pharmacy> getAllPharmacies() {
        requireCurrentAdmin();
        return context.getPharmacyService().getAllPharmacies();
    }

    public List<Medicine> getAllMedicines() {
        requireCurrentAdmin();
        return context.getMedicineService().getAllMedicines();
    }

    public List<InventoryItem> getInventory(int pharmacyId, String keyword, boolean lowStockOnly) {
        requireCurrentAdmin();
        Pharmacy pharmacy = context.getPharmacyService().getPharmacyById(pharmacyId);
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        return pharmacy.getInventory().stream()
                .filter(i -> !lowStockOnly || i.isLowStock())
                .filter(i -> {
                    if (needle.isEmpty()) {
                        return true;
                    }
                    try {
                        Medicine m = context.getMedicineService().getMedicineDetails(i.getMedicineId());
                        return m.getName().toLowerCase().contains(needle)
                                || m.getActiveIngredients().stream()
                                        .anyMatch(ing -> ing.getName().toLowerCase().contains(needle));
                    } catch (RuntimeException ex) {
                        return String.valueOf(i.getMedicineId()).equals(needle);
                    }
                })
                .toList();
    }

    public InventoryItem saveInventoryLine(int pharmacyId, int medicineId, int quantity,
                                           BigDecimal price, int minimumStock) {
        requireCurrentAdmin();
        InventoryItem item = context.getPharmacyService()
                .updateInventory(pharmacyId, medicineId, quantity, price, minimumStock);
        persist();
        return item;
    }

    public void removeInventoryLine(int pharmacyId, int medicineId) {
        requireCurrentAdmin();
        context.getPharmacyService().removeInventoryItem(pharmacyId, medicineId);
        persist();
    }

    public List<Order> searchOrders(String keyword, OrderStatus statusFilter, LocalDate dateFilter) {
        requireCurrentAdmin();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        return context.getPharmacyService().getAllOrders().stream()
                .filter(o -> statusFilter == null || o.getStatus() == statusFilter)
                .filter(o -> dateFilter == null || o.getOrderDate().toLocalDate().equals(dateFilter))
                .filter(o -> {
                    if (needle.isEmpty()) {
                        return true;
                    }
                    String pat = resolveUserName(o.getPatientId()).toLowerCase();
                    String pharm = resolvePharmacyName(o.getPharmacyId()).toLowerCase();
                    return String.valueOf(o.getOrderId()).equals(needle)
                            || pat.contains(needle)
                            || pharm.contains(needle)
                            || o.getStatus().name().toLowerCase().contains(needle);
                })
                .toList();
    }

    public Order confirmOrder(int orderId) {
        requireCurrentAdmin();
        Order updated = context.getPharmacyService().confirmOrder(orderId);
        persist();
        return updated;
    }

    public Order completeOrder(int orderId) {
        requireCurrentAdmin();
        Order updated = context.getPharmacyService().completeOrder(orderId);
        persist();
        return updated;
    }

    public Order cancelOrder(int orderId) {
        requireCurrentAdmin();
        Order updated = context.getPharmacyService().cancelOrder(orderId);
        persist();
        return updated;
    }

    public String resolveMedicineName(int medicineId) {
        try {
            return context.getMedicineService().getMedicineDetails(medicineId).getName();
        } catch (RuntimeException ex) {
            return "#" + medicineId;
        }
    }

    public String resolveMedicineIngredients(int medicineId) {
        try {
            return context.getMedicineService().getMedicineDetails(medicineId).getActiveIngredients().stream()
                    .map(i -> i.getName())
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
        } catch (RuntimeException ex) {
            return "";
        }
    }

    public String resolveUserName(int userId) {
        try {
            return context.getUserService().findUserById(userId).getName();
        } catch (RuntimeException ex) {
            return "#" + userId;
        }
    }

    public String resolvePharmacyName(int pharmacyId) {
        try {
            return context.getPharmacyService().getPharmacyById(pharmacyId).getName();
        } catch (RuntimeException ex) {
            return "#" + pharmacyId;
        }
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException ex) {
            throw new ValidationException("Saved in memory, but failed to write data file: " + ex.getMessage());
        }
    }
}
