package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.DoctorAppointmentsController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.Patient;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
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
 * Doctor appointment management screen with keyword/date/status filters, patient details,
 * status transitions (Confirm, Complete, Cancel), and conflict-checked rescheduling.
 */
public class DoctorAppointmentsView extends VBox {
    private static final String ALL_STATUS_TOKEN = "ALL";

    private final AppContext context;
    private final DoctorAppointmentsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox filterCard = new VBox(UiStyles.SPACE_SM);
    private final Label filterTitle = new Label();
    private final TextField searchField = new TextField();
    private final DatePicker filterDatePicker = new DatePicker();
    private final ComboBox<String> statusCombo = new ComboBox<>();
    private final Button searchBtn = new Button();
    private final Button clearFiltersBtn = new Button();

    private final VBox tableCard = new VBox(UiStyles.SPACE_SM);
    private final Label tableTitle = new Label();
    private final Button refreshBtn = new Button();
    private final TableView<Appointment> apptsTable = new TableView<>();

    private final VBox detailsCard = new VBox(UiStyles.SPACE_SM);
    private final Label detailsTitle = new Label();
    private final Label detailsLabel = new Label();
    private final Button confirmBtn = new Button();
    private final Button completeBtn = new Button();
    private final Button cancelBtn = new Button();

    private final Label rescheduleTitle = new Label();
    private final Label newDateLabel = new Label();
    private final DatePicker rescheduleDatePicker = new DatePicker();
    private final Button loadSlotsBtn = new Button();
    private final Label slotsLabel = new Label();
    private final ComboBox<LocalTime> slotCombo = new ComboBox<>();
    private final Button rescheduleBtn = new Button();

    public DoctorAppointmentsView(AppContext context, DoctorAppointmentsController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildFilterCard();
        buildTableCard();
        buildDetailsCard();

        getChildren().addAll(bannerContainer, filterCard, tableCard, detailsCard);
        refreshTable();
    }

    private void buildFilterCard() {
        statusCombo.getItems().setAll(
                ALL_STATUS_TOKEN,
                AppointmentStatus.PENDING.name(),
                AppointmentStatus.CONFIRMED.name(),
                AppointmentStatus.COMPLETED.name(),
                AppointmentStatus.CANCELLED.name()
        );
        statusCombo.setValue(ALL_STATUS_TOKEN);

        searchField.setPrefWidth(260);
        searchField.setOnAction(e -> refreshTable());
        searchBtn.setOnAction(e -> refreshTable());
        clearFiltersBtn.setOnAction(e -> {
            searchField.clear();
            filterDatePicker.setValue(null);
            statusCombo.setValue(ALL_STATUS_TOKEN);
            refreshTable();
        });
        filterDatePicker.setOnAction(e -> refreshTable());
        statusCombo.setOnAction(e -> refreshTable());

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                searchField, filterDatePicker, statusCombo, searchBtn, clearFiltersBtn);
        controls.setAlignment(Pos.CENTER_LEFT);
        filterCard.getChildren().addAll(filterTitle, controls);
    }

    private void buildTableCard() {
        refreshBtn.setOnAction(e -> refreshTable());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, tableTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        apptsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) ->
                updateDetails(selected));
        tableCard.getChildren().addAll(header, apptsTable);
    }

    private void buildDetailsCard() {
        detailsLabel.setWrapText(true);
        confirmBtn.setOnAction(e -> executeStatusAction(ActionType.CONFIRM));
        completeBtn.setOnAction(e -> executeStatusAction(ActionType.COMPLETE));
        cancelBtn.setOnAction(e -> executeStatusAction(ActionType.CANCEL));

        FlowPane actionRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                confirmBtn, completeBtn, cancelBtn);

        rescheduleDatePicker.setValue(LocalDate.now().plusDays(1));
        loadSlotsBtn.setOnAction(e -> loadAvailableSlots());
        rescheduleBtn.setOnAction(e -> executeReschedule());

        FlowPane rescheduleRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                newDateLabel, rescheduleDatePicker, loadSlotsBtn, slotsLabel, slotCombo, rescheduleBtn);
        rescheduleRow.setAlignment(Pos.CENTER_LEFT);

        detailsCard.getChildren().addAll(detailsTitle, detailsLabel, actionRow, rescheduleTitle, rescheduleRow);
    }

    private enum ActionType {
        CONFIRM, COMPLETE, CANCEL
    }

    private void executeStatusAction(ActionType type) {
        Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doctor.selectAppt"));
            return;
        }
        try {
            Appointment updated = switch (type) {
                case CONFIRM -> controller.confirmAppointment(selected.getAppointmentId());
                case COMPLETE -> controller.completeAppointment(selected.getAppointmentId());
                case CANCEL -> controller.cancelAppointment(selected.getAppointmentId());
            };
            refreshTable();
            selectAppointmentById(updated.getAppointmentId());
            String msgKey = switch (type) {
                case CONFIRM -> "doc.appt.confirmedMsg";
                case COMPLETE -> "doc.appt.completedMsg";
                case CANCEL -> "doc.appt.cancelledMsg";
            };
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr(msgKey) + updated.getAppointmentId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void loadAvailableSlots() {
        Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doctor.selectAppt"));
            return;
        }
        try {
            LocalDate newDate = rescheduleDatePicker.getValue();
            List<LocalTime> slots = controller.getAvailableSlotsForReschedule(selected.getAppointmentId(), newDate);
            slotCombo.setItems(FXCollections.observableArrayList(slots));
            if (!slots.isEmpty()) {
                slotCombo.setValue(slots.get(0));
            } else {
                slotCombo.setValue(null);
            }
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void executeReschedule() {
        Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doctor.selectAppt"));
            return;
        }
        try {
            Appointment updated = controller.rescheduleAppointment(
                    selected.getAppointmentId(),
                    rescheduleDatePicker.getValue(),
                    slotCombo.getValue());
            refreshTable();
            selectAppointmentById(updated.getAppointmentId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("doc.appt.rescheduledMsg") + updated.getAppointmentId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectAppointmentById(int id) {
        for (Appointment a : apptsTable.getItems()) {
            if (a.getAppointmentId() == id) {
                apptsTable.getSelectionModel().select(a);
                updateDetails(a);
                return;
            }
        }
    }

    private void updateDetails(Appointment selected) {
        if (selected == null) {
            detailsLabel.setText(context.tr("doc.appt.selectPrompt"));
            confirmBtn.setDisable(true);
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            rescheduleBtn.setDisable(true);
            loadSlotsBtn.setDisable(true);
            slotCombo.getItems().clear();
            return;
        }
        Patient patient = controller.findPatientQuietly(selected.getPatientId()).orElse(null);
        String patientSummary = patient == null
                ? "Patient #" + selected.getPatientId()
                : patient.getName() + " | " + patient.getEmail() + " | " + patient.getPhone()
                        + " | DOB: " + patient.getDateOfBirth() + " | " + patient.getGender();
        detailsLabel.setText("#" + selected.getAppointmentId() + " | " + selected.getDate() + " " + selected.getTime()
                + " | " + selected.getStatus().name()
                + (selected.getNotes().isEmpty() ? "" : " | " + selected.getNotes())
                + System.lineSeparator() + patientSummary);

        boolean active = selected.isActiveBooking();
        confirmBtn.setDisable(selected.getStatus() != AppointmentStatus.PENDING);
        completeBtn.setDisable(!active);
        cancelBtn.setDisable(!active);
        rescheduleBtn.setDisable(!active);
        loadSlotsBtn.setDisable(!active);
        if (active) {
            rescheduleDatePicker.setValue(selected.getDate());
            List<LocalTime> slots = controller.getAvailableSlotsForReschedule(
                    selected.getAppointmentId(), selected.getDate());
            slotCombo.setItems(FXCollections.observableArrayList(slots));
            slotCombo.setValue(slots.isEmpty() ? null : slots.get(0));
        } else {
            slotCombo.getItems().clear();
        }
    }

    public final void refreshTable() {
        String selectedStatus = statusCombo.getValue();
        AppointmentStatus statusFilter = selectedStatus == null || ALL_STATUS_TOKEN.equals(selectedStatus)
                ? null
                : AppointmentStatus.valueOf(selectedStatus);
        List<Appointment> rows = controller.getAppointments(
                searchField.getText(),
                filterDatePicker.getValue(),
                statusFilter);
        setupColumns();
        apptsTable.setItems(FXCollections.observableArrayList(rows));
        updateDetails(apptsTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<Appointment, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAppointmentId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Appointment, String> patientCol = new TableColumn<>(context.tr("col.patient"));
        patientCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.getPatientName(c.getValue().getPatientId())));

        TableColumn<Appointment, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().toString()));

        TableColumn<Appointment, String> timeCol = new TableColumn<>(context.tr("col.time"));
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTime().toString()));

        TableColumn<Appointment, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        statusCol.setCellFactory(col -> new TableCell<>() {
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
        });

        TableColumn<Appointment, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        apptsTable.getColumns().setAll(idCol, patientCol, dateCol, timeCol, statusCol, notesCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.doc.appointments"),
                context.tr("doc.appt.selectPrompt"),
                AppIcons.IconType.CALENDAR,
                ImageAssetManager.ILL_APPOINTMENTS,
                context.tr("hero.doctor.badge"),
                BadgeTone.TEAL,
                palette
        ));
        UiComponents.styleCard(filterCard, palette);
        filterTitle.setText(context.tr("doc.appt.filterSection"));
        filterTitle.setGraphic(AppIcons.icon(AppIcons.IconType.SEARCH, 16, palette.getPrimary()));
        filterTitle.setGraphicTextGap(8);
        filterTitle.setFont(UiStyles.FONT_SUBTITLE);
        filterTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("doc.appt.searchPlaceholder"));
        UiComponents.styleTextInput(searchField, palette);
        UiComponents.styleDatePicker(filterDatePicker, palette);
        UiComponents.styleComboBox(statusCombo, palette);
        searchBtn.setText(context.tr("common.search"));
        clearFiltersBtn.setText(context.tr("doc.appt.clearFilters"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(clearFiltersBtn, palette);

        UiComponents.styleCard(tableCard, palette);
        tableTitle.setText(context.tr("doc.appt.table"));
        tableTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getTeal()));
        tableTitle.setGraphicTextGap(8);
        tableTitle.setFont(UiStyles.FONT_SUBTITLE);
        tableTitle.setTextFill(palette.getTextPrimary());
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        apptsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("doc.appt.table"),
                context.tr("doctor.empty.appointments"), palette));
        UiComponents.configureResponsiveTable(apptsTable, palette);

        UiComponents.styleCard(detailsCard, palette);
        detailsCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        detailsTitle.setText(context.tr("doc.appt.detailsSection"));
        detailsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CHECK_CIRCLE, 16, palette.getTeal()));
        detailsTitle.setGraphicTextGap(8);
        detailsTitle.setFont(UiStyles.FONT_SUBTITLE);
        detailsTitle.setTextFill(palette.getTextPrimary());
        detailsLabel.setFont(UiStyles.FONT_BODY);
        detailsLabel.setTextFill(palette.getTextSecondary());
        if (apptsTable.getSelectionModel().getSelectedItem() == null) {
            detailsLabel.setText(context.tr("doc.appt.selectPrompt"));
        }

        confirmBtn.setText(context.tr("doc.appt.confirmBtn"));
        completeBtn.setText(context.tr("doc.appt.completeBtn"));
        cancelBtn.setText(context.tr("doc.appt.cancelBtn"));
        UiComponents.styleTealButton(confirmBtn, palette);
        UiComponents.stylePrimaryButton(completeBtn, palette);
        UiComponents.styleDangerButton(cancelBtn, palette);

        rescheduleTitle.setText(context.tr("doc.appt.rescheduleSection"));
        rescheduleTitle.setFont(UiStyles.FONT_BODY_BOLD);
        rescheduleTitle.setTextFill(palette.getTextPrimary());
        newDateLabel.setText(context.tr("doc.appt.newDate"));
        newDateLabel.setFont(UiStyles.FONT_BODY_BOLD);
        newDateLabel.setTextFill(palette.getTextSecondary());
        slotsLabel.setText(context.tr("doc.appt.availableSlots"));
        slotsLabel.setFont(UiStyles.FONT_BODY_BOLD);
        slotsLabel.setTextFill(palette.getTextSecondary());
        UiComponents.styleDatePicker(rescheduleDatePicker, palette);
        UiComponents.styleComboBox(slotCombo, palette);
        loadSlotsBtn.setText(context.tr("doc.appt.loadSlots"));
        rescheduleBtn.setText(context.tr("doc.appt.rescheduleBtn"));
        UiComponents.styleSecondaryButton(loadSlotsBtn, palette);
        UiComponents.stylePrimaryButton(rescheduleBtn, palette);
    }

    public TextField getSearchFieldForTest() {
        return searchField;
    }

    public ComboBox<String> getStatusComboForTest() {
        return statusCombo;
    }

    public TableView<Appointment> getApptsTableForTest() {
        return apptsTable;
    }

    public Button getConfirmBtnForTest() {
        return confirmBtn;
    }

    public Button getCompleteBtnForTest() {
        return completeBtn;
    }

    public Button getCancelBtnForTest() {
        return cancelBtn;
    }

    public DatePicker getRescheduleDatePickerForTest() {
        return rescheduleDatePicker;
    }

    public ComboBox<LocalTime> getSlotComboForTest() {
        return slotCombo;
    }

    public Button getRescheduleBtnForTest() {
        return rescheduleBtn;
    }
}
