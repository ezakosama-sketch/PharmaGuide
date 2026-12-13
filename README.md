# PharmaGuide 360

PharmaGuide 360 is a Java 17 console application (university OOP project) that connects patients,
doctors and pharmacies: registration and login, doctor appointments, medicine information with
active-ingredient matching and recorded interaction warnings, prescriptions and reminders, medical
history and allergies, pharmacy inventory, orders and simulated payments.

> **All medical data in this project is invented SAMPLE EDUCATIONAL DATA.** The application is an
> information system only. It does not diagnose, does not make prescribing decisions, and "alternative
> medicine" matching (same active ingredient) is **not** proof of clinical equivalence or safety.
> No real patient data and no real payment service is used.

## Requirements

* JDK 17 or newer (the project is compiled with `--release 17`)
* Maven 3.8+ (NetBeans bundles Maven)
* Internet access the first time Maven downloads JUnit 5

## Open in NetBeans

1. `File > Open Project...` and choose the `PharmaGuide360` folder (it has a `pom.xml`, so NetBeans
   recognises it as a Maven project).
2. Make sure the project uses JDK 17+ (`Project Properties > Build > Compile`).
3. Right-click the project and choose `Clean and Build`.

## Build, run, test (command line)

```
mvn clean test          # compile and run all JUnit 5 tests
mvn package             # build target/PharmaGuide360-1.0.0.jar
mvn exec:java           # run the application (or: java -jar target/PharmaGuide360-1.0.0.jar)
```

In NetBeans, run the class `com.pharmaguide360.main.Main`. Run it from the project folder so that the
data file `data/pharmaguide360.dat` is created inside the project's `data/` directory. A different file
can be given as the first program argument.

Without Maven (plain JDK): compile `src/main/java` with `javac --release 17`, compile the tests against
the JUnit console launcher, and run `com.pharmaguide360.main.Main`.

## Demo accounts (created automatically on the first start)

| Role    | Email                       | Password    |
|---------|-----------------------------|-------------|
| Admin   | admin@pharmaguide.test      | Admin@123   |
| Doctor  | dr.sara@pharmaguide.test    | Doctor@123  |
| Doctor  | dr.omar@pharmaguide.test    | Doctor@123  |
| Patient | patient1@pharmaguide.test   | Patient@123 |
| Patient | patient2@pharmaguide.test   | Patient@123 |

`patient1` has a recorded (sample) penicillin allergy and a pending appointment with Dr. Sara on the next
working day, so the doctor workflow (confirm, view patient, prescribe with warnings) can be tried at once.
Public registration creates **patient** accounts only; doctors and admins are created by an administrator.

To reset the application, delete `data/pharmaguide360.dat` and `data/pharmaguide360.dat.bak`.

## Design decisions

* **Persistence:** one `Database` root object is saved with Java serialization. Saving writes a temporary
  file, keeps the previous file as `.bak`, then moves the new file into place. Loading uses a serialization
  filter that only accepts this project's classes and `java.base` classes; a damaged main file falls back to
  the backup, and an unreadable pair is renamed to `*.corrupt-*` (never deleted).
* **Passwords:** PBKDF2WithHmacSHA256, 65,536 iterations, random 16-byte salt per user.
* **Exceptions:** custom exceptions extend `RuntimeException`; the console menu catches them and prints the message.
* **Order workflow:** PENDING -> CONFIRMED -> (successful payment deducts stock) PROCESSING -> COMPLETED.
  Cancelling is allowed for PENDING and CONFIRMED orders only, i.e. before stock was deducted.
* **Doctor privacy:** a doctor can open records and prescribe only for patients who have an appointment with them.
* **"Remove doctor"** deactivates the account so old appointments and prescriptions stay consistent.
* **Extra classes** (added to the required list, none removed): `ConsoleIO`, `PaymentResult`,
  `MedicalRecordService`, `SampleData`, and the extra `PrescriptionItem.itemId` attribute.
* **Time:** services accept a `java.time.Clock`, which makes "no booking in the past" testable.

## OOP concepts and where they are used

* **Classes and objects:** every domain class, e.g. `Appointment`, `Medicine`, `Order`
* **Encapsulation:** private fields with validated setters (`User`, `InventoryItem`); collections returned as unmodifiable
  views
* **Inheritance:** `Patient`, `Doctor`, `Admin` extend `User`
* **Method overriding / runtime polymorphism:** `displayInfo()` and `getRole()` are called on a `User` reference in
  `ConsoleMenu`; `PaymentStrategy.pay()`
* **Abstraction:** abstract class `User`; interface `PaymentStrategy`
* **Interfaces:** `PaymentStrategy` (and `Serializable`)
* **Association:** prescription/appointment/order refer to patient and doctor by id
* **Aggregation:** `Medicine` shares `ActiveIngredient` and `Disease` objects
* **Composition:** `Doctor` owns `DoctorSchedule`; `Pharmacy` owns `InventoryItem`s; `Order` owns `OrderItem`s;
  `MedicalHistory` owns `Allergy`s
* **Collections:** `ArrayList`, `LinkedHashMap`, `HashMap`, `LinkedHashSet`, `EnumSet`, `List`, `Map`, `Set`
* **Generics:** `Map<Integer, User>`, `Map<ActiveIngredient, List<Medicine>>`, `Optional<Database>`
* **Exception handling / custom exceptions:** package `exceptions`; try/catch in `ConsoleMenu`, `DataStorage`, `Main`
* **Strategy pattern:** `PaymentStrategy` with `CashPayment` and `ElectronicPayment`, used by
  `PharmacyService.processPayment`
* **Data persistence:** `Database`, `DataStorage`

## Known limitations

* Maven itself could not be run in the authoring sandbox (no access to Maven Central); the code was compiled
  with `javac --release 17` and the tests were run with the JUnit Platform console launcher. See `Test_Report.pdf`.
* Passwords are typed in clear on the console (Scanner); a real application would use a masked input.
* The data file is not encrypted. Sample data only - do not store real medical records in it.
* Only one user is logged in at a time (single-user console application).
