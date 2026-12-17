package com.pharmaguide360.main;

import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.DataStorage;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.storage.TestDatasetPopulator;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

/**
 * Application entry point: loads (or creates) the data, wires the services together, runs the
 * console menu and saves the data when the program ends.
 */
public class Main {
    private static final String DEFAULT_DATA_FILE = "data/pharmaguide360.dat";

    public static void main(String[] args) {
        boolean resetTestData = false;
        boolean testMode = false;
        String customPath = null;
        for (String arg : args) {
            if ("--reset-test-data".equalsIgnoreCase(arg)) {
                resetTestData = true;
                testMode = true;
            } else if ("--test".equalsIgnoreCase(arg)) {
                testMode = true;
            } else if (!arg.startsWith("--")) {
                customPath = arg;
            }
        }
        Path dataFile = Paths.get(testMode
                ? TestDatasetPopulator.TEST_DATA_FILE
                : (customPath != null ? customPath : DEFAULT_DATA_FILE));
        DataStorage storage = new DataStorage(dataFile);
        Database database;
        if (resetTestData) {
            try {
                com.pharmaguide360.gui.AppContext.resetTestEnvironment();
                database = loadOrCreate(storage, true);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to reset isolated test data: " + e.getMessage(), e);
            }
        } else {
            database = loadOrCreate(storage, testMode);
        }

        SessionContext session = new SessionContext();
        UserService userService = new UserService(database, session);
        AppointmentService appointmentService = new AppointmentService(database, session);
        MedicineService medicineService = new MedicineService(database, session);
        PrescriptionService prescriptionService = new PrescriptionService(database, session);
        PharmacyService pharmacyService = new PharmacyService(database, session);
        MedicalRecordService medicalRecordService = new MedicalRecordService(database, session);

        Runnable saveAction = () -> save(storage, database);
        try (Scanner scanner = new Scanner(System.in)) {
            ConsoleIO io = new ConsoleIO(scanner, System.out);
            ConsoleMenu menu = new ConsoleMenu(database, userService, appointmentService, medicineService,
                    prescriptionService, pharmacyService, medicalRecordService, io, saveAction);
            menu.start();
        } finally {
            save(storage, database);
        }
    }

    private static Database loadOrCreate(DataStorage storage, boolean testMode) {
        try {
            return storage.load().orElseGet(() -> createSampleDatabase(storage, testMode));
        } catch (IOException e) {
            System.err.println("WARNING: saved data could not be read (" + e.getMessage() + ").");
            try {
                storage.quarantineCorruptFiles();
                System.err.println("The damaged files were renamed (*.corrupt-*). Starting with fresh data.");
            } catch (IOException moveError) {
                System.err.println("Could not move the damaged files: " + moveError.getMessage());
            }
            return createSampleDatabase(storage, testMode);
        }
    }

    private static Database createSampleDatabase(DataStorage storage, boolean testMode) {
        Database database = new Database();
        if (testMode) {
            TestDatasetPopulator.populate(database);
        } else {
            SampleData.populate(database);
        }
        save(storage, database);
        return database;
    }

    private static void save(DataStorage storage, Database database) {
        try {
            storage.save(database);
        } catch (IOException e) {
            System.err.println("ERROR: data could not be saved: " + e.getMessage());
        }
    }
}
