package com.pharmaguide360.pharmacy;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * A pharmacy and its inventory. The inventory items belong to the pharmacy (composition).
 */
public class Pharmacy implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int pharmacyId;
    private String name;
    private String address;
    private String phone;
    private Boolean active = Boolean.TRUE;
    private final List<InventoryItem> inventory = new ArrayList<>();

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (active == null) {
            active = Boolean.TRUE;
        }
    }

    public Pharmacy(int pharmacyId, String name, String address, String phone) {
        this.pharmacyId = pharmacyId;
        this.name = InputValidator.requireNonBlank("Pharmacy name", name);
        this.address = InputValidator.requireNonBlank("Pharmacy address", address);
        this.phone = InputValidator.requireValidPhone(phone);
    }

    public int getPharmacyId() {
        return pharmacyId;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    public boolean isActive() {
        return active == null || active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void updateDetails(String name, String address, String phone) {
        if (name != null && !name.isBlank()) {
            this.name = InputValidator.requireNonBlank("Pharmacy name", name);
        }
        if (address != null && !address.isBlank()) {
            this.address = InputValidator.requireNonBlank("Pharmacy address", address);
        }
        if (phone != null && !phone.isBlank()) {
            this.phone = InputValidator.requireValidPhone(phone);
        }
    }

    public List<InventoryItem> getInventory() {
        return Collections.unmodifiableList(inventory);
    }

    /** Adds an inventory line; a medicine can have only one line per pharmacy. */
    public void addInventoryItem(InventoryItem item) {
        if (item == null) {
            throw new ValidationException("Inventory item is required.");
        }
        if (searchMedicine(item.getMedicineId()).isPresent()) {
            throw new ValidationException("Medicine " + item.getMedicineId() + " is already stocked here.");
        }
        inventory.add(item);
    }

    public boolean removeInventoryItem(int medicineId) {
        return inventory.removeIf(i -> i.getMedicineId() == medicineId);
    }

    /** Finds the inventory line of a medicine. */
    public Optional<InventoryItem> searchMedicine(int medicineId) {
        return inventory.stream().filter(i -> i.getMedicineId() == medicineId).findFirst();
    }

    public String getPharmacyDetails() {
        return "Pharmacy #" + pharmacyId + ": " + name + " | " + address + " | " + phone
                + " | products: " + inventory.size();
    }
}
