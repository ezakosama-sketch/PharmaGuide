package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DashboardController.DoctorDashboardData;
import com.pharmaguide360.gui.controllers.DashboardController.DoctorDashboardMetrics;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.users.Doctor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Doctor Dashboard displaying clinical hero summary, live appointment/patient/prescription
 * metrics, quick navigation actions, status breakdown chart, schedule summary, and active tables.
 */
public class DoctorDashboardView extends VBox {
    private final AppContext context;
    private final DashboardController controller;
    private final MainShellView shell;
    private final NavigationManager navigator;

    private final VBox profileCard = new VBox();
    private final Button refreshBtn = new Button();

    private final FlowPane statsRow = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);
    private final VBox doctorCardContainer = new VBox();

    private final VBox quickNavCard = new VBox(UiStyles.SPACE_SM);
    private final Label quickNavTitle = new Label();
    private final Button navScheduleBtn = new Button();
    private final Button navAppointmentsBtn = new Button();
    private final Button navPatientsBtn = new Button();
    private final Button navPrescriptionsBtn = new Button();

    private final HBox insightsRow = new HBox(UiStyles.SPACE_MD);
    private final VBox chartWrapper = new VBox(UiStyles.SPACE_SM);
    private final PieChart apptPieChart = new PieChart();

    private final VBox scheduleCard = new VBox(UiStyles.SPACE_SM);
    private final Label scheduleTitle = new Label();
    private final Label scheduleValue = new Label();
    private final Label completionLabel = new Label();
    private final ProgressBar completionBar = new ProgressBar(0);

    private final VBox apptsCard = new VBox(UiStyles.SPACE_SM);
    private final Label apptsTitle = new Label();
    private final Button confirmBtn = new Button();
    private final Button completeBtn = new Button();
    private final TableView<Appointment> apptsTable = new TableView<>();

    private final VBox rxCard = new VBox(UiStyles.SPACE_SM);
    private final Label rxTitle = new Label();
    private final TableView<Prescription> rxTable = new TableView<>();

    private DoctorDashboardData latestData;
    private DoctorDashboardMetrics latestMetrics;

    public DoctorDashboardView(AppContext context, DashboardController controller, MainShellView shell) {
        this(context, controller, shell, null);
    }

    public DoctorDashboardView(AppContext context, DashboardController controller,
                               MainShellView shell, NavigationManager navigator) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        this.navigator = navigator;
        setSpacing(UiStyles.SPACE_MD);

        buildProfileCard();
        buildQuickNavCard();
        buildInsightsRow();
        buildAppointmentsCard();
        buildPrescriptionsCard();

        getChildren().addAll(profileCard, statsRow, quickNavCard, doctorCardContainer, insightsRow, apptsCard, rxCard);
        refreshData();
    }

    private void buildProfileCard() {
        refreshBtn.setOnAction(e -> refreshData());
    }

    private void buildQuickNavCard() {
        navScheduleBtn.setOnAction(e -> navigate(ScreenId.DOCTOR_SCHEDULE));
        navAppointmentsBtn.setOnAction(e -> navigate(ScreenId.DOCTOR_APPOINTMENTS));
        navPatientsBtn.setOnAction(e -> navigate(ScreenId.DOCTOR_PATIENTS));
        navPrescriptionsBtn.setOnAction(e -> navigate(ScreenId.DOCTOR_PRESCRIPTIONS));

        boolean hasNav = navigator != null;
        quickNavCard.setVisible(hasNav);
        quickNavCard.setManaged(hasNav);

        FlowPane navFlow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                navScheduleBtn, navAppointmentsBtn, navPatientsBtn, navPrescriptionsBtn);
        quickNavCard.getChildren().addAll(quickNavTitle, navFlow);
    }

    private void navigate(ScreenId screenId) {
        if (navigator != null) {
            navigator.navigateTo(screenId);
        }
    }

    private void buildInsightsRow() {
        apptPieChart.setPrefHeight(220);
        apptPieChart.setLegendVisible(true);
        HBox.setHgrow(chartWrapper, Priority.ALWAYS);

        scheduleValue.setWrapText(true);
        completionBar.setMaxWidth(Double.MAX_VALUE);
        scheduleCard.getChildren().addAll(scheduleTitle, scheduleValue, completionLabel, completionBar);
        HBox.setHgrow(scheduleCard, Priority.ALWAYS);

        insightsRow.getChildren().addAll(chartWrapper, scheduleCard);
    }

    private void buildAppointmentsCard() {
        confirmBtn.setOnAction(e -> handleAppointmentAction(true));
        completeBtn.setOnAction(e -> handleAppointmentAction(false));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, apptsTitle, spacer, confirmBtn, completeBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        apptsCard.getChildren().addAll(header, apptsTable);
    }

    private void buildPrescriptionsCard() {
        rxCard.getChildren().addAll(rxTitle, rxTable);
    }

    private void handleAppointmentAction(boolean confirm) {
        Appointment selected = apptsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("doctor.selectAppt"));
            return;
        }
        try {
            Appointment updated = confirm
                    ? controller.confirmAppointment(selected.getAppointmentId())
                    : controller.completeAppointment(selected.getAppointmentId());
            refreshData();
            shell.showNotification(NotificationBar.Level.SUCCESS, updated.getAppointmentDetails());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public final void refreshData() {
        latestData = controller.loadDoctorDashboard();
        latestMetrics = controller.loadDoctorMetrics(latestData);
        ThemePalette palette = context.getPalette();

        scheduleValue.setText(latestData.doctor().getSchedule().describe());
        renderLocalizedMetricsAndChart(latestData, latestMetrics, palette);

        setupAppointmentColumns();
        apptsTable.setItems(FXCollections.observableArrayList(latestData.appointments()));

        setupPrescriptionColumns();
        rxTable.setItems(FXCollections.observableArrayList(latestData.prescriptions()));

        applyThemeAndText();
    }

    private void renderLocalizedMetricsAndChart(DoctorDashboardData data,
                                                DoctorDashboardMetrics metrics,
                                                ThemePalette palette) {
        Doctor doctor = data.doctor();
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleTealButton(refreshBtn, palette);
        String summaryText = context.tr("profile.specialization") + ": " + doctor.getSpecialization()
                + "  |  " + doctor.getExperienceYears() + " " + context.tr("common.years")
                + "  |  " + context.tr("profile.fee") + ": $" + doctor.getConsultationFee();
        profileCard.getChildren().setAll(HealthcareCards.heroBanner(
                context.tr("dash.welcomePrefix") + doctor.getName(),
                summaryText,
                context.tr("hero.doctor.badge"),
                ImageAssetManager.resolveHospitalAsset(doctor.getSpecialization()),
                List.of(refreshBtn),
                palette
        ));
        doctorCardContainer.getChildren().setAll(HealthcareCards.doctorCard(
                doctor, context.getLanguage(), palette, null));

        statsRow.getChildren().setAll(
                UiComponents.statCard(context.tr("doctor.stat.appointments"),
                        String.valueOf(data.appointments().size()),
                        AppIcons.IconType.CALENDAR, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("doctor.stat.today"),
                        String.valueOf(metrics.todayCount()),
                        AppIcons.IconType.HEART_PULSE, palette.getTeal(), palette),
                UiComponents.statCard(context.tr("doctor.stat.upcoming"),
                        String.valueOf(metrics.upcomingCount()),
                        AppIcons.IconType.CALENDAR, palette.getInfo(), palette),
                UiComponents.statCard(context.tr("doctor.stat.pending"),
                        String.valueOf(data.pendingCount()),
                        AppIcons.IconType.CALENDAR, palette.getWarning(), palette),
                UiComponents.statCard(context.tr("doctor.stat.confirmed"),
                        String.valueOf(data.confirmedCount()),
                        AppIcons.IconType.CHECK_CIRCLE, palette.getTeal(), palette),
                UiComponents.statCard(context.tr("doctor.stat.completed"),
                        String.valueOf(metrics.completedCount()),
                        AppIcons.IconType.CHECK_CIRCLE, palette.getSuccess(), palette),
                UiComponents.statCard(context.tr("doctor.stat.patients"),
                        String.valueOf(metrics.authorizedPatientCount()),
                        AppIcons.IconType.USERS, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("doctor.stat.prescriptions"),
                        String.valueOf(data.prescriptions().size()),
                        AppIcons.IconType.PRESCRIPTION, palette.getTeal(), palette)
        );

        int totalAppts = data.appointments().size();
        double rate = totalAppts == 0 ? 0.0 : (double) metrics.completedCount() / totalAppts;
        completionBar.setProgress(rate);
        completionLabel.setText(context.tr("doctor.stat.completed") + ": "
                + metrics.completedCount() + " / " + totalAppts + " (" + Math.round(rate * 100.0) + "%)");

        Map<AppointmentStatus, Long> grouped = data.appointments().stream()
                .collect(Collectors.groupingBy(Appointment::getStatus, Collectors.counting()));
        List<PieChart.Data> slices = new ArrayList<>();
        for (AppointmentStatus st : AppointmentStatus.values()) {
            long count = grouped.getOrDefault(st, 0L);
            if (count > 0) {
                slices.add(new PieChart.Data(st.name() + " (" + count + ")", count));
            }
        }
        apptPieChart.getData().setAll(slices);
    }

    @SuppressWarnings("unchecked")
    private void setupAppointmentColumns() {
        TableColumn<Appointment, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAppointmentId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Appointment, String> patientCol = new TableColumn<>(context.tr("col.patient"));
        patientCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolvePatientName(c.getValue().getPatientId())));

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

    @SuppressWarnings("unchecked")
    private void setupPrescriptionColumns() {
        TableColumn<Prescription, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPrescriptionId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Prescription, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrescriptionDate().toString()));

        TableColumn<Prescription, String> patientCol = new TableColumn<>(context.tr("col.patient"));
        patientCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolvePatientName(c.getValue().getPatientId())));

        TableColumn<Prescription, Integer> itemsCol = new TableColumn<>(context.tr("col.items"));
        itemsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getTotalItems()));

        TableColumn<Prescription, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        rxTable.getColumns().setAll(idCol, dateCol, patientCol, itemsCol, notesCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        if (latestData != null && latestMetrics != null) {
            renderLocalizedMetricsAndChart(latestData, latestMetrics, palette);
        }

        UiComponents.styleCard(quickNavCard, palette);
        quickNavTitle.setText(context.tr("doctor.quickNav"));
        quickNavTitle.setFont(UiStyles.FONT_SUBTITLE);
        quickNavTitle.setTextFill(palette.getTextPrimary());
        navScheduleBtn.setText(context.tr("nav.doc.schedule"));
        navAppointmentsBtn.setText(context.tr("nav.doc.appointments"));
        navPatientsBtn.setText(context.tr("nav.doc.patients"));
        navPrescriptionsBtn.setText(context.tr("nav.doc.prescriptions"));
        UiComponents.styleSecondaryButton(navScheduleBtn, palette);
        UiComponents.styleSecondaryButton(navAppointmentsBtn, palette);
        UiComponents.styleSecondaryButton(navPatientsBtn, palette);
        UiComponents.styleTealButton(navPrescriptionsBtn, palette);

        VBox builtChart = UiComponents.chartCard(
                context.tr("doctor.dash.chartApptStatus"),
                apptPieChart.getData().isEmpty()
                        ? HealthcareCards.illustratedEmptyState(ImageAssetManager.ILL_APPOINTMENTS,
                        context.tr("doctor.dash.chartApptStatus"),
                        context.tr("doctor.empty.appointments"), palette)
                        : apptPieChart,
                palette);
        chartWrapper.getChildren().setAll(builtChart.getChildren());
        UiComponents.styleCard(chartWrapper, palette);

        UiComponents.styleCard(scheduleCard, palette);
        scheduleTitle.setText(context.tr("doctor.schedule"));
        scheduleTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getTeal()));
        scheduleTitle.setGraphicTextGap(8);
        scheduleTitle.setFont(UiStyles.FONT_SUBTITLE);
        scheduleTitle.setTextFill(palette.getTextPrimary());
        scheduleValue.setFont(UiStyles.FONT_BODY);
        scheduleValue.setTextFill(palette.getTextSecondary());
        completionLabel.setFont(UiStyles.FONT_SMALL);
        completionLabel.setTextFill(palette.getTextSecondary());

        UiComponents.styleCard(apptsCard, palette);
        apptsTitle.setText(context.tr("doctor.table.appointments"));
        apptsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getPrimary()));
        apptsTitle.setGraphicTextGap(8);
        apptsTitle.setFont(UiStyles.FONT_SUBTITLE);
        apptsTitle.setTextFill(palette.getTextPrimary());
        confirmBtn.setText(context.tr("doctor.confirmAppt"));
        completeBtn.setText(context.tr("doctor.completeAppt"));
        UiComponents.styleTealButton(confirmBtn, palette);
        UiComponents.stylePrimaryButton(completeBtn, palette);
        setupAppointmentColumns();
        apptsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("doctor.table.appointments"),
                context.tr("doctor.empty.appointments"), palette));
        UiComponents.configureResponsiveTable(apptsTable, palette);

        UiComponents.styleCard(rxCard, palette);
        rxTitle.setText(context.tr("doctor.table.prescriptions"));
        rxTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getTeal()));
        rxTitle.setGraphicTextGap(8);
        rxTitle.setFont(UiStyles.FONT_SUBTITLE);
        rxTitle.setTextFill(palette.getTextPrimary());
        setupPrescriptionColumns();
        rxTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_ANTIBIOTIC, context.tr("doctor.table.prescriptions"),
                context.tr("doctor.empty.prescriptions"), palette));
        UiComponents.configureResponsiveTable(rxTable, palette);
    }

    public FlowPane getStatsRowForTest() {
        return statsRow;
    }

    public TableView<Appointment> getApptsTableForTest() {
        return apptsTable;
    }

    public TableView<Prescription> getRxTableForTest() {
        return rxTable;
    }
}
