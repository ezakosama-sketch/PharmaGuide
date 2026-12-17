package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController.StatusFilter;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Patient Prescriptions & In-App Medication Reminders screen.
 */
public class PatientPrescriptionsView extends VBox {
    private final AppContext context;
    private final PatientPrescriptionsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final Label policyNoticeLabel = new Label();
    private final Button refreshBtn = new Button();

    private final VBox rxCard = new VBox(UiStyles.SPACE_SM);
    private final Label rxTitle = new Label();
    private final Label filterLabel = new Label();
    private final ComboBox<StatusFilter> filterBox = new ComboBox<>();
    private final TableView<Prescription> rxTable = new TableView<>();

    private final VBox itemsCard = new VBox(UiStyles.SPACE_SM);
    private final Label itemsTitle = new Label();
    private final TableView<PrescriptionItem> itemsTable = new TableView<>();

    private final VBox remindersCard = new VBox(UiStyles.SPACE_SM);
    private final Label remindersTitle = new Label();
    private final Label dueTodayTitle = new Label();
    private final ListView<String> dueTodayList = new ListView<>();
    private final TableView<MedicationReminder> remindersTable = new TableView<>();

    private final Label timeLabel = new Label();
    private final TextField timeField = new TextField("08:00");
    private final Label startDateLabel = new Label();
    private final DatePicker startDatePicker = new DatePicker(LocalDate.now());
    private final Label endDateLabel = new Label();
    private final DatePicker endDatePicker = new DatePicker(LocalDate.now().plusDays(4));
    private final Button createReminderBtn = new Button();
    private final Button updateReminderBtn = new Button();
    private final Button disableReminderBtn = new Button();
    private final Button deleteReminderBtn = new Button();

    private final Map<Integer, String> medicineNames = new HashMap<>();
    private final Map<Integer, String> itemLabels = new HashMap<>();
    private final Map<Integer, String> doctorNames = new HashMap<>();

    public PatientPrescriptionsView(AppContext context, PatientPrescriptionsController controller,
                                    MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildHeader();
        buildPrescriptionsCard();
        buildItemsCard();
        buildRemindersCard();

        getChildren().addAll(rxCard, itemsCard, remindersCard);
        refreshAll();
    }

    private void buildHeader() {
        policyNoticeLabel.setWrapText(true);
        refreshBtn.setOnAction(e -> refreshAll());
        getChildren().add(bannerContainer);
    }

    private void buildPrescriptionsCard() {
        filterBox.getItems().setAll(StatusFilter.values());
        filterBox.setValue(StatusFilter.ALL);
        filterBox.setMinWidth(160);
        filterBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(StatusFilter item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : context.tr("rx.filter." + item.name()));
            }
        });
        filterBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(StatusFilter item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : context.tr("rx.filter." + item.name()));
            }
        });
        filterBox.valueProperty().addListener((obs, o, n) -> loadPrescriptions());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, rxTitle, spacer, filterLabel, filterBox);
        header.setAlignment(Pos.CENTER_LEFT);

        rxTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> showPrescriptionItems(n));
        rxCard.getChildren().addAll(header, rxTable);
    }

    private void buildItemsCard() {
        itemsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, item) -> {
            Prescription rx = rxTable.getSelectionModel().getSelectedItem();
            if (rx != null && item != null) {
                startDatePicker.setValue(rx.getPrescriptionDate());
                endDatePicker.setValue(rx.getPrescriptionDate().plusDays(item.getDurationDays() - 1L));
            }
        });
        itemsCard.getChildren().addAll(itemsTitle, itemsTable);
    }

    private void buildRemindersCard() {
        remindersTable.getSelectionModel().selectedItemProperty().addListener((obs, o, rem) -> {
            if (rem != null) {
                timeField.setText(rem.getReminderTime().toString());
                startDatePicker.setValue(rem.getStartDate());
                endDatePicker.setValue(rem.getEndDate());
            }
        });

        timeField.setPrefWidth(95);
        startDatePicker.setPrefWidth(135);
        endDatePicker.setPrefWidth(135);

        createReminderBtn.setOnAction(e -> handleCreateReminder());
        updateReminderBtn.setOnAction(e -> handleUpdateReminder());
        disableReminderBtn.setOnAction(e -> handleDisableReminder());
        deleteReminderBtn.setOnAction(e -> handleDeleteReminder());

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                timeLabel, timeField,
                startDateLabel, startDatePicker,
                endDateLabel, endDatePicker,
                createReminderBtn, updateReminderBtn, disableReminderBtn, deleteReminderBtn);
        controls.setAlignment(Pos.CENTER_LEFT);

        remindersCard.getChildren().addAll(
                remindersTitle,
                dueTodayTitle,
                dueTodayList,
                remindersTable,
                controls
        );
    }

    public final void refreshAll() {
        medicineNames.clear();
        medicineNames.putAll(controller.getMedicineNamesById());
        itemLabels.clear();
        itemLabels.putAll(controller.getItemLabelsById());
        doctorNames.clear();
        doctorNames.putAll(controller.getDoctorNamesById());
        loadPrescriptions();
        loadReminders();
        applyThemeAndText();
    }

    private void loadPrescriptions() {
        List<Prescription> list = controller.getMyPrescriptions(filterBox.getValue());
        setupPrescriptionColumns();
        rxTable.setItems(FXCollections.observableArrayList(list));
        if (!list.isEmpty()) {
            rxTable.getSelectionModel().selectFirst();
        } else {
            showPrescriptionItems(null);
        }
        UiComponents.configureResponsiveTable(rxTable, context.getPalette());
    }

    private void showPrescriptionItems(Prescription prescription) {
        setupItemColumns();
        if (prescription == null) {
            itemsTable.setItems(FXCollections.observableArrayList());
        } else {
            itemsTable.setItems(FXCollections.observableArrayList(prescription.getItems()));
            if (!prescription.getItems().isEmpty()) {
                itemsTable.getSelectionModel().selectFirst();
            }
        }
        UiComponents.configureResponsiveTable(itemsTable, context.getPalette());
    }

    private void loadReminders() {
        itemLabels.clear();
        itemLabels.putAll(controller.getItemLabelsById());

        List<MedicationReminder> due = controller.getDueRemindersToday();
        if (due.isEmpty()) {
            dueTodayList.getItems().clear();
        } else {
            dueTodayList.setItems(FXCollections.observableArrayList(
                    due.stream().map(r -> itemLabels.getOrDefault(r.getPrescriptionItemId(),
                            "Item #" + r.getPrescriptionItemId()) + " | " + r.getReminderTime()).toList()));
        }

        setupReminderColumns();
        remindersTable.setItems(FXCollections.observableArrayList(controller.getMyReminders()));
        UiComponents.configureResponsiveTable(remindersTable, context.getPalette());
        UiComponents.configureResponsiveList(dueTodayList, 1, 3, context.getPalette());
    }

    private void handleCreateReminder() {
        Prescription rx = rxTable.getSelectionModel().getSelectedItem();
        PrescriptionItem item = itemsTable.getSelectionModel().getSelectedItem();
        if (rx == null || item == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("rx.selectItemFirst"));
            return;
        }
        try {
            controller.createReminder(rx.getPrescriptionId(), item.getItemId(),
                    timeField.getText(), startDatePicker.getValue(), endDatePicker.getValue());
            loadReminders();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("rx.reminderCreated"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleUpdateReminder() {
        MedicationReminder selected = remindersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("rx.selectReminderFirst"));
            return;
        }
        try {
            controller.updateReminder(selected.getReminderId(),
                    timeField.getText(), startDatePicker.getValue(), endDatePicker.getValue());
            loadReminders();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("rx.reminderUpdated"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleDisableReminder() {
        MedicationReminder selected = remindersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("rx.selectReminderFirst"));
            return;
        }
        try {
            controller.disableReminder(selected.getReminderId());
            loadReminders();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("rx.reminderDisabled"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleDeleteReminder() {
        MedicationReminder selected = remindersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("rx.selectReminderFirst"));
            return;
        }
        try {
            controller.deleteReminder(selected.getReminderId());
            loadReminders();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("rx.reminderDeleted"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private void setupPrescriptionColumns() {
        TableColumn<Prescription, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPrescriptionId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Prescription, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrescriptionDate().toString()));

        TableColumn<Prescription, String> docCol = new TableColumn<>(context.tr("col.doctor"));
        docCol.setCellValueFactory(c -> new SimpleStringProperty(
                doctorNames.getOrDefault(c.getValue().getDoctorId(), "#" + c.getValue().getDoctorId())));

        TableColumn<Prescription, Integer> itemsCol = new TableColumn<>(context.tr("col.items"));
        itemsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getTotalItems()));

        TableColumn<Prescription, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(controller.getPrescriptionStatus(c.getValue())));
        statusCol.setCellFactory(col -> createStatusBadgeCell());

        TableColumn<Prescription, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        rxTable.getColumns().setAll(idCol, dateCol, docCol, itemsCol, statusCol, notesCol);
    }

    @SuppressWarnings("unchecked")
    private void setupItemColumns() {
        TableColumn<PrescriptionItem, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getItemId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<PrescriptionItem, String> medCol = new TableColumn<>(context.tr("col.medicine"));
        medCol.setCellValueFactory(c -> new SimpleStringProperty(
                medicineNames.getOrDefault(c.getValue().getMedicineId(), "#" + c.getValue().getMedicineId())));

        TableColumn<PrescriptionItem, String> dosageCol = new TableColumn<>(context.tr("rx.col.dosage"));
        dosageCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDosage()));

        TableColumn<PrescriptionItem, String> freqCol = new TableColumn<>(context.tr("rx.col.frequency"));
        freqCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFrequency()));

        TableColumn<PrescriptionItem, Integer> durCol = new TableColumn<>(context.tr("rx.col.duration"));
        durCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getDurationDays()));

        TableColumn<PrescriptionItem, String> instrCol = new TableColumn<>(context.tr("rx.col.instructions"));
        instrCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getInstructions()));

        itemsTable.getColumns().setAll(idCol, medCol, dosageCol, freqCol, durCol, instrCol);
    }

    @SuppressWarnings("unchecked")
    private void setupReminderColumns() {
        TableColumn<MedicationReminder, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getReminderId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<MedicationReminder, String> itemCol = new TableColumn<>(context.tr("rx.col.item"));
        itemCol.setCellValueFactory(c -> new SimpleStringProperty(
                itemLabels.getOrDefault(c.getValue().getPrescriptionItemId(),
                        "#" + c.getValue().getPrescriptionItemId())));

        TableColumn<MedicationReminder, String> timeCol = new TableColumn<>(context.tr("col.time"));
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReminderTime().toString()));

        TableColumn<MedicationReminder, String> datesCol = new TableColumn<>(context.tr("rx.col.dates"));
        datesCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getStartDate() + " -> " + c.getValue().getEndDate()));

        TableColumn<MedicationReminder, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isActive() ? "ACTIVE" : "INACTIVE"));
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    boolean active = "ACTIVE".equals(item);
                    setText(null);
                    setGraphic(UiComponents.statusBadge(
                            context.tr(active ? "common.active" : "common.inactive"),
                            active ? UiComponents.BadgeTone.SUCCESS : UiComponents.BadgeTone.NEUTRAL,
                            context.getPalette()));
                }
            }
        });

        remindersTable.getColumns().setAll(idCol, itemCol, timeCol, datesCol, statusCol);
    }

    private <T> TableCell<T, String> createStatusBadgeCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setText(null);
                    setGraphic(UiComponents.statusBadge(item, UiComponents.toneForStatus(item), context.getPalette()));
                }
            }
        };
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.prescriptions"),
                context.tr("rx.policyNotice"),
                AppIcons.IconType.PRESCRIPTION,
                ImageAssetManager.MED_CARDIO,
                context.tr("hero.patient.badge"),
                BadgeTone.TEAL,
                palette,
                refreshBtn
        ));

        UiComponents.styleCard(rxCard, palette);
        rxTitle.setText(context.tr("rx.listTitle"));
        rxTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getPrimary()));
        rxTitle.setGraphicTextGap(8);
        rxTitle.setFont(UiStyles.FONT_SUBTITLE);
        rxTitle.setTextFill(palette.getTextPrimary());
        filterLabel.setText(context.tr("rx.statusFilter"));
        filterLabel.setFont(UiStyles.FONT_BODY_BOLD);
        filterLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleComboBox(filterBox, palette);
        StatusFilter selectedFilter = filterBox.getValue();
        filterBox.setValue(null);
        filterBox.setValue(selectedFilter == null ? StatusFilter.ALL : selectedFilter);
        rxTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_CARDIO, context.tr("rx.listTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(rxTable, palette);

        UiComponents.styleCard(itemsCard, palette);
        itemsTitle.setText(context.tr("rx.itemsTitle"));
        itemsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getTeal()));
        itemsTitle.setGraphicTextGap(8);
        itemsTitle.setFont(UiStyles.FONT_SUBTITLE);
        itemsTitle.setTextFill(palette.getTextPrimary());
        itemsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_ANALGESIC, context.tr("rx.itemsTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(itemsTable, palette);

        UiComponents.styleCard(remindersCard, palette);
        remindersCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        remindersTitle.setText(context.tr("rx.remindersTitle"));
        remindersTitle.setGraphic(AppIcons.icon(AppIcons.IconType.HEART_PULSE, 16, palette.getTeal()));
        remindersTitle.setGraphicTextGap(8);
        remindersTitle.setFont(UiStyles.FONT_SUBTITLE);
        remindersTitle.setTextFill(palette.getTextPrimary());
        dueTodayTitle.setText(context.tr("rx.dueTodayTitle"));
        dueTodayTitle.setFont(UiStyles.FONT_BODY_BOLD);
        dueTodayTitle.setTextFill(palette.getTextSecondary());
        dueTodayList.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PATIENT_CARE, context.tr("rx.dueTodayTitle"),
                context.tr("rx.noDueToday"), palette));
        UiComponents.configureResponsiveList(dueTodayList, 1, 3, palette);
        remindersTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("rx.remindersTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(remindersTable, palette);

        timeLabel.setText(context.tr("rx.reminderTime"));
        timeLabel.setFont(UiStyles.FONT_BODY_BOLD);
        timeLabel.setTextFill(palette.getTextPrimary());
        startDateLabel.setText(context.tr("rx.startDate"));
        startDateLabel.setFont(UiStyles.FONT_BODY_BOLD);
        startDateLabel.setTextFill(palette.getTextPrimary());
        endDateLabel.setText(context.tr("rx.endDate"));
        endDateLabel.setFont(UiStyles.FONT_BODY_BOLD);
        endDateLabel.setTextFill(palette.getTextPrimary());

        UiComponents.styleTextInput(timeField, palette);
        UiComponents.styleDatePicker(startDatePicker, palette);
        UiComponents.styleDatePicker(endDatePicker, palette);

        createReminderBtn.setText(context.tr("rx.createReminderBtn"));
        updateReminderBtn.setText(context.tr("rx.updateReminderBtn"));
        disableReminderBtn.setText(context.tr("rx.disableReminderBtn"));
        deleteReminderBtn.setText(context.tr("rx.deleteReminderBtn"));
        UiComponents.styleTealButton(createReminderBtn, palette);
        UiComponents.styleSecondaryButton(updateReminderBtn, palette);
        UiComponents.styleSecondaryButton(disableReminderBtn, palette);
        UiComponents.styleDangerButton(deleteReminderBtn, palette);
    }

    public ComboBox<StatusFilter> getFilterBox() {
        return filterBox;
    }

    public TableView<Prescription> getRxTable() {
        return rxTable;
    }

    public TableView<PrescriptionItem> getItemsTable() {
        return itemsTable;
    }

    public TableView<MedicationReminder> getRemindersTable() {
        return remindersTable;
    }

    public TextField getTimeField() {
        return timeField;
    }

    public DatePicker getStartDatePicker() {
        return startDatePicker;
    }

    public DatePicker getEndDatePicker() {
        return endDatePicker;
    }

    public Button getCreateReminderButton() {
        return createReminderBtn;
    }

    public Button getUpdateReminderButton() {
        return updateReminderBtn;
    }

    public Button getDisableReminderButton() {
        return disableReminderBtn;
    }

    public Button getDeleteReminderButton() {
        return deleteReminderBtn;
    }
}
