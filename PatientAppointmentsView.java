package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.PatientAppointmentsController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.Doctor;
import java.time.LocalDate;
import java.time.LocalTime;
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
 * Pure JavaFX Patient Appointment Management screen: doctor search, schedule inspection,
 * slot selection, booking, rescheduling, and cancellation.
 */
public class PatientAppointmentsView extends VBox {
    private final AppContext context;
    private final PatientAppointmentsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox doctorCard = new VBox(UiStyles.SPACE_SM);
    private final Label searchDoctorsTitle = new Label();
    private final TextField searchField = new TextField();
    private final Button searchBtn = new Button();
    private final Button showAllDoctorsBtn = new Button();
    private final FlowPane doctorCardsPane = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);
    private final TableView<Doctor> doctorsTable = new TableView<>();
    private final Label doctorDetailsLabel = new Label();

    private final VBox bookingCard = new VBox(UiStyles.SPACE_SM);
    private final Label dateLabel = new Label();
    private final DatePicker datePicker = new DatePicker(LocalDate.now().plusDays(1));
    private final Button loadSlotsBtn = new Button();
    private final Label slotsTitleLabel = new Label();
    private final FlowPane slotsPane = new FlowPane(UiStyles.SPACE_XS, UiStyles.SPACE_XS);
    private final Label selectedSlotLabel = new Label();
    private final Label notesLabel = new Label();
    private final TextField notesField = new TextField();
    private final Button bookBtn = new Button();

    private final VBox myApptsCard = new VBox(UiStyles.SPACE_SM);
    private final Label myApptsTitle = new Label();
    private final Button refreshApptsBtn = new Button();
    private final TableView<Appointment> apptsTable = new TableView<>();
    private final Label rescheduleDateLabel = new Label();
    private final DatePicker rescheduleDatePicker = new DatePicker(LocalDate.now().plusDays(1));
    private final Label rescheduleTimeLabel = new Label();
    private final ComboBox<LocalTime> rescheduleSlotBox = new ComboBox<>();
    private final Button rescheduleBtn = new Button();
    private final Button cancelBtn = new Button();

    private final Map<Integer, String> doctorNames = new HashMap<>();
    private LocalTime selectedBookingSlot;

    public PatientAppointmentsView(AppContext context, PatientAppointmentsController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildDoctorSearchCard();
        buildBookingCard();
        buildMyAppointmentsCard();

        getChildren().addAll(bannerContainer, doctorCard, bookingCard, myApptsCard);
        refreshDoctors("");
        refreshAppointments();
    }

    private void buildDoctorSearchCard() {
        searchBtn.setOnAction(e -> refreshDoctors(searchField.getText()));
        searchField.setOnAction(e -> refreshDoctors(searchField.getText()));
        showAllDoctorsBtn.setOnAction(e -> {
            searchField.clear();
            refreshDoctors("");
        });

        HBox.setHgrow(searchField, Priority.ALWAYS);
        HBox searchBar = new HBox(UiStyles.SPACE_SM, searchField, searchBtn, showAllDoctorsBtn);
        searchBar.setAlignment(Pos.CENTER_LEFT);

        doctorsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldDoc, newDoc) -> {
            updateDoctorDetails(newDoc);
            loadAvailableBookingSlots();
        });

        doctorDetailsLabel.setWrapText(true);
        doctorCard.getChildren().addAll(searchDoctorsTitle, searchBar, doctorCardsPane, doctorsTable, doctorDetailsLabel);
    }

    private void buildBookingCard() {
        datePicker.valueProperty().addListener((obs, oldDate, newDate) -> loadAvailableBookingSlots());
        loadSlotsBtn.setOnAction(e -> loadAvailableBookingSlots());
        HBox dateRow = new HBox(UiStyles.SPACE_SM, dateLabel, datePicker, loadSlotsBtn);
        dateRow.setAlignment(Pos.CENTER_LEFT);

        selectedSlotLabel.setWrapText(true);
        bookBtn.setOnAction(e -> handleBook());

        bookingCard.getChildren().addAll(
                dateRow,
                slotsTitleLabel,
                slotsPane,
                selectedSlotLabel,
                notesLabel,
                notesField,
                bookBtn
        );
    }

    private void buildMyAppointmentsCard() {
        refreshApptsBtn.setOnAction(e -> refreshAppointments());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, myApptsTitle, spacer, refreshApptsBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        apptsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldAppt, newAppt) -> {
            if (newAppt != null) {
                rescheduleDatePicker.setValue(newAppt.getDate());
                loadRescheduleSlots(newAppt);
            } else {
                rescheduleSlotBox.getItems().clear();
            }
        });

        rescheduleDatePicker.valueProperty().addListener((obs, oldD, newD) -> {
            Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                loadRescheduleSlots(selected);
            }
        });

        rescheduleBtn.setOnAction(e -> handleReschedule());
        cancelBtn.setOnAction(e -> handleCancel());

        FlowPane rescheduleRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                rescheduleDateLabel, rescheduleDatePicker,
                rescheduleTimeLabel, rescheduleSlotBox,
                rescheduleBtn, cancelBtn);
        rescheduleRow.setAlignment(Pos.CENTER_LEFT);

        myApptsCard.getChildren().addAll(header, apptsTable, rescheduleRow);
    }

    private void refreshDoctors(String keyword) {
        List<Doctor> doctors = controller.searchDoctors(keyword);
        doctorNames.clear();
        for (Doctor d : doctors) {
            doctorNames.put(d.getId(), d.getName());
        }
        setupDoctorColumns();
        doctorsTable.setItems(FXCollections.observableArrayList(doctors));
        if (!doctors.isEmpty() && doctorsTable.getSelectionModel().getSelectedItem() == null) {
            doctorsTable.getSelectionModel().selectFirst();
        } else if (doctors.isEmpty()) {
            updateDoctorDetails(null);
            slotsPane.getChildren().clear();
        }
        applyThemeAndText();
    }

    private void updateDoctorDetails(Doctor doctor) {
        if (doctor == null) {
            doctorDetailsLabel.setText(context.tr("appt.selectDoctorPrompt"));
            return;
        }
        doctorDetailsLabel.setText(
                doctor.getName() + " | " + doctor.getSpecialization()
                        + " | " + context.tr("appt.experience") + ": " + doctor.getExperienceYears()
                        + " " + context.tr("appt.years")
                        + " | " + context.tr("profile.fee") + ": " + doctor.getConsultationFee()
                        + " | " + context.tr("appt.schedule") + ": " + doctor.getSchedule().describe()
        );
    }

    private void loadAvailableBookingSlots() {
        selectedBookingSlot = null;
        slotsPane.getChildren().clear();
        Doctor doctor = doctorsTable.getSelectionModel().getSelectedItem();
        LocalDate date = datePicker.getValue();
        ThemePalette palette = context.getPalette();

        if (doctor == null || date == null) {
            selectedSlotLabel.setText(context.tr("appt.selectedSlot") + ": -");
            return;
        }
        try {
            List<LocalTime> slots = controller.getAvailableSlots(doctor.getId(), date);
            if (slots.isEmpty()) {
                slotsPane.getChildren().add(UiComponents.mutedLabel(context.tr("appt.noSlots"), palette));
            } else {
                for (LocalTime slot : slots) {
                    Button slotBtn = new Button(slot.toString());
                    UiComponents.styleSecondaryButton(slotBtn, palette);
                    slotBtn.setOnAction(e -> selectBookingSlot(slot, slotBtn));
                    slotsPane.getChildren().add(slotBtn);
                }
            }
            selectedSlotLabel.setText(context.tr("appt.selectedSlot") + ": -");
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectBookingSlot(LocalTime slot, Button activeButton) {
        this.selectedBookingSlot = slot;
        ThemePalette palette = context.getPalette();
        for (var node : slotsPane.getChildren()) {
            if (node instanceof Button b) {
                if (b == activeButton) {
                    UiComponents.stylePrimaryButton(b, palette);
                } else {
                    UiComponents.styleSecondaryButton(b, palette);
                }
            }
        }
        selectedSlotLabel.setText(context.tr("appt.selectedSlot") + ": " + slot);
    }

    private void handleBook() {
        Doctor doctor = doctorsTable.getSelectionModel().getSelectedItem();
        LocalDate date = datePicker.getValue();
        if (doctor == null || date == null || selectedBookingSlot == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("appt.selectDoctorAndSlot"));
            return;
        }
        try {
            Appointment booked = controller.bookAppointment(
                    doctor.getId(), date, selectedBookingSlot, notesField.getText());
            notesField.clear();
            loadAvailableBookingSlots();
            refreshAppointments();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("appt.bookedSuccess") + booked.getAppointmentId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void loadRescheduleSlots(Appointment appointment) {
        LocalDate newDate = rescheduleDatePicker.getValue();
        if (appointment == null || newDate == null) {
            rescheduleSlotBox.getItems().clear();
            return;
        }
        try {
            List<LocalTime> slots = controller.getAvailableSlots(appointment.getDoctorId(), newDate);
            rescheduleSlotBox.setItems(FXCollections.observableArrayList(slots));
            if (!slots.isEmpty()) {
                rescheduleSlotBox.getSelectionModel().selectFirst();
            }
        } catch (RuntimeException ex) {
            rescheduleSlotBox.getItems().clear();
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleReschedule() {
        Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("appt.selectAppointment"));
            return;
        }
        LocalDate newDate = rescheduleDatePicker.getValue();
        LocalTime newTime = rescheduleSlotBox.getValue();
        if (newDate == null || newTime == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("appt.selectNewSlot"));
            return;
        }
        try {
            Appointment updated = controller.rescheduleAppointment(selected.getAppointmentId(), newDate, newTime);
            refreshAppointments();
            loadAvailableBookingSlots();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("appt.rescheduledSuccess") + updated.getAppointmentId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleCancel() {
        Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("appt.selectAppointment"));
            return;
        }
        try {
            Appointment cancelled = controller.cancelAppointment(selected.getAppointmentId());
            refreshAppointments();
            loadAvailableBookingSlots();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("appt.cancelledSuccess") + cancelled.getAppointmentId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public final void refreshAppointments() {
        if (doctorNames.isEmpty()) {
            for (Doctor d : controller.searchDoctors("")) {
                doctorNames.put(d.getId(), d.getName());
            }
        }
        setupAppointmentColumns();
        apptsTable.setItems(FXCollections.observableArrayList(controller.getMyAppointments()));
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupDoctorColumns() {
        TableColumn<Doctor, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Doctor, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));

        TableColumn<Doctor, String> specCol = new TableColumn<>(context.tr("profile.specialization"));
        specCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSpecialization()));

        TableColumn<Doctor, Integer> expCol = new TableColumn<>(context.tr("appt.experience"));
        expCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getExperienceYears()));

        TableColumn<Doctor, String> feeCol = new TableColumn<>(context.tr("profile.fee"));
        feeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getConsultationFee().toPlainString()));

        doctorsTable.getColumns().setAll(idCol, nameCol, specCol, expCol, feeCol);
    }

    @SuppressWarnings("unchecked")
    private void setupAppointmentColumns() {
        TableColumn<Appointment, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAppointmentId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Appointment, String> docCol = new TableColumn<>(context.tr("col.doctor"));
        docCol.setCellValueFactory(c -> new SimpleStringProperty(
                doctorNames.getOrDefault(c.getValue().getDoctorId(), "#" + c.getValue().getDoctorId())));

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

        apptsTable.getColumns().setAll(idCol, docCol, dateCol, timeCol, statusCol, notesCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("appt.title"),
                context.tr("appt.selectDoctorPrompt"),
                AppIcons.IconType.CALENDAR,
                ImageAssetManager.ILL_APPOINTMENTS,
                context.tr("hero.patient.badge"),
                BadgeTone.TEAL,
                palette
        ));
        UiComponents.styleCard(doctorCard, palette);
        doctorCardsPane.getChildren().clear();
        List<Doctor> visibleDoctors = doctorsTable.getItems();
        if (visibleDoctors != null && !visibleDoctors.isEmpty()) {
            for (Doctor doc : visibleDoctors) {
                doctorCardsPane.getChildren().add(HealthcareCards.doctorCard(
                        doc, context.getLanguage(), palette, () -> {
                            doctorsTable.getSelectionModel().select(doc);
                            doctorsTable.scrollTo(doc);
                        }));
            }
        }
        searchDoctorsTitle.setText(context.tr("appt.searchDoctors"));
        searchDoctorsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.DOCTOR, 16, palette.getPrimary()));
        searchDoctorsTitle.setGraphicTextGap(8);
        searchDoctorsTitle.setFont(UiStyles.FONT_SUBTITLE);
        searchDoctorsTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("appt.searchPlaceholder"));
        UiComponents.styleTextInput(searchField, palette);
        searchBtn.setText(context.tr("common.search"));
        showAllDoctorsBtn.setText(context.tr("common.showAll"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(showAllDoctorsBtn, palette);
        doctorsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.DOC_GENERAL_FEMALE, context.tr("appt.searchDoctors"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(doctorsTable, palette);
        doctorDetailsLabel.setFont(UiStyles.FONT_SMALL);
        doctorDetailsLabel.setTextFill(palette.getTextSecondary());
        updateDoctorDetails(doctorsTable.getSelectionModel().getSelectedItem());

        UiComponents.styleCard(bookingCard, palette);
        bookingCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        dateLabel.setText(context.tr("appt.selectDate"));
        dateLabel.setFont(UiStyles.FONT_BODY_BOLD);
        dateLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleDatePicker(datePicker, palette);
        loadSlotsBtn.setText(context.tr("appt.loadSlots"));
        UiComponents.styleSecondaryButton(loadSlotsBtn, palette);
        slotsTitleLabel.setText(context.tr("appt.availableSlots"));
        slotsTitleLabel.setFont(UiStyles.FONT_BODY_BOLD);
        slotsTitleLabel.setTextFill(palette.getTextPrimary());
        selectedSlotLabel.setFont(UiStyles.FONT_BODY_BOLD);
        selectedSlotLabel.setTextFill(palette.getTeal());
        selectedSlotLabel.setText(context.tr("appt.selectedSlot") + ": "
                + (selectedBookingSlot == null ? "-" : selectedBookingSlot));
        notesLabel.setText(context.tr("appt.notes"));
        notesLabel.setFont(UiStyles.FONT_BODY_BOLD);
        notesLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleTextInput(notesField, palette);
        bookBtn.setText(context.tr("appt.bookBtn"));
        UiComponents.styleTealButton(bookBtn, palette);

        UiComponents.styleCard(myApptsCard, palette);
        myApptsTitle.setText(context.tr("appt.myAppointments"));
        myApptsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getPrimary()));
        myApptsTitle.setGraphicTextGap(8);
        myApptsTitle.setFont(UiStyles.FONT_SUBTITLE);
        myApptsTitle.setTextFill(palette.getTextPrimary());
        refreshApptsBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshApptsBtn, palette);
        apptsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("appt.myAppointments"),
                context.tr("patient.dash.emptyAppointments"), palette));
        UiComponents.configureResponsiveTable(apptsTable, palette);

        rescheduleDateLabel.setText(context.tr("appt.rescheduleDate"));
        rescheduleDateLabel.setFont(UiStyles.FONT_BODY_BOLD);
        rescheduleDateLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleDatePicker(rescheduleDatePicker, palette);
        rescheduleTimeLabel.setText(context.tr("appt.rescheduleTime"));
        rescheduleTimeLabel.setFont(UiStyles.FONT_BODY_BOLD);
        rescheduleTimeLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleComboBox(rescheduleSlotBox, palette);
        rescheduleBtn.setText(context.tr("appt.rescheduleBtn"));
        cancelBtn.setText(context.tr("appt.cancelBtn"));
        UiComponents.stylePrimaryButton(rescheduleBtn, palette);
        UiComponents.styleDangerButton(cancelBtn, palette);
    }
}
