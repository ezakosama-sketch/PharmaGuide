package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.DoctorPrescriptionsController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Disease;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.services.PrescriptionService.DraftItem;
import com.pharmaguide360.users.Patient;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Doctor Prescription Builder & Pre-Save Safety Check screen. Displays patient allergies upfront,
 * allows searching the medicine catalog and building multi-item prescriptions, evaluates safety
 * alerts with rule-source traceability, and requires doctor acknowledgement for warnings.
 */
public class DoctorPrescriptionsView extends VBox {
    public record DraftLineRow(
            int medicineId,
            String medicineName,
            String dosage,
            String frequency,
            int durationDays,
            String instructions) {
    }

    private final AppContext context;
    private final DoctorPrescriptionsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox patientCard = new VBox(UiStyles.SPACE_SM);
    private final Label patientSectionTitle = new Label();
    private final ComboBox<Patient> patientCombo = new ComboBox<>();
    private final Button refreshBtn = new Button();
    private final Label allergiesTitle = new Label();
    private final TableView<Allergy> allergiesTable = new TableView<>();

    private final VBox catalogCard = new VBox(UiStyles.SPACE_SM);
    private final Label catalogTitle = new Label();
    private final TextField searchMedField = new TextField();
    private final Button searchMedBtn = new Button();
    private final Button showAllMedBtn = new Button();
    private final TableView<Medicine> catalogTable = new TableView<>();
    private final TextField dosageField = new TextField();
    private final TextField frequencyField = new TextField();
    private final TextField durationField = new TextField();
    private final TextField instructionsField = new TextField();
    private final Button addDraftBtn = new Button();
    private final VBox selectedMedPreview = new VBox();

    private final VBox draftCard = new VBox(UiStyles.SPACE_SM);
    private final Label draftTitle = new Label();
    private final TableView<DraftLineRow> draftTable = new TableView<>();
    private final Button removeDraftBtn = new Button();
    private final TextField notesField = new TextField();
    private final Button runSafetyBtn = new Button();
    private final ListView<String> alertsList = new ListView<>();
    private final Label safetyStatusLabel = new Label();
    private final Label disclaimerLabel = new Label();
    private final CheckBox ackCheckBox = new CheckBox();
    private final Button saveBtn = new Button();

    private final VBox issuedCard = new VBox(UiStyles.SPACE_SM);
    private final Label issuedTitle = new Label();
    private final TableView<Prescription> issuedTable = new TableView<>();

    private final List<DraftLineRow> draftRows = new ArrayList<>();
    private SafetyReport latestReport;

    public DoctorPrescriptionsView(AppContext context, DoctorPrescriptionsController controller,
                                   MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildPatientCard();
        buildCatalogCard();
        buildDraftCard();
        buildIssuedCard();

        getChildren().addAll(bannerContainer, patientCard, catalogCard, draftCard, issuedCard);
        refreshAll();
    }

    private void buildPatientCard() {
        patientCombo.setPrefWidth(320);
        patientCombo.setCellFactory(lv -> createPatientCell());
        patientCombo.setButtonCell(createPatientCell());
        patientCombo.setOnAction(e -> loadPatientAllergiesAndResetSafety());

        refreshBtn.setOnAction(e -> refreshAll());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topRow = new HBox(UiStyles.SPACE_SM, patientCombo, spacer, refreshBtn);
        topRow.setAlignment(Pos.CENTER_LEFT);

        patientCard.getChildren().addAll(patientSectionTitle, topRow, allergiesTitle, allergiesTable);
    }

    private ListCell<Patient> createPatientCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Patient item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText("#" + item.getId() + " - " + item.getName() + " (" + item.getEmail() + ")");
                }
            }
        };
    }

    private void buildCatalogCard() {
        searchMedField.setPrefWidth(280);
        searchMedBtn.setOnAction(e -> loadCatalog(searchMedField.getText()));
        showAllMedBtn.setOnAction(e -> {
            searchMedField.clear();
            loadCatalog("");
        });
        FlowPane searchBar = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                searchMedField, searchMedBtn, showAllMedBtn);

        dosageField.setPrefWidth(150);
        frequencyField.setPrefWidth(160);
        durationField.setPrefWidth(110);
        instructionsField.setPrefWidth(220);
        addDraftBtn.setOnAction(e -> handleAddDraftItem());

        FlowPane itemForm = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                dosageField, frequencyField, durationField, instructionsField, addDraftBtn);

        catalogTable.getSelectionModel().selectedItemProperty().addListener((obs, o, selectedMed) ->
                updateSelectedMedicinePreview(selectedMed));
        catalogCard.getChildren().addAll(catalogTitle, searchBar, catalogTable, selectedMedPreview, itemForm);
    }

    private void buildDraftCard() {
        removeDraftBtn.setOnAction(e -> handleRemoveDraftItem());
        runSafetyBtn.setOnAction(e -> handleRunSafetyCheck());
        saveBtn.setOnAction(e -> handleSavePrescription());

        notesField.setPrefWidth(340);
        FlowPane draftActions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                notesField, removeDraftBtn, runSafetyBtn);
        draftActions.setAlignment(Pos.CENTER_LEFT);

        safetyStatusLabel.setWrapText(true);
        disclaimerLabel.setWrapText(true);
        ackCheckBox.setVisible(false);
        ackCheckBox.setManaged(false);

        draftCard.getChildren().addAll(
                draftTitle, draftTable, draftActions,
                alertsList, safetyStatusLabel, disclaimerLabel, ackCheckBox, saveBtn
        );
    }

    private void buildIssuedCard() {
        issuedCard.getChildren().addAll(issuedTitle, issuedTable);
    }

    private void loadPatientAllergiesAndResetSafety() {
        Patient patient = patientCombo.getValue();
        setupAllergyColumns();
        if (patient == null) {
            allergiesTable.getItems().clear();
        } else {
            allergiesTable.setItems(FXCollections.observableArrayList(
                    controller.getPatientAllergies(patient.getId())));
        }
        resetSafetyState();
        applyThemeAndText();
    }

    private void loadCatalog(String keyword) {
        setupCatalogColumns();
        catalogTable.setItems(FXCollections.observableArrayList(controller.searchCatalog(keyword)));
        applyThemeAndText();
    }

    private void handleAddDraftItem() {
        Medicine med = catalogTable.getSelectionModel().getSelectedItem();
        if (med == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.selectMedFirst"));
            return;
        }
        int durationDays;
        try {
            durationDays = Integer.parseInt(durationField.getText() == null ? "" : durationField.getText().trim());
        } catch (NumberFormatException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, context.tr("doc.rx.invalidDuration"));
            return;
        }
        try {
            // Validate DraftItem rules early before queuing in the draft list.
            DraftItem validated = new DraftItem(
                    med.getMedicineId(),
                    dosageField.getText(),
                    frequencyField.getText(),
                    durationDays,
                    instructionsField.getText());
            if (draftRows.stream().anyMatch(r -> r.medicineId() == validated.getMedicineId())) {
                shell.showNotification(NotificationBar.Level.WARNING,
                        "Medicine #" + validated.getMedicineId() + " is already in the draft.");
                return;
            }
            draftRows.add(new DraftLineRow(
                    validated.getMedicineId(),
                    med.getName(),
                    validated.getDosage(),
                    validated.getFrequency(),
                    validated.getDurationDays(),
                    validated.getInstructions()));
            dosageField.clear();
            frequencyField.clear();
            durationField.clear();
            instructionsField.clear();
            refreshDraftTableAndSafety();
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleRemoveDraftItem() {
        DraftLineRow selected = draftTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.selectDraftFirst"));
            return;
        }
        draftRows.remove(selected);
        refreshDraftTableAndSafety();
    }

    private void refreshDraftTableAndSafety() {
        setupDraftColumns();
        draftTable.setItems(FXCollections.observableArrayList(draftRows));
        if (patientCombo.getValue() != null && !draftRows.isEmpty()) {
            runSafetyCheckInternal(true);
        } else {
            resetSafetyState();
        }
        applyThemeAndText();
    }

    private void handleRunSafetyCheck() {
        if (patientCombo.getValue() == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.selectPatientFirst"));
            return;
        }
        if (draftRows.isEmpty()) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.draftEmpty"));
            return;
        }
        runSafetyCheckInternal(false);
        applyThemeAndText();
    }

    private void runSafetyCheckInternal(boolean resetAcknowledgement) {
        Patient patient = patientCombo.getValue();
        List<Integer> medIds = draftRows.stream().map(DraftLineRow::medicineId).toList();
        SafetyReport report = controller.evaluateDraftSafety(patient.getId(), medIds);
        this.latestReport = report;

        List<String> lines = new ArrayList<>();
        for (SafetyAlert alert : report.getAlerts()) {
            String source = alert.getRuleSource().isEmpty() ? "N/A" : alert.getRuleSource();
            lines.add("[" + alert.getSeverity() + " | " + alert.getCategory() + "] "
                    + alert.getMessage() + " (" + source + ")");
        }
        alertsList.setItems(FXCollections.observableArrayList(lines));
        disclaimerLabel.setText(report.getDisclaimer());
        if (report.hasAlerts()) {
            safetyStatusLabel.setText("");
            if (resetAcknowledgement) {
                ackCheckBox.setSelected(false);
            }
            ackCheckBox.setVisible(true);
            ackCheckBox.setManaged(true);
        } else {
            safetyStatusLabel.setText(context.tr("doc.rx.noAlerts"));
            ackCheckBox.setSelected(false);
            ackCheckBox.setVisible(false);
            ackCheckBox.setManaged(false);
        }
    }

    private void resetSafetyState() {
        latestReport = null;
        alertsList.getItems().clear();
        safetyStatusLabel.setText("");
        disclaimerLabel.setText(SafetyReport.EDUCATIONAL_DISCLAIMER);
        ackCheckBox.setSelected(false);
        ackCheckBox.setVisible(false);
        ackCheckBox.setManaged(false);
    }

    private void handleSavePrescription() {
        Patient patient = patientCombo.getValue();
        if (patient == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.selectPatientFirst"));
            return;
        }
        if (draftRows.isEmpty()) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.draftEmpty"));
            return;
        }
        runSafetyCheckInternal(false);
        boolean hasAlerts = latestReport != null && latestReport.hasAlerts();
        boolean acknowledged = !hasAlerts || ackCheckBox.isSelected();
        if (hasAlerts && !ackCheckBox.isSelected()) {
            applyThemeAndText();
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.rx.ackRequired"));
            return;
        }
        try {
            List<DraftItem> items = draftRows.stream()
                    .map(r -> new DraftItem(r.medicineId(), r.dosage(), r.frequency(),
                            r.durationDays(), r.instructions()))
                    .toList();
            Prescription saved = controller.savePrescription(
                    patient.getId(), notesField.getText(), items, acknowledged);
            draftRows.clear();
            notesField.clear();
            resetSafetyState();
            refreshDraftTableAndSafety();
            refreshIssuedTable();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("doc.rx.savedMsg") + saved.getPrescriptionId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public final void refreshAll() {
        List<Patient> patients = controller.getAuthorizedPatients();
        Patient prev = patientCombo.getValue();
        patientCombo.setItems(FXCollections.observableArrayList(patients));
        if (!patients.isEmpty()) {
            Patient selected = prev == null ? patients.get(0) : patients.stream()
                    .filter(p -> p.getId() == prev.getId())
                    .findFirst()
                    .orElse(patients.get(0));
            patientCombo.setValue(selected);
        } else {
            patientCombo.setValue(null);
        }
        loadPatientAllergiesAndResetSafety();
        loadCatalog(searchMedField.getText());
        refreshDraftTableAndSafety();
        refreshIssuedTable();
    }

    private void refreshIssuedTable() {
        setupIssuedColumns();
        issuedTable.setItems(FXCollections.observableArrayList(controller.getIssuedPrescriptions()));
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupAllergyColumns() {
        TableColumn<Allergy, String> allergenCol = new TableColumn<>(context.tr("doc.patients.allergen"));
        allergenCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAllergenName()));

        TableColumn<Allergy, String> reactionCol = new TableColumn<>(context.tr("doc.patients.reaction"));
        reactionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReaction()));

        TableColumn<Allergy, String> severityCol = new TableColumn<>(context.tr("doc.patients.severity"));
        severityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSeverity()));

        allergiesTable.getColumns().setAll(allergenCol, reactionCol, severityCol);
    }

    @SuppressWarnings("unchecked")
    private void setupCatalogColumns() {
        TableColumn<Medicine, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getMedicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Medicine, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));

        TableColumn<Medicine, String> ingCol = new TableColumn<>(context.tr("med.col.ingredients"));
        ingCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getActiveIngredients().stream()
                        .map(ActiveIngredient::getName)
                        .collect(Collectors.joining(", "))));

        TableColumn<Medicine, String> disCol = new TableColumn<>(context.tr("med.col.diseases"));
        disCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getRelatedDiseases().stream()
                        .map(Disease::getName)
                        .collect(Collectors.joining(", "))));

        catalogTable.getColumns().setAll(idCol, nameCol, ingCol, disCol);
    }

    @SuppressWarnings("unchecked")
    private void setupDraftColumns() {
        TableColumn<DraftLineRow, String> medCol = new TableColumn<>(context.tr("col.medicine"));
        medCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().medicineName()));

        TableColumn<DraftLineRow, String> dosageCol = new TableColumn<>(context.tr("doc.rx.dosage"));
        dosageCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().dosage()));

        TableColumn<DraftLineRow, String> freqCol = new TableColumn<>(context.tr("doc.rx.frequency"));
        freqCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().frequency()));

        TableColumn<DraftLineRow, Integer> durCol = new TableColumn<>(context.tr("doc.rx.duration"));
        durCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().durationDays()));

        TableColumn<DraftLineRow, String> instCol = new TableColumn<>(context.tr("doc.rx.instructions"));
        instCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().instructions()));

        draftTable.getColumns().setAll(medCol, dosageCol, freqCol, durCol, instCol);
    }

    @SuppressWarnings("unchecked")
    private void setupIssuedColumns() {
        TableColumn<Prescription, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPrescriptionId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Prescription, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrescriptionDate().toString()));

        TableColumn<Prescription, String> patientCol = new TableColumn<>(context.tr("col.patient"));
        patientCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.getPatientName(c.getValue().getPatientId())));

        TableColumn<Prescription, Integer> itemsCol = new TableColumn<>(context.tr("col.items"));
        itemsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getTotalItems()));

        TableColumn<Prescription, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        issuedTable.getColumns().setAll(idCol, dateCol, patientCol, itemsCol, notesCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.doc.prescriptions"),
                context.tr("doc.rx.patientSection"),
                AppIcons.IconType.PRESCRIPTION,
                ImageAssetManager.MED_ANTIBIOTIC,
                context.tr("hero.doctor.badge"),
                BadgeTone.TEAL,
                palette
        ));

        UiComponents.styleCard(patientCard, palette);
        patientSectionTitle.setText(context.tr("doc.rx.patientSection"));
        patientSectionTitle.setGraphic(AppIcons.icon(AppIcons.IconType.USERS, 16, palette.getPrimary()));
        patientSectionTitle.setGraphicTextGap(8);
        patientSectionTitle.setFont(UiStyles.FONT_SUBTITLE);
        patientSectionTitle.setTextFill(palette.getTextPrimary());
        patientCombo.setPromptText(context.tr("doc.rx.selectPatient"));
        UiComponents.styleComboBox(patientCombo, palette);
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        allergiesTitle.setText(context.tr("doc.rx.allergiesBox"));
        allergiesTitle.setFont(UiStyles.FONT_BODY_BOLD);
        allergiesTitle.setTextFill(palette.getDanger());
        setupAllergyColumns();
        allergiesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("doc.rx.allergiesBox"),
                context.tr("doc.rx.noAllergies"), palette));
        UiComponents.configureResponsiveTable(allergiesTable, palette);

        UiComponents.styleCard(catalogCard, palette);
        catalogTitle.setText(context.tr("doc.rx.catalogSection"));
        catalogTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getTeal()));
        catalogTitle.setGraphicTextGap(8);
        catalogTitle.setFont(UiStyles.FONT_SUBTITLE);
        catalogTitle.setTextFill(palette.getTextPrimary());
        searchMedField.setPromptText(context.tr("doc.rx.searchMed"));
        UiComponents.styleTextInput(searchMedField, palette);
        searchMedBtn.setText(context.tr("common.search"));
        showAllMedBtn.setText(context.tr("common.showAll"));
        UiComponents.stylePrimaryButton(searchMedBtn, palette);
        UiComponents.styleSecondaryButton(showAllMedBtn, palette);
        setupCatalogColumns();
        catalogTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_ANALGESIC, context.tr("doc.rx.catalogSection"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(catalogTable, palette);
        updateSelectedMedicinePreview(catalogTable.getSelectionModel().getSelectedItem());

        dosageField.setPromptText(context.tr("doc.rx.dosage"));
        frequencyField.setPromptText(context.tr("doc.rx.frequency"));
        durationField.setPromptText(context.tr("doc.rx.duration"));
        instructionsField.setPromptText(context.tr("doc.rx.instructions"));
        UiComponents.styleTextInput(dosageField, palette);
        UiComponents.styleTextInput(frequencyField, palette);
        UiComponents.styleTextInput(durationField, palette);
        UiComponents.styleTextInput(instructionsField, palette);
        addDraftBtn.setText(context.tr("doc.rx.addDraftBtn"));
        UiComponents.styleTealButton(addDraftBtn, palette);

        UiComponents.styleCard(draftCard, palette);
        draftCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        draftTitle.setText(context.tr("doc.rx.draftTable"));
        draftTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getTeal()));
        draftTitle.setGraphicTextGap(8);
        draftTitle.setFont(UiStyles.FONT_SUBTITLE);
        draftTitle.setTextFill(palette.getTextPrimary());
        setupDraftColumns();
        draftTable.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.PRESCRIPTION, context.tr("doc.rx.draftTable"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(draftTable, palette);
        notesField.setPromptText(context.tr("doc.rx.notes"));
        UiComponents.styleTextInput(notesField, palette);
        removeDraftBtn.setText(context.tr("doc.rx.removeDraftBtn"));
        runSafetyBtn.setText(context.tr("doc.rx.runSafetyBtn"));
        saveBtn.setText(context.tr("doc.rx.saveBtn"));
        UiComponents.styleDangerButton(removeDraftBtn, palette);
        UiComponents.styleSecondaryButton(runSafetyBtn, palette);
        UiComponents.styleTealButton(saveBtn, palette);

        alertsList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.CHECK_CIRCLE, context.tr("med.safetySection"),
                context.tr("doc.rx.noAlerts"), palette));
        UiComponents.configureResponsiveList(alertsList, 2, 6, palette);
        safetyStatusLabel.setFont(UiStyles.FONT_BODY);
        safetyStatusLabel.setTextFill(palette.getSuccess());
        disclaimerLabel.setFont(UiStyles.FONT_SMALL);
        disclaimerLabel.setTextFill(palette.getTextSecondary());
        ackCheckBox.setText(context.tr("doc.rx.ackAlerts"));
        UiComponents.styleCheckBox(ackCheckBox, palette);

        UiComponents.styleCard(issuedCard, palette);
        issuedTitle.setText(context.tr("doc.rx.issuedTable"));
        issuedTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CHECK_CIRCLE, 16, palette.getPrimary()));
        issuedTitle.setGraphicTextGap(8);
        issuedTitle.setFont(UiStyles.FONT_SUBTITLE);
        issuedTitle.setTextFill(palette.getTextPrimary());
        setupIssuedColumns();
        issuedTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_CARDIO, context.tr("doc.rx.issuedTable"),
                context.tr("doctor.empty.prescriptions"), palette));
        UiComponents.configureResponsiveTable(issuedTable, palette);
    }

    private void updateSelectedMedicinePreview(Medicine selectedMed) {
        if (selectedMed == null) {
            selectedMedPreview.getChildren().clear();
            return;
        }
        selectedMedPreview.getChildren().setAll(HealthcareCards.medicineCard(
                selectedMed, null, context.getLanguage(), context.getPalette(), null));
    }

    public ComboBox<Patient> getPatientComboForTest() {
        return patientCombo;
    }

    public TableView<Medicine> getCatalogTableForTest() {
        return catalogTable;
    }

    public TextField getDosageFieldForTest() {
        return dosageField;
    }

    public TextField getFrequencyFieldForTest() {
        return frequencyField;
    }

    public TextField getDurationFieldForTest() {
        return durationField;
    }

    public TextField getInstructionsFieldForTest() {
        return instructionsField;
    }

    public Button getAddDraftBtnForTest() {
        return addDraftBtn;
    }

    public TableView<DraftLineRow> getDraftTableForTest() {
        return draftTable;
    }

    public ListView<String> getAlertsListForTest() {
        return alertsList;
    }

    public CheckBox getAckCheckBoxForTest() {
        return ackCheckBox;
    }

    public Button getSaveBtnForTest() {
        return saveBtn;
    }

    public SafetyReport getLatestReportForTest() {
        return latestReport;
    }
}
