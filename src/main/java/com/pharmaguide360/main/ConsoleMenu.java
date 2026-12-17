package com.pharmaguide360.main;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.AppointmentConflictException;
import com.pharmaguide360.exceptions.InsufficientStockException;
import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.CashPayment;
import com.pharmaguide360.payment.ElectronicPayment;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.payment.PaymentStrategy;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.IntConsumer;

/**
 * Interactive console user interface. Three role specific menus (patient, doctor, admin) are shown
 * after login; every action first checks the role of the logged-in user (role-based access control).
 * The menu only talks to the services and never changes the data directly.
 */
public class ConsoleMenu {
    private static final String DISCLAIMER =
            "NOTE: Educational information only. It is not medical advice. Ask a doctor or pharmacist.";

    private final Database db;
    private final UserService users;
    private final AppointmentService appointments;
    private final MedicineService medicines;
    private final PrescriptionService prescriptions;
    private final PharmacyService pharmacies;
    private final MedicalRecordService records;
    private final ConsoleIO io;
    private final Runnable saveAction;

    public ConsoleMenu(Database db, UserService users, AppointmentService appointments,
                       MedicineService medicines, PrescriptionService prescriptions,
                       PharmacyService pharmacies, MedicalRecordService records, ConsoleIO io,
                       Runnable saveAction) {
        this.db = db;
        this.users = users;
        this.appointments = appointments;
        this.medicines = medicines;
        this.prescriptions = prescriptions;
        this.pharmacies = pharmacies;
        this.records = records;
        this.io = io;
        this.saveAction = saveAction;
    }

    /** Runs the main menu until the user chooses Exit (or the input stream ends). */
    public void start() {
        io.println("==========================================");
        io.println("   PharmaGuide 360 - Healthcare & Pharmacy");
        io.println("==========================================");
        try {
            boolean running = true;
            while (running) {
                io.println("\n=== Main Menu ===");
                io.println("1. Register");
                io.println("2. Login");
                io.println("3. Exit");
                int choice = io.readInt("Choose: ");
                switch (choice) {
                    case 1 -> guarded(this::registerPatient);
                    case 2 -> guarded(this::login);
                    case 3 -> running = false;
                    default -> io.println("Invalid option.");
                }
            }
        } catch (NoSuchElementException e) {
            io.println("\nInput ended. Closing the application.");
        }
        users.logout();
        saveAction.run();
        io.println("Data saved. Goodbye!");
    }

    /** Runs an action and reports expected application errors without stopping the program. */
    private void guarded(Runnable action) {
        try {
            action.run();
        } catch (ValidationException | UserNotFoundException | AppointmentConflictException
                 | MedicineNotFoundException | InsufficientStockException | UnauthorizedException e) {
            io.println("Error: " + e.getMessage());
        }
    }

    private void requireRole(UserRole role) {
        User current = users.getCurrentUser();
        if (current == null || current.getRole() != role) {
            throw new ValidationException("Access denied: this operation requires the " + role + " role.");
        }
    }

    private void subMenu(String title, String[] items, IntConsumer handler) {
        while (true) {
            io.println("\n--- " + title + " ---");
            for (int i = 0; i < items.length; i++) {
                io.println((i + 1) + ". " + items[i]);
            }
            io.println("0. Back");
            int choice = io.readInt("Choose: ");
            if (choice == 0) {
                return;
            }
            guarded(() -> handler.accept(choice));
        }
    }

    // ------------------------------------------------------------------ registration and login

    private void registerPatient() {
        io.println("\n--- Patient registration ---");
        String name = io.readRequired("Full name: ");
        String email = io.readRequired("Email: ");
        String password = io.readRequired("Password (min 8 characters, letters and digits): ");
        String phone = io.readRequired("Phone: ");
        LocalDate dob = io.readDate("Date of birth (yyyy-MM-dd): ");
        String gender = io.readRequired("Gender: ");
        String address = io.readRequired("Address: ");
        Patient patient = users.registerPatient(name, email, password, phone, dob, gender, address);
        saveAction.run();
        io.println("Registration successful. Your patient ID is " + patient.getId() + ". You can log in now.");
    }

    private void login() {
        io.println("\n--- Login ---");
        String email = io.readRequired("Email: ");
        String password = io.readRequired("Password: ");
        User user = users.login(email, password);
        io.println("Welcome, " + user.getName() + " (" + user.getRole() + ")");
        switch (user.getRole()) {
            case PATIENT -> patientMenu((Patient) user);
            case DOCTOR -> doctorMenu((Doctor) user);
            case ADMIN -> adminMenu((Admin) user);
            default -> io.println("Unknown role.");
        }
    }

    private void logout() {
        users.logout();
        saveAction.run();
        io.println("You have been logged out.");
    }

    // ------------------------------------------------------------------ patient menu

    private void patientMenu(Patient patient) {
        String[] items = {"View Profile", "Update Profile", "Search Doctors",
            "View Available Appointment Slots", "Book Appointment", "View My Appointments",
            "Cancel Appointment", "Search Medicines", "View Medicine Details", "Check Active Ingredients",
            "View My Prescriptions", "View Medical History", "View Allergies", "Search Pharmacies",
            "Check Medicine Availability", "Create Order", "View My Orders", "Process Payment", "Logout"};
        while (users.getCurrentUser() != null) {
            printMenu("Patient Menu", items);
            int choice = io.readInt("Choose: ");
            if (choice == 19) {
                logout();
                return;
            }
            guarded(() -> patientAction(patient, choice));
        }
    }

    private void printMenu(String title, String[] items) {
        io.println("\n=== " + title + " ===");
        for (int i = 0; i < items.length; i++) {
            io.println((i + 1) + ". " + items[i]);
        }
    }

    private void patientAction(Patient p, int choice) {
        requireRole(UserRole.PATIENT);
        switch (choice) {
            case 1 -> io.println(p.displayInfo());
            case 2 -> updatePatientProfile(p);
            case 3 -> searchDoctors();
            case 4 -> viewAvailableSlots();
            case 5 -> bookAppointment(p);
            case 6 -> io.println(p.viewAppointments(appointments.getPatientAppointments(p.getId())));
            case 7 -> cancelAppointment(p);
            case 8 -> searchMedicines();
            case 9 -> viewMedicineDetails();
            case 10 -> checkActiveIngredients(p);
            case 11 -> viewMyPrescriptions(p);
            case 12 -> io.println(p.viewMedicalHistory(records.getHistory(p.getId())));
            case 13 -> viewAllergies(p);
            case 14 -> searchPharmacies();
            case 15 -> checkAvailability();
            case 16 -> createOrder(p);
            case 17 -> viewMyOrders(p);
            case 18 -> processPayment(p);
            default -> io.println("Invalid option.");
        }
    }

    private void updatePatientProfile(Patient p) {
        io.println("Leave a field empty to keep the current value.");
        String name = io.readLine("New name [" + p.getName() + "]: ");
        String phone = io.readLine("New phone [" + p.getPhone() + "]: ");
        String address = io.readLine("New address [" + p.getAddress() + "]: ");
        users.updatePatientProfile(p.getId(), name, phone, address);
        saveAction.run();
        io.println("Profile updated.");
    }

    private String describeDoctor(Doctor d) {
        return "Doctor #" + d.getId() + " | " + d.getName() + " | " + d.getSpecialization() + " | "
                + d.getExperienceYears() + " years | fee " + d.getConsultationFee()
                + " | " + d.getSchedule().describe();
    }

    private void searchDoctors() {
        String keyword = io.readLine("Doctor name or specialization (empty = all): ");
        List<Doctor> found = appointments.searchDoctors(keyword);
        if (found.isEmpty()) {
            io.println("No doctors found.");
        }
        found.forEach(d -> io.println(describeDoctor(d)));
    }

    private void viewAvailableSlots() {
        int doctorId = io.readInt("Doctor ID: ");
        LocalDate date = io.readDate("Date (yyyy-MM-dd): ");
        List<LocalTime> slots = appointments.getAvailableSlots(doctorId, date);
        io.println(slots.isEmpty() ? "No free slots on this date." : "Free slots on " + date + ": " + slots);
    }

    private void bookAppointment(Patient p) {
        int doctorId = io.readInt("Doctor ID: ");
        LocalDate date = io.readDate("Date (yyyy-MM-dd): ");
        LocalTime time = io.readTime("Time (HH:mm): ");
        String notes = io.readLine("Reason / notes (optional): ");
        Appointment a = appointments.bookAppointment(p.getId(), doctorId, date, time, notes);
        saveAction.run();
        io.println("Booked. " + a.getAppointmentDetails());
    }

    private void cancelAppointment(Patient p) {
        int id = io.readInt("Appointment ID to cancel: ");
        Appointment a = appointments.getAppointmentById(id);
        if (a.getPatientId() != p.getId()) {
            throw new ValidationException("You can only cancel your own appointments.");
        }
        appointments.cancelAppointment(id);
        saveAction.run();
        io.println("Appointment " + id + " cancelled.");
    }

    private String medicineLine(Medicine m) {
        return "#" + m.getMedicineId() + " " + m.getName() + " | ingredients: " + m.getActiveIngredients();
    }

    private void searchMedicines() {
        io.println("1. Search by medicine or ingredient name");
        io.println("2. Search by disease");
        int mode = io.readIntInRange("Choose: ", 1, 2);
        String keyword = io.readRequired("Search text: ");
        List<Medicine> found = mode == 1 ? medicines.searchMedicineByName(keyword)
                : medicines.searchMedicineByDisease(keyword);
        if (found.isEmpty()) {
            io.println("No medicines found.");
        }
        found.forEach(m -> io.println(medicineLine(m)));
        io.println(DISCLAIMER);
    }

    private void viewMedicineDetails() {
        int id = io.readInt("Medicine ID: ");
        Medicine m = medicines.getMedicineDetails(id);
        io.println(m.getMedicineInfo());
        List<Medicine> same = medicines.findAlternativesByIngredient(id);
        if (!same.isEmpty()) {
            io.println("Other medicines sharing an active ingredient (NOT a proof of equivalence or safety):");
            same.forEach(o -> io.println("  - " + medicineLine(o)));
        }
        io.println(DISCLAIMER);
    }

    /** Prints duplicate-ingredient, interaction and allergy information for a medicine list. */
    private SafetyReport printSafetyReport(int patientId, List<Integer> medicineIds) {
        io.println("\n--- Recorded safety information ---");
        SafetyReport report = prescriptions.evaluatePrescriptionSafety(patientId, medicineIds);
        if (!report.hasAlerts()) {
            io.println("No duplicate ingredients, recorded drug interactions, or recorded allergy matches found.");
        } else {
            for (SafetyAlert alert : report.getAlerts()) {
                io.println(alert.toString());
            }
        }
        io.println(report.getDisclaimer());
        return report;
    }

    private void checkActiveIngredients(Patient p) {
        List<Integer> ids = io.readIntList("Medicine IDs separated by commas: ");
        printSafetyReport(p.getId(), ids);
    }

    private void viewMyPrescriptions(Patient p) {
        io.println(p.viewPrescriptions(prescriptions.getPatientPrescriptions(p.getId())));
        List<MedicationReminder> reminders = prescriptions.getPatientReminders(p.getId());
        reminders.forEach(r -> io.println(r.getReminderDetails()));
        if (!prescriptions.getPatientPrescriptions(p.getId()).isEmpty()
                && io.readYesNo("Create a medication reminder?")) {
            int prescriptionId = io.readInt("Prescription ID: ");
            Prescription pr = prescriptions.getPrescriptionById(prescriptionId);
            if (pr.getPatientId() != p.getId()) {
                throw new ValidationException("This prescription does not belong to you.");
            }
            int itemId = io.readInt("Item ID: ");
            LocalTime time = io.readTime("Daily reminder time (HH:mm): ");
            MedicationReminder reminder = prescriptions.createMedicationReminder(prescriptionId, itemId, time);
            saveAction.run();
            io.println("Created. " + reminder.getReminderDetails());
        }
    }

    private void viewAllergies(Patient p) {
        List<Allergy> allergies = records.getAllergies(p.getId());
        if (allergies.isEmpty()) {
            io.println("No allergies recorded.");
        }
        allergies.forEach(a -> io.println(a.getAllergyDetails()));
    }

    private void searchPharmacies() {
        String keyword = io.readLine("Pharmacy name or address (empty = all): ");
        List<Pharmacy> found = pharmacies.searchPharmacy(keyword);
        if (found.isEmpty()) {
            io.println("No pharmacies found.");
        }
        found.forEach(ph -> io.println(ph.getPharmacyDetails()));
    }

    private void checkAvailability() {
        int medicineId = io.readInt("Medicine ID: ");
        Medicine m = medicines.getMedicineDetails(medicineId);
        List<Pharmacy> stocked = pharmacies.findPharmaciesWithMedicine(medicineId);
        if (stocked.isEmpty()) {
            io.println(m.getName() + " is currently not available in any pharmacy.");
        }
        for (Pharmacy ph : stocked) {
            InventoryItem item = ph.searchMedicine(medicineId).orElseThrow(() ->
                    new MedicineNotFoundException(medicineId));
            io.println(ph.getName() + " (#" + ph.getPharmacyId() + "): " + item.getQuantity()
                    + " in stock, price " + item.getPrice());
        }
    }

    private void createOrder(Patient p) {
        pharmacies.getAllPharmacies().forEach(ph -> io.println(ph.getPharmacyDetails()));
        int pharmacyId = io.readInt("Pharmacy ID: ");
        Map<Integer, Integer> quantities = new LinkedHashMap<>();
        while (true) {
            int medicineId = io.readInt("Medicine ID to add (0 = finish): ");
            if (medicineId == 0) {
                break;
            }
            int quantity = InputValidator.requirePositive("Quantity", io.readInt("Quantity: "));
            quantities.merge(medicineId, quantity, Integer::sum);
        }
        Order order = pharmacies.createOrder(p.getId(), pharmacyId, quantities);
        io.println("Order created.\n" + order.getOrderDetails());
        if (io.readYesNo("Confirm this order now?")) {
            pharmacies.confirmOrder(order.getOrderId());
            io.println("Order confirmed. Use 'Process Payment' to pay for it.");
        }
        saveAction.run();
    }

    private void viewMyOrders(Patient p) {
        List<Order> orders = pharmacies.getPatientOrders(p.getId());
        if (orders.isEmpty()) {
            io.println("You have no orders.");
            return;
        }
        orders.forEach(o -> io.println(o.getOrderDetails()));
        int id = io.readInt("Order ID to cancel (0 = none): ");
        if (id != 0) {
            Order order = pharmacies.getOrderById(id);
            if (order.getPatientId() != p.getId()) {
                throw new ValidationException("You can only cancel your own orders.");
            }
            pharmacies.cancelOrder(id);
            saveAction.run();
            io.println("Order " + id + " cancelled.");
        }
    }

    private void processPayment(Patient p) {
        int id = io.readInt("Order ID to pay: ");
        Order order = pharmacies.getOrderById(id);
        if (order.getPatientId() != p.getId()) {
            throw new ValidationException("You can only pay your own orders.");
        }
        if (order.getStatus() == OrderStatus.PENDING && io.readYesNo("The order is not confirmed. Confirm it now?")) {
            order = pharmacies.confirmOrder(id);
        }
        io.println(order.getOrderDetails());
        io.println("1. Cash");
        io.println("2. Electronic (card)");
        int method = io.readIntInRange("Payment method: ", 1, 2);
        PaymentStrategy strategy;
        if (method == 1) {
            strategy = new CashPayment(io.readMoney("Cash handed over: "));
        } else {
            String holder = io.readRequired("Card holder: ");
            String number = io.readRequired("Card number (simulated, last 4 digits are kept): ");
            strategy = new ElectronicPayment(holder, number);
        }
        PaymentResult result = pharmacies.processPayment(id, strategy);
        saveAction.run();
        io.println(result.toString());
    }

    // ------------------------------------------------------------------ doctor menu

    private void doctorMenu(Doctor doctor) {
        String[] items = {"View Profile", "Update Profile", "Manage Working Schedule", "View Appointments",
            "Confirm Appointment", "Complete Appointment", "View Patient Information",
            "Create Prescription", "View Prescriptions", "Logout"};
        while (users.getCurrentUser() != null) {
            printMenu("Doctor Menu", items);
            int choice = io.readInt("Choose: ");
            if (choice == 10) {
                logout();
                return;
            }
            guarded(() -> doctorAction(doctor, choice));
        }
    }

    private void doctorAction(Doctor d, int choice) {
        requireRole(UserRole.DOCTOR);
        switch (choice) {
            case 1 -> io.println(d.displayInfo());
            case 2 -> updateDoctorProfile(d);
            case 3 -> manageSchedule(d);
            case 4 -> io.println(d.viewAppointments(appointments.getDoctorAppointments(d.getId())));
            case 5 -> changeAppointment(d, true);
            case 6 -> changeAppointment(d, false);
            case 7 -> viewPatientInformation(d);
            case 8 -> createPrescription(d);
            case 9 -> viewDoctorPrescriptions(d);
            default -> io.println("Invalid option.");
        }
    }

    private void updateDoctorProfile(Doctor d) {
        io.println("Leave a field empty to keep the current value.");
        String name = io.readLine("New name [" + d.getName() + "]: ");
        String phone = io.readLine("New phone [" + d.getPhone() + "]: ");
        String specialization = io.readLine("New specialization [" + d.getSpecialization() + "]: ");
        String feeText = io.readLine("New consultation fee [" + d.getConsultationFee() + "]: ");
        BigDecimal fee = feeText.isEmpty() ? null
                : com.pharmaguide360.utilities.InputValidator.parseMoney("Fee", feeText);
        users.updateDoctorProfile(d.getId(), name, phone, specialization, fee);
        saveAction.run();
        io.println("Profile updated.");
    }

    private Set<DayOfWeek> parseDays(String text) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String token : text.split("[,\\s]+")) {
            String t = token.trim().toUpperCase();
            if (t.length() < 3) {
                throw new ValidationException("Unknown day: " + token + " (use e.g. MON,TUE,WED).");
            }
            DayOfWeek match = Arrays.stream(DayOfWeek.values()).filter(x -> x.name().startsWith(t))
                    .findFirst().orElseThrow(() -> new ValidationException("Unknown day: " + token));
            days.add(match);
        }
        return days;
    }

    private void manageSchedule(Doctor d) {
        io.println("Current schedule: " + d.getSchedule().describe());
        io.println("Leave a field empty to keep the current value.");
        String daysText = io.readLine("Working days (e.g. MON,TUE,WED): ");
        String startText = io.readLine("Start time HH:mm [" + d.getSchedule().getStartTime() + "]: ");
        String endText = io.readLine("End time HH:mm [" + d.getSchedule().getEndTime() + "]: ");
        String slotText = io.readLine("Slot minutes [" + d.getSchedule().getSlotDurationMinutes() + "]: ");
        Set<DayOfWeek> days = daysText.isEmpty() ? d.getSchedule().getWorkingDays() : parseDays(daysText);
        LocalTime start = startText.isEmpty() ? d.getSchedule().getStartTime()
                : com.pharmaguide360.utilities.InputValidator.parseTime(startText);
        LocalTime end = endText.isEmpty() ? d.getSchedule().getEndTime()
                : com.pharmaguide360.utilities.InputValidator.parseTime(endText);
        int slot = slotText.isEmpty() ? d.getSchedule().getSlotDurationMinutes()
                : com.pharmaguide360.utilities.InputValidator.parseInt("Slot minutes", slotText);
        d.updateSchedule(days, start, end, slot);
        saveAction.run();
        io.println("Schedule updated: " + d.getSchedule().describe());
    }

    private void changeAppointment(Doctor d, boolean confirm) {
        int id = io.readInt("Appointment ID: ");
        Appointment a = appointments.getAppointmentById(id);
        if (a.getDoctorId() != d.getId()) {
            throw new ValidationException("This appointment belongs to another doctor.");
        }
        Appointment updated = confirm ? appointments.confirmAppointment(id) : appointments.completeAppointment(id);
        saveAction.run();
        io.println("Updated. " + updated.getAppointmentDetails());
    }

    /** A doctor may only access records of patients who have (or had) an appointment with them. */
    private void requirePatientRelationship(Doctor d, int patientId) {
        boolean related = appointments.getDoctorAppointments(d.getId()).stream()
                .anyMatch(a -> a.getPatientId() == patientId);
        if (!related) {
            throw new ValidationException("Access denied: patient " + patientId
                    + " has no appointment with you.");
        }
    }

    private void viewPatientInformation(Doctor d) {
        int patientId = io.readInt("Patient ID: ");
        requirePatientRelationship(d, patientId);
        User user = users.findUserById(patientId);
        io.println(user.displayInfo());
        io.println(records.getHistory(patientId).getMedicalHistory());
        io.println("1. Add allergy  2. Add previous disease  3. Add surgery  4. Add medical note  0. Back");
        int action = io.readIntInRange("Choose: ", 0, 4);
        switch (action) {
            case 1 -> records.addAllergy(patientId, io.readRequired("Allergen: "), io.readRequired("Reaction: "),
                    io.readRequired("Severity (MILD/MODERATE/SEVERE): "));
            case 2 -> records.addDisease(patientId, io.readRequired("Disease: "));
            case 3 -> records.addSurgery(patientId, io.readRequired("Surgery: "));
            case 4 -> records.addMedicalNote(patientId, io.readRequired("Note: "));
            default -> {
                return;
            }
        }
        saveAction.run();
        io.println("Record updated.");
    }

    private void createPrescription(Doctor d) {
        int patientId = io.readInt("Patient ID: ");
        requirePatientRelationship(d, patientId);
        List<Allergy> allergies = records.getAllergies(patientId);
        io.println(allergies.isEmpty() ? "Recorded allergies: none" : "Recorded allergies:");
        allergies.forEach(a -> io.println("  - " + a.getAllergyDetails()));
        String notes = io.readLine("Prescription notes (optional): ");
        Prescription prescription = prescriptions.createPrescription(d.getId(), patientId, notes);
        List<Integer> medicineIds = new ArrayList<>();
        while (true) {
            int medicineId = io.readInt("Medicine ID to add (0 = finish): ");
            if (medicineId == 0) {
                break;
            }
            try {
                Medicine m = medicines.getMedicineDetails(medicineId);
                io.println("Selected: " + m.getName() + " (" + m.getDosageInformation() + ")");
                String dosage = io.readRequired("Dosage: ");
                String frequency = io.readRequired("Frequency (e.g. twice daily): ");
                int days = io.readInt("Duration in days: ");
                String instructions = io.readLine("Instructions (optional): ");
                prescriptions.addPrescriptionItem(prescription.getPrescriptionId(), medicineId, dosage,
                        frequency, days, instructions);
                medicineIds.add(medicineId);
            } catch (ValidationException | MedicineNotFoundException e) {
                io.println("Could not add this medicine: " + e.getMessage());
            }
        }
        if (medicineIds.isEmpty()) {
            prescriptions.discardEmptyPrescription(prescription.getPrescriptionId());
            io.println("No medicine added; the prescription was discarded.");
            return;
        }
        SafetyReport report = printSafetyReport(patientId, medicineIds);
        if (report.hasAlerts() && !io.readYesNo("Safety warnings were detected. Finalize and save this prescription anyway?")) {
            for (PrescriptionItem item : new ArrayList<>(prescription.getItems())) {
                prescriptions.removePrescriptionItem(prescription.getPrescriptionId(), item.getItemId());
            }
            prescriptions.discardEmptyPrescription(prescription.getPrescriptionId());
            io.println("Prescription discarded before saving.");
            return;
        }
        saveAction.run();
        io.println("Prescription saved.\n" + prescription.getPrescriptionDetails());
    }

    private void viewDoctorPrescriptions(Doctor d) {
        List<Prescription> list = prescriptions.getDoctorPrescriptions(d.getId());
        if (list.isEmpty()) {
            io.println("You have not written any prescriptions.");
        }
        list.forEach(p -> io.println(p.getPrescriptionDetails()));
    }

    // ------------------------------------------------------------------ admin menu

    private void adminMenu(Admin admin) {
        String[] items = {"View Users", "Search Users", "Manage Patients", "Add Doctor", "Remove Doctor",
            "Manage Pharmacies", "Manage Medicine Data", "View Appointments", "View Orders",
            "View System Statistics", "Logout"};
        while (users.getCurrentUser() != null) {
            printMenu("Admin Menu", items);
            int choice = io.readInt("Choose: ");
            if (choice == 11) {
                logout();
                return;
            }
            guarded(() -> adminAction(admin, choice));
        }
    }

    private void adminAction(Admin admin, int choice) {
        requireRole(UserRole.ADMIN);
        switch (choice) {
            case 1 -> printUsers(admin.manageUsers(users));
            case 2 -> printUsers(users.searchUsers(io.readLine("Name or email (empty = all): ")));
            case 3 -> subMenu("Manage Patients", new String[] {"List patients", "View patient record",
                "Deactivate patient"}, this::managePatients);
            case 4 -> addDoctor(admin);
            case 5 -> removeDoctor(admin);
            case 6 -> subMenu("Manage Pharmacies", new String[] {"List pharmacies", "Add pharmacy",
                "View inventory", "Add/update inventory item", "Low stock report"}, this::managePharmacies);
            case 7 -> subMenu("Manage Medicine Data", new String[] {"List medicines", "Add medicine",
                "List active ingredients", "Add drug interaction"}, this::manageMedicines);
            case 8 -> viewAllAppointments();
            case 9 -> viewAllOrders();
            case 10 -> io.println(admin.viewSystemReports(db.getStatistics()));
            default -> io.println("Invalid option.");
        }
    }

    private void printUsers(List<User> list) {
        if (list.isEmpty()) {
            io.println("No users found.");
        }
        for (User u : list) {
            io.println("#" + u.getId() + " | " + u.getRole() + " | " + u.getName() + " | " + u.getEmail()
                    + " | " + (u.isActive() ? "active" : "DEACTIVATED"));
        }
    }

    private void managePatients(int choice) {
        requireRole(UserRole.ADMIN);
        switch (choice) {
            case 1 -> printUsers(users.getUsersByRole(UserRole.PATIENT));
            case 2 -> {
                User u = users.findUserById(io.readInt("Patient ID: "));
                if (!(u instanceof Patient)) {
                    throw new ValidationException("User " + u.getId() + " is not a patient.");
                }
                io.println(u.displayInfo());
                io.println(records.getHistory(u.getId()).getMedicalHistory());
            }
            case 3 -> {
                User u = users.findUserById(io.readInt("Patient ID: "));
                if (!(u instanceof Patient)) {
                    throw new ValidationException("User " + u.getId() + " is not a patient.");
                }
                users.deactivateUser(u.getId());
                saveAction.run();
                io.println("Patient " + u.getId() + " deactivated.");
            }
            default -> io.println("Invalid option.");
        }
    }

    private void addDoctor(Admin admin) {
        String name = io.readRequired("Doctor name: ");
        String email = io.readRequired("Email: ");
        String password = io.readRequired("Initial password: ");
        String phone = io.readRequired("Phone: ");
        String specialization = io.readRequired("Specialization: ");
        int years = io.readInt("Years of experience: ");
        BigDecimal fee = io.readMoney("Consultation fee: ");
        Doctor doctor = admin.addDoctor(users, name, email, password, phone, specialization, years, fee);
        saveAction.run();
        io.println("Doctor added with ID " + doctor.getId() + ".");
    }

    private void removeDoctor(Admin admin) {
        int id = io.readInt("Doctor ID to remove (account is deactivated): ");
        admin.removeDoctor(users, id);
        saveAction.run();
        io.println("Doctor " + id + " removed (deactivated).");
    }

    private void managePharmacies(int choice) {
        requireRole(UserRole.ADMIN);
        switch (choice) {
            case 1 -> pharmacies.getAllPharmacies().forEach(p -> io.println(p.getPharmacyDetails()));
            case 2 -> {
                Pharmacy p = pharmacies.addPharmacy(io.readRequired("Name: "), io.readRequired("Address: "),
                        io.readRequired("Phone: "));
                saveAction.run();
                io.println("Pharmacy added with ID " + p.getPharmacyId() + ".");
            }
            case 3 -> pharmacies.getPharmacyById(io.readInt("Pharmacy ID: ")).getInventory()
                    .forEach(i -> io.println(i.toString()));
            case 4 -> {
                int pharmacyId = io.readInt("Pharmacy ID: ");
                int medicineId = io.readInt("Medicine ID: ");
                int quantity = io.readInt("Quantity in stock: ");
                BigDecimal price = io.readMoney("Unit price: ");
                int minimum = io.readInt("Minimum stock level: ");
                InventoryItem item = pharmacies.updateInventory(pharmacyId, medicineId, quantity, price, minimum);
                saveAction.run();
                io.println("Saved. " + item);
            }
            case 5 -> {
                int pharmacyId = io.readInt("Pharmacy ID: ");
                List<InventoryItem> low = pharmacies.getLowStockItems(pharmacyId);
                io.println(low.isEmpty() ? "No low-stock items." : "Low-stock items:");
                low.forEach(i -> io.println("  " + i));
            }
            default -> io.println("Invalid option.");
        }
    }

    private List<String> splitList(String text) {
        List<String> result = new ArrayList<>();
        for (String part : text.split(";")) {
            if (!part.isBlank()) {
                result.add(part.trim());
            }
        }
        return result;
    }

    private void manageMedicines(int choice) {
        requireRole(UserRole.ADMIN);
        switch (choice) {
            case 1 -> medicines.getAllMedicines().forEach(m -> io.println(medicineLine(m)));
            case 2 -> {
                String name = io.readRequired("Medicine name: ");
                String description = io.readLine("Description: ");
                String dosage = io.readLine("Dosage information: ");
                List<String> ingredients = splitList(io.readRequired("Active ingredients (separate with ;): "));
                List<String> diseases = splitList(io.readLine("Related diseases (separate with ;): "));
                List<String> effects = splitList(io.readLine("Side effects (separate with ;): "));
                List<String> warnings = splitList(io.readLine("Warnings (separate with ;): "));
                Medicine m = medicines.addMedicine(name, description, dosage, ingredients, diseases, effects,
                        warnings);
                saveAction.run();
                io.println("Medicine added with ID " + m.getMedicineId() + ".");
            }
            case 3 -> medicines.getAllIngredients().forEach(i -> io.println(i.getIngredientInfo()));
            case 4 -> {
                int first = io.readInt("First ingredient ID: ");
                int second = io.readInt("Second ingredient ID: ");
                String severity = io.readRequired("Severity (LOW/MODERATE/HIGH): ");
                String description = io.readRequired("Description: ");
                medicines.addDrugInteraction(first, second, severity, description);
                saveAction.run();
                io.println("Interaction recorded.");
            }
            default -> io.println("Invalid option.");
        }
    }

    private void viewAllAppointments() {
        List<Appointment> all = appointments.getAllAppointments();
        if (all.isEmpty()) {
            io.println("No appointments.");
        }
        all.forEach(a -> io.println(a.getAppointmentDetails()));
    }

    private void viewAllOrders() {
        List<Order> all = pharmacies.getAllOrders();
        if (all.isEmpty()) {
            io.println("No orders.");
            return;
        }
        all.forEach(o -> io.println(o.getOrderDetails()));
        int id = io.readInt("Order ID to mark as COMPLETED (0 = none): ");
        if (id != 0) {
            pharmacies.completeOrder(id);
            saveAction.run();
            io.println("Order " + id + " completed.");
        }
    }
}
