# PharmaGuide 360

PharmaGuide 360 is a Java 17 desktop healthcare and pharmacy management application built with JavaFX and Maven. It connects patients, doctors, pharmacies, and administrators through role-based workflows for appointments, medicine information, medical history, prescriptions, reminders, pharmacy inventory, orders, simulated payments, reporting, audit history, and backups.

> **Educational sample application.** The included patient, doctor, pharmacy, medicine, and interaction data are fictional demonstration data. This software does not diagnose, prescribe, or replace advice from a qualified healthcare professional. A match on an active ingredient does not establish clinical equivalence or prove that medicines can be safely substituted. Payment flows are demonstrations only; no real payment service is connected.

## Technology

- Java 17 source compatibility (`maven.compiler.release=17`)
- JavaFX Controls 21.0.6
- Maven
- JUnit 5
- Programmatically constructed JavaFX views (no FXML or external CSS)
- Java object serialization for local persistence

## Requirements

- JDK 17 or newer
- Maven 3.8 or newer (the project was previously developed with Maven 3.10.3)
- Maven must be able to download dependencies on the first online build, or all required dependencies must already be cached for offline builds (`-o`).

## Open in NetBeans or VS Code

Open the `PharmaGuide360` project folder containing `pom.xml` as a Maven project. Set the project JDK to 17 or newer.

The primary JavaFX application entry point is:

```text
com.pharmaguide360.gui.PharmaGuideApp
```

The packaged-JAR launcher is:

```text
com.pharmaguide360.gui.GuiLauncher
```

## Build, test, and run

Run these commands from the project root:

```powershell
mvn clean test
mvn clean package
mvn javafx:run
```

When all required dependencies are already in the local Maven cache, offline builds can be used:

```powershell
mvn -o clean test
mvn -o clean package
mvn -o javafx:run
```

The packaged application JAR is created at:

```text
target/PharmaGuide360-1.0.0.jar
```

Run the packaged JavaFX application with:

```powershell
java -jar target/PharmaGuide360-1.0.0.jar
```

The legacy console UI remains available as an optional fallback:

```powershell
java -jar target/PharmaGuide360-1.0.0.jar --cli
```

## Demo accounts

On the first start with an empty data file, the application seeds fictional demonstration accounts. These credentials apply only to a newly created sample database; an existing `data/pharmaguide360.dat` keeps its existing accounts.

| Role | Email | Password |
|---|---|---|
| Admin | `admin@pharmaguide.test` | `Admin@123` |
| Doctor | `dr.sara@pharmaguide.test` | `Doctor@123` |
| Doctor | `dr.omar@pharmaguide.test` | `Doctor@123` |
| Patient | `patient1@pharmaguide.test` | `Patient@123` |
| Patient | `patient2@pharmaguide.test` | `Patient@123` |

The sample data includes a fictional patient allergy and a pending appointment to make the patient/doctor demonstration flows easier to exercise.

## Data files and safe testing

The application data files are stored at:

- `data/pharmaguide360.dat`
- `data/pharmaguide360.dat.bak`

The application stores a single `Database` root object using Java serialization. Saves are written through a temporary file and an atomic move where supported. The previous valid main file is kept as `.bak`. Loading uses an `ObjectInputFilter`; if the main file is unreadable, the backup is tried. Corrupt files are quarantined rather than silently deleted when recovery cannot proceed.

> **Do not delete or reset the production `.dat` or `.bak` files as a routine way to test the application.** Back them up before any manual data migration or destructive maintenance.

Use the isolated test environment for testing:

```powershell
java -jar target/PharmaGuide360-1.0.0.jar --test
```

To recreate only the isolated test dataset:

```powershell
java -jar target/PharmaGuide360-1.0.0.jar --reset-test-data
```

These options use `data/test-environment/`. The reset implementation validates the target path and rejects production data paths, path traversal, and symbolic-link escapes. Do not pass `--reset-test-data` with a custom production data path.

A custom production data path can be supplied as the first non-option application argument when running the JAR, for example:

```powershell
java -jar target/PharmaGuide360-1.0.0.jar "D:\PharmaGuideData\pharmaguide360.dat"
```

## Implemented application areas

The current source tree includes:

- Authentication, registration, profile management, role-aware navigation, and session handling.
- Patient medical history, allergies, and clinical notes.
- Medicine catalog search by medicine name, active ingredient, and disease.
- Shared-ingredient alternatives, duplicate-ingredient checks, recorded drug-interaction checks, and recorded-allergy warnings.
- Doctor schedules, appointment booking/rescheduling/cancellation, and doctor patient workspaces.
- Prescription creation and review, medication reminders, and prescription safety checks.
- Pharmacy search, stock and inventory management, patient cart, orders, and simulated cash/demo-card payment workflows.
- Admin user/doctor/pharmacy/medicine management, inventory/orders, safety rules, analytics, audit history, backups, and system health.
- English/Arabic localization, Light/Dark themes, and bundled offline PNG assets.

## Known scope limitations

The current project does **not** provide:

- A verified live GPS/maps integration or a real external pharmacy-location service.
- A dedicated hospital directory.
- A verified ambulance/emergency-number service.
- A patient-submitted adverse-event/side-effect reporting workflow.

Medicine records contain catalog side-effect information, but that is not the same as a side-effect reporting system. These capabilities should not be represented as complete until they are implemented and tested.

The current payment workflow is simulated and does not process real payments. Sample contact and location details are fictional and must not be treated as real healthcare-provider information.

## OOP and design concepts

The implementation demonstrates:

- Encapsulation, inheritance (`Patient`, `Doctor`, and `Admin` extend `User`), polymorphism, and abstraction (`User` and `PaymentStrategy`).
- Object composition and aggregation, collections and generics, and custom exceptions.
- Service-layer business logic and the Strategy pattern for payment handling.
- Session-aware authorization, an audit trail, serialization filtering, and backup/recovery services.

## Tests

The project contains JUnit 5 service, security, persistence, GUI-foundation, asset-manager, integration, and visual-regression tests under `src/test/java`.

Run the tests with:

```powershell
mvn test
```

Or, when dependencies are already cached:

```powershell
mvn -o test
```

JavaFX tests may require a usable graphical environment. Use a Windows desktop session for final live GUI verification.

---

**Project status:** This README describes the current JavaFX desktop implementation. A future web/mobile product architecture (for example, a separate backend, web client, mobile app, and server database) is a proposed direction and is not part of the current application described here.
