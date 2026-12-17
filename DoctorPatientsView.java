package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.DoctorPatientsController;
import com.pharmaguide360.gui.controllers.DoctorPatientsController.PatientWorkspaceData;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.users.Patient;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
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
 * Doctor Patient Workspace & Medical Records screen: lists only patients associated with the
 * doctor's appointments and exposes clinical history, allergies, surgeries, notes, and prescriptions.
 */
public class DoctorPatientsView extends VBox {
    private final AppContext context;
    private final DoctorPatientsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox selectorCard = new VBox(UiStyles.SPACE_SM);
    private final Label listTitle = new Label();
    private final Button refreshBtn = new Button();
    private final ListView<Patient> patientsList = new ListView<>();

    private final VBox profileCard = new VBox(UiStyles.SPACE_XS);
    private final Label profileTitle = new Label();
    private final Label profileLabel = new Label();
    private final VBox patientCardContainer = new VBox();
    private Patient latestSelectedPatient;

    private final VBox conditionsCard = new VBox(UiStyles.SPACE_SM);
    private final Label conditionsTitle = new Label();
    private final ListView<String> conditionsList = new ListView<>();
    private final TextField conditionField = new TextField();
    private final Button addConditionBtn = new Button();
    private final Button updateConditionBtn = new Button();
    private final Button removeConditionBtn = new Button();

    private final VBox allergiesCard = new VBox(UiStyles.SPACE_SM);
    private final Label allergiesTitle = new Label();
    private final TableView<Allergy> allergiesTable = new TableView<>();
    private final TextField allergenField = new TextField();
    private final TextField reactionField = new TextField();
    private final ComboBox<String> severityCombo = new ComboBox<>();
    private final Button addAllergyBtn = new Button();
    private final Button updateAllergyBtn = new Button();
    private final Button removeAllergyBtn = new Button();

    private final VBox surgeriesCard = new VBox(UiStyles.SPACE_SM);
    private final Label surgeriesTitle = new Label();
    private final ListView<String> surgeriesList = new ListView<>();
    private final TextField surgeryField = new TextField();
    private final Button addSurgeryBtn = new Button();

    private final VBox notesCard = new VBox(UiStyles.SPACE_SM);
    private final Label notesTitle = new Label();
    private final ListView<String> notesList = new ListView<>();
    private final TextField noteField = new TextField();
    private final Button addNoteBtn = new Button();
    private final Button updateNoteBtn = new Button();
    private final Button removeNoteBtn = new Button();

    private final VBox apptsCard = new VBox(UiStyles.SPACE_SM);
    private final Label apptsTitle = new Label();
    private final TableView<Appointment> apptsTable = new TableView<>();

    private final VBox rxCard = new VBox(UiStyles.SPACE_SM);
    private final Label rxTitle = new Label();
    private final TableView<Prescription> rxTable = new TableView<>();

    private Integer selectedPatientId;

    public DoctorPatientsView(AppContext context, DoctorPatientsController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildSelectorCard();
        buildProfileCard();
        buildConditionsCard();
        buildAllergiesCard();
        buildSurgeriesCard();
        buildNotesCard();
        buildAppointmentsCard();
        buildPrescriptionsCard();

        getChildren().addAll(
                bannerContainer,
                selectorCard, profileCard, conditionsCard, allergiesCard,
                surgeriesCard, notesCard, apptsCard, rxCard
        );
        refreshPatients();
    }

    private void buildSelectorCard() {
        refreshBtn.setOnAction(e -> refreshPatients());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, listTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        patientsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Patient item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText("#" + item.getId() + " - " + item.getName() + " (" + item.getEmail() + ")");
                }
            }
        });
        patientsList.getSelectionModel().selectedItemProperty().addListener((obs, o, selected) -> {
            if (selected != null) {
                selectedPatientId = selected.getId();
                refreshSelectedPatient();
            }
        });
        selectorCard.getChildren().addAll(header, patientsList);
    }

    private void buildProfileCard() {
        profileLabel.setWrapText(true);
        profileCard.getChildren().addAll(profileTitle, patientCardContainer, profileLabel);
    }

    private void buildConditionsCard() {
        conditionsList.getSelectionModel().selectedItemProperty().addListener((obs, o, val) -> {
            if (val != null) {
                conditionField.setText(val);
            }
        });
        conditionField.setPrefWidth(260);
        addConditionBtn.setOnAction(e -> withPatient(pid -> {
            controller.addDisease(pid, conditionField.getText());
            conditionField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.addCondition"));
        }));
        updateConditionBtn.setOnAction(e -> withPatient(pid -> {
            int idx = conditionsList.getSelectionModel().getSelectedIndex();
            if (idx < 0) {
                shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectCondition"));
                return;
            }
            controller.updateDisease(pid, idx, conditionField.getText());
            conditionField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.updateCondition"));
        }));
        removeConditionBtn.setOnAction(e -> withPatient(pid -> {
            String selected = conditionsList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectCondition"));
                return;
            }
            controller.removeDisease(pid, selected);
            conditionField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.removeCondition"));
        }));

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                conditionField, addConditionBtn, updateConditionBtn, removeConditionBtn);
        conditionsCard.getChildren().addAll(conditionsTitle, conditionsList, controls);
    }

    private void buildAllergiesCard() {
        severityCombo.getItems().setAll("MILD", "MODERATE", "SEVERE");
        severityCombo.setValue("MODERATE");

        allergiesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, selected) -> {
            if (selected != null) {
                allergenField.setText(selected.getAllergenName());
                reactionField.setText(selected.getReaction());
                severityCombo.setValue(selected.getSeverity());
            }
        });

        addAllergyBtn.setOnAction(e -> withPatient(pid -> {
            controller.addAllergy(pid, allergenField.getText(), reactionField.getText(), severityCombo.getValue());
            allergenField.clear();
            reactionField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.addAllergy"));
        }));
        updateAllergyBtn.setOnAction(e -> withPatient(pid -> {
            Allergy selected = allergiesTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectAllergy"));
                return;
            }
            controller.updateAllergy(pid, selected.getAllergyId(), reactionField.getText(), severityCombo.getValue());
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.updateAllergy"));
        }));
        removeAllergyBtn.setOnAction(e -> withPatient(pid -> {
            Allergy selected = allergiesTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectAllergy"));
                return;
            }
            controller.removeAllergy(pid, selected.getAllergyId());
            allergenField.clear();
            reactionField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.removeAllergy"));
        }));

        allergenField.setPrefWidth(160);
        reactionField.setPrefWidth(180);
        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                allergenField, reactionField, severityCombo, addAllergyBtn, updateAllergyBtn, removeAllergyBtn);
        allergiesCard.getChildren().addAll(allergiesTitle, allergiesTable, controls);
    }

    private void buildSurgeriesCard() {
        surgeryField.setPrefWidth(280);
        addSurgeryBtn.setOnAction(e -> withPatient(pid -> {
            controller.addSurgery(pid, surgeryField.getText());
            surgeryField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.addSurgery"));
        }));
        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM, surgeryField, addSurgeryBtn);
        surgeriesCard.getChildren().addAll(surgeriesTitle, surgeriesList, controls);
    }

    private void buildNotesCard() {
        notesList.getSelectionModel().selectedItemProperty().addListener((obs, o, val) -> {
            if (val != null) {
                noteField.setText(val);
            }
        });
        noteField.setPrefWidth(300);
        addNoteBtn.setOnAction(e -> withPatient(pid -> {
            controller.addMedicalNote(pid, noteField.getText());
            noteField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.addNote"));
        }));
        updateNoteBtn.setOnAction(e -> withPatient(pid -> {
            int idx = notesList.getSelectionModel().getSelectedIndex();
            if (idx < 0) {
                shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectNote"));
                return;
            }
            controller.updateMedicalNote(pid, idx, noteField.getText());
            noteField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.updateNote"));
        }));
        removeNoteBtn.setOnAction(e -> withPatient(pid -> {
            int idx = notesList.getSelectionModel().getSelectedIndex();
            if (idx < 0) {
                shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectNote"));
                return;
            }
            controller.removeMedicalNote(pid, idx);
            noteField.clear();
            refreshSelectedPatient();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.patients.removeNote"));
        }));
        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                noteField, addNoteBtn, updateNoteBtn, removeNoteBtn);
        notesCard.getChildren().addAll(notesTitle, notesList, controls);
    }

    private void buildAppointmentsCard() {
        apptsCard.getChildren().addAll(apptsTitle, apptsTable);
    }

    private void buildPrescriptionsCard() {
        rxCard.getChildren().addAll(rxTitle, rxTable);
    }

    @FunctionalInterface
    private interface PatientAction {
        void run(int patientId);
    }

    private void withPatient(PatientAction action) {
        if (selectedPatientId == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doc.patients.selectFirst"));
            return;
        }
        try {
            action.run(selectedPatientId);
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public final void refreshPatients() {
        List<Patient> patients = controller.getAuthorizedPatients();
        patientsList.setItems(FXCollections.observableArrayList(patients));
        if (!patients.isEmpty()) {
            Patient target = patients.get(0);
            if (selectedPatientId != null) {
                target = patients.stream()
                        .filter(p -> p.getId() == selectedPatientId)
                        .findFirst()
                        .orElse(patients.get(0));
            }
            selectedPatientId = target.getId();
            patientsList.getSelectionModel().select(target);
            refreshSelectedPatient();
        } else {
            selectedPatientId = null;
            clearWorkspaceDetails();
        }
        applyThemeAndText();
    }

    private void refreshSelectedPatient() {
        if (selectedPatientId == null) {
            clearWorkspaceDetails();
            return;
        }
        PatientWorkspaceData data = controller.loadPatientWorkspace(selectedPatientId);
        Patient p = data.patient();
        latestSelectedPatient = p;
        profileLabel.setText("#" + p.getId() + " | " + p.getName()
                + " | " + p.getEmail() + " | " + p.getPhone()
                + " | DOB: " + p.getDateOfBirth() + " | " + p.getGender()
                + (p.getAddress().isEmpty() ? "" : " | " + p.getAddress()));

        conditionsList.setItems(FXCollections.observableArrayList(data.history().getPreviousDiseases()));
        setupAllergyColumns();
        allergiesTable.setItems(FXCollections.observableArrayList(data.history().getAllergies()));
        surgeriesList.setItems(FXCollections.observableArrayList(data.history().getPreviousSurgeries()));
        notesList.setItems(FXCollections.observableArrayList(data.history().getMedicalNotes()));
        setupAppointmentColumns();
        apptsTable.setItems(FXCollections.observableArrayList(data.appointments()));
        setupPrescriptionColumns();
        rxTable.setItems(FXCollections.observableArrayList(data.prescriptions()));
        applyThemeAndText();
    }

    private void clearWorkspaceDetails() {
        latestSelectedPatient = null;
        patientCardContainer.getChildren().clear();
        profileLabel.setVisible(true);
        profileLabel.setManaged(true);
        profileLabel.setText(context.tr("doc.patients.selectFirst"));
        conditionsList.getItems().clear();
        setupAllergyColumns();
        allergiesTable.getItems().clear();
        surgeriesList.getItems().clear();
        notesList.getItems().clear();
        setupAppointmentColumns();
        apptsTable.getItems().clear();
        setupPrescriptionColumns();
        rxTable.getItems().clear();
    }

    @SuppressWarnings("unchecked")
    private void setupAllergyColumns() {
        TableColumn<Allergy, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAllergyId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Allergy, String> allergenCol = new TableColumn<>(context.tr("doc.patients.allergen"));
        allergenCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAllergenName()));

        TableColumn<Allergy, String> reactionCol = new TableColumn<>(context.tr("doc.patients.reaction"));
        reactionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReaction()));

        TableColumn<Allergy, String> severityCol = new TableColumn<>(context.tr("doc.patients.severity"));
        severityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSeverity()));

        allergiesTable.getColumns().setAll(idCol, allergenCol, reactionCol, severityCol);
    }

    @SuppressWarnings("unchecked")
    private void setupAppointmentColumns() {
        TableColumn<Appointment, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAppointmentId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Appointment, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().toString()));

        TableColumn<Appointment, String> timeCol = new TableColumn<>(context.tr("col.time"));
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTime().toString()));

        TableColumn<Appointment, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));

        TableColumn<Appointment, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        apptsTable.getColumns().setAll(idCol, dateCol, timeCol, statusCol, notesCol);
    }

    @SuppressWarnings("unchecked")
    private void setupPrescriptionColumns() {
        TableColumn<Prescription, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPrescriptionId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Prescription, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrescriptionDate().toString()));

        TableColumn<Prescription, Integer> itemsCol = new TableColumn<>(context.tr("col.items"));
        itemsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getTotalItems()));

        TableColumn<Prescription, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        rxTable.getColumns().setAll(idCol, dateCol, itemsCol, notesCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.doc.patients"),
                context.tr("doc.patients.selectFirst"),
                AppIcons.IconType.USERS,
                ImageAssetManager.ILL_MEDICAL_RECORDS,
                context.tr("hero.doctor.badge"),
                BadgeTone.NAVY,
                palette
        ));

        UiComponents.styleCard(selectorCard, palette);
        listTitle.setText(context.tr("doc.patients.listTitle"));
        listTitle.setGraphic(AppIcons.icon(AppIcons.IconType.USERS, 16, palette.getPrimary()));
        listTitle.setGraphicTextGap(8);
        listTitle.setFont(UiStyles.FONT_SUBTITLE);
        listTitle.setTextFill(palette.getTextPrimary());
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        patientsList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.USERS, context.tr("doc.patients.listTitle"),
                context.tr("doc.patients.listEmpty"), palette));
        UiComponents.configureResponsiveList(patientsList, 2, 5, palette);
        patientsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Patient item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setBackground(UiStyles.solidBg(palette.getSurfaceBg(), 0));
                } else {
                    setText("#" + item.getId() + " - " + item.getName() + " (" + item.getEmail() + ")");
                    setFont(UiStyles.FONT_BODY);
                    setTextFill(palette.getTextPrimary());
                    setBackground(UiStyles.solidBg(
                            isSelected() ? palette.getInfoBg()
                                    : (getIndex() % 2 == 0 ? palette.getSurfaceBg() : palette.getTableAltRow()),
                            0));
                }
            }
        });

        UiComponents.styleCard(profileCard, palette);
        profileTitle.setText(context.tr("doc.patients.profileTitle"));
        profileTitle.setFont(UiStyles.FONT_SUBTITLE);
        profileTitle.setTextFill(palette.getTextPrimary());
        profileLabel.setFont(UiStyles.FONT_BODY);
        profileLabel.setTextFill(palette.getTextSecondary());
        if (selectedPatientId == null) {
            profileLabel.setText(context.tr("doc.patients.selectFirst"));
        }

        if (latestSelectedPatient != null) {
            patientCardContainer.getChildren().setAll(HealthcareCards.patientProfileCard(
                    latestSelectedPatient, context.getLanguage(), palette));
            profileLabel.setVisible(false);
            profileLabel.setManaged(false);
        } else {
            patientCardContainer.getChildren().clear();
            profileLabel.setVisible(true);
            profileLabel.setManaged(true);
        }
        UiComponents.styleCard(conditionsCard, palette);
        conditionsTitle.setText(context.tr("doc.patients.conditionsTitle"));
        conditionsTitle.setFont(UiStyles.FONT_SUBTITLE);
        conditionsTitle.setTextFill(palette.getTextPrimary());
        conditionField.setPromptText(context.tr("doc.patients.conditionInput"));
        UiComponents.styleTextInput(conditionField, palette);
        addConditionBtn.setText(context.tr("doc.patients.addCondition"));
        updateConditionBtn.setText(context.tr("doc.patients.updateCondition"));
        removeConditionBtn.setText(context.tr("doc.patients.removeCondition"));
        UiComponents.stylePrimaryButton(addConditionBtn, palette);
        UiComponents.styleSecondaryButton(updateConditionBtn, palette);
        UiComponents.styleDangerButton(removeConditionBtn, palette);
        conditionsList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.HEART_PULSE, context.tr("doc.patients.conditionsTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveList(conditionsList, 2, 5, palette);

        UiComponents.styleCard(allergiesCard, palette);
        allergiesCard.setBorder(UiStyles.accentTopBorder(palette.getDanger(), palette.getBorder(), UiStyles.RADIUS_MD));
        allergiesTitle.setText(context.tr("doc.patients.allergiesTitle"));
        allergiesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.SHIELD, 16, palette.getDanger()));
        allergiesTitle.setGraphicTextGap(8);
        allergiesTitle.setFont(UiStyles.FONT_SUBTITLE);
        allergiesTitle.setTextFill(palette.getTextPrimary());
        allergenField.setPromptText(context.tr("doc.patients.allergen"));
        reactionField.setPromptText(context.tr("doc.patients.reaction"));
        UiComponents.styleTextInput(allergenField, palette);
        UiComponents.styleTextInput(reactionField, palette);
        UiComponents.styleComboBox(severityCombo, palette);
        addAllergyBtn.setText(context.tr("doc.patients.addAllergy"));
        updateAllergyBtn.setText(context.tr("doc.patients.updateAllergy"));
        removeAllergyBtn.setText(context.tr("doc.patients.removeAllergy"));
        UiComponents.stylePrimaryButton(addAllergyBtn, palette);
        UiComponents.styleSecondaryButton(updateAllergyBtn, palette);
        UiComponents.styleDangerButton(removeAllergyBtn, palette);
        setupAllergyColumns();
        allergiesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("doc.patients.allergiesTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(allergiesTable, palette);

        UiComponents.styleCard(surgeriesCard, palette);
        surgeriesTitle.setText(context.tr("doc.patients.surgeriesTitle"));
        surgeriesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.HISTORY, 16, palette.getTeal()));
        surgeriesTitle.setGraphicTextGap(8);
        surgeriesTitle.setFont(UiStyles.FONT_SUBTITLE);
        surgeriesTitle.setTextFill(palette.getTextPrimary());
        surgeryField.setPromptText(context.tr("doc.patients.surgeryInput"));
        UiComponents.styleTextInput(surgeryField, palette);
        addSurgeryBtn.setText(context.tr("doc.patients.addSurgery"));
        UiComponents.styleTealButton(addSurgeryBtn, palette);
        surgeriesList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.HISTORY, context.tr("doc.patients.surgeriesTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveList(surgeriesList, 2, 5, palette);

        UiComponents.styleCard(notesCard, palette);
        notesTitle.setText(context.tr("doc.patients.notesTitle"));
        notesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getPrimary()));
        notesTitle.setGraphicTextGap(8);
        notesTitle.setFont(UiStyles.FONT_SUBTITLE);
        notesTitle.setTextFill(palette.getTextPrimary());
        noteField.setPromptText(context.tr("doc.patients.noteInput"));
        UiComponents.styleTextInput(noteField, palette);
        addNoteBtn.setText(context.tr("doc.patients.addNote"));
        updateNoteBtn.setText(context.tr("doc.patients.updateNote"));
        removeNoteBtn.setText(context.tr("doc.patients.removeNote"));
        UiComponents.stylePrimaryButton(addNoteBtn, palette);
        UiComponents.styleSecondaryButton(updateNoteBtn, palette);
        UiComponents.styleDangerButton(removeNoteBtn, palette);
        notesList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.PRESCRIPTION, context.tr("doc.patients.notesTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveList(notesList, 2, 5, palette);

        UiComponents.styleCard(apptsCard, palette);
        apptsTitle.setText(context.tr("doc.patients.apptsTitle"));
        apptsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getPrimary()));
        apptsTitle.setGraphicTextGap(8);
        apptsTitle.setFont(UiStyles.FONT_SUBTITLE);
        apptsTitle.setTextFill(palette.getTextPrimary());
        setupAppointmentColumns();
        apptsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("doc.patients.apptsTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(apptsTable, palette);

        UiComponents.styleCard(rxCard, palette);
        rxTitle.setText(context.tr("doc.patients.rxTitle"));
        rxTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getTeal()));
        rxTitle.setGraphicTextGap(8);
        rxTitle.setFont(UiStyles.FONT_SUBTITLE);
        rxTitle.setTextFill(palette.getTextPrimary());
        setupPrescriptionColumns();
        rxTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_CARDIO, context.tr("doc.patients.rxTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(rxTable, palette);
    }

    public ListView<Patient> getPatientsListForTest() {
        return patientsList;
    }

    public ListView<String> getConditionsListForTest() {
        return conditionsList;
    }

    public TextField getConditionFieldForTest() {
        return conditionField;
    }

    public Button getAddConditionBtnForTest() {
        return addConditionBtn;
    }

    public Button getUpdateConditionBtnForTest() {
        return updateConditionBtn;
    }

    public TableView<Allergy> getAllergiesTableForTest() {
        return allergiesTable;
    }

    public TextField getAllergenFieldForTest() {
        return allergenField;
    }

    public TextField getReactionFieldForTest() {
        return reactionField;
    }

    public Button getAddAllergyBtnForTest() {
        return addAllergyBtn;
    }

    public ListView<String> getNotesListForTest() {
        return notesList;
    }

    public TextField getNoteFieldForTest() {
        return noteField;
    }

    public Button getAddNoteBtnForTest() {
        return addNoteBtn;
    }

    public Button getUpdateNoteBtnForTest() {
        return updateNoteBtn;
    }
}
