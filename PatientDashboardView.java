package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DashboardController.PatientDashboardData;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.users.Patient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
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
 * Patient Dashboard displaying real stored appointments (resolved doctor names),
 * prescriptions, due reminders, pharmacy orders (resolved pharmacy names), visual charts,
 * quick navigation actions, and recent care activity.
 */
public class PatientDashboardView extends VBox {
    private final AppContext context;
    private final DashboardController controller;
    private final MainShellView shell;
    private final NavigationManager navigator;

    private final VBox heroCard = new VBox();
    private final Button refreshBtn = new Button();

    private final FlowPane statsRow = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);
    private final VBox networkContainer = new VBox();

    private final VBox quickActionsCard = new VBox(UiStyles.SPACE_SM);
    private final Label quickActionsTitle = new Label();
    private final Button quickBookBtn = new Button();
    private final Button quickMedBtn = new Button();
    private final Button quickRxBtn = new Button();
    private final Button quickPharmBtn = new Button();

    private final HBox insightsRow = new HBox(UiStyles.SPACE_MD);
    private final VBox chartWrapper = new VBox(UiStyles.SPACE_SM);
    private final PieChart careChart = new PieChart();
    private final VBox activityCard = new VBox(UiStyles.SPACE_SM);
    private final Label activityTitle = new Label();
    private final ProgressBar completionProgress = new ProgressBar(0);
    private final Label progressLabel = new Label();
    private final ListView<String> recentActivityList = new ListView<>();

    private final VBox appointmentsCard = new VBox(UiStyles.SPACE_SM);
    private final Label apptsTitle = new Label();
    private final TableView<Appointment> appointmentsTable = new TableView<>();

    private final VBox remindersCard = new VBox(UiStyles.SPACE_SM);
    private final Label rxTitle = new Label();
    private final ListView<MedicationReminder> remindersList = new ListView<>();

    private final VBox ordersCard = new VBox(UiStyles.SPACE_SM);
    private final Label ordersTitle = new Label();
    private final TableView<Order> ordersTable = new TableView<>();
    private final Map<Integer, String> reminderItemLabels = new HashMap<>();
    private PatientDashboardData latestData;

    public PatientDashboardView(AppContext context, DashboardController controller, MainShellView shell) {
        this(context, controller, shell, null);
    }

    public PatientDashboardView(AppContext context, DashboardController controller,
                                MainShellView shell, NavigationManager navigator) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        this.navigator = navigator;
        setSpacing(UiStyles.SPACE_MD);

        buildHeroCard();
        buildQuickActionsCard();
        buildInsightsRow();
        buildTables();

        getChildren().addAll(
                heroCard,
                statsRow,
                quickActionsCard,
                networkContainer,
                insightsRow,
                appointmentsCard,
                remindersCard,
                ordersCard
        );
        refreshData();
    }

    private void buildHeroCard() {
        refreshBtn.setOnAction(e -> refreshData());
    }

    private void buildQuickActionsCard() {
        quickBookBtn.setOnAction(e -> navigate(ScreenId.PATIENT_APPOINTMENTS));
        quickMedBtn.setOnAction(e -> navigate(ScreenId.PATIENT_MEDICINES));
        quickRxBtn.setOnAction(e -> navigate(ScreenId.PATIENT_PRESCRIPTIONS));
        quickPharmBtn.setOnAction(e -> navigate(ScreenId.PATIENT_PHARMACY));

        boolean hasNav = navigator != null;
        quickActionsCard.setVisible(hasNav);
        quickActionsCard.setManaged(hasNav);

        FlowPane buttons = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                quickBookBtn, quickMedBtn, quickRxBtn, quickPharmBtn);
        quickActionsCard.getChildren().addAll(quickActionsTitle, buttons);
    }

    private void navigate(ScreenId target) {
        if (navigator != null) {
            navigator.navigateTo(target);
        }
    }

    private void buildInsightsRow() {
        careChart.setLabelsVisible(true);
        careChart.setLegendVisible(true);
        careChart.setPrefHeight(230);
        HBox.setHgrow(chartWrapper, Priority.ALWAYS);

        completionProgress.setMaxWidth(Double.MAX_VALUE);
        recentActivityList.setPrefHeight(165);
        activityCard.getChildren().addAll(activityTitle, progressLabel, completionProgress, recentActivityList);
        HBox.setHgrow(activityCard, Priority.ALWAYS);

        insightsRow.getChildren().addAll(chartWrapper, activityCard);
    }

    private void buildTables() {
        setupAppointmentsColumns();
        setupOrdersColumns();

        remindersList.setPrefHeight(150);
        appointmentsCard.getChildren().addAll(apptsTitle, appointmentsTable);
        remindersCard.getChildren().addAll(rxTitle, remindersList);
        ordersCard.getChildren().addAll(ordersTitle, ordersTable);
    }

    @SuppressWarnings("unchecked")
    private void setupAppointmentsColumns() {
        TableColumn<Appointment, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAppointmentId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Appointment, String> doctorCol = new TableColumn<>(context.tr("col.doctor"));
        doctorCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveDoctorNameForPatient(c.getValue().getDoctorId())));

        TableColumn<Appointment, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().toString()));

        TableColumn<Appointment, String> timeCol = new TableColumn<>(context.tr("col.time"));
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTime().toString()));

        TableColumn<Appointment, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        statusCol.setCellFactory(col -> createStatusBadgeCell());

        TableColumn<Appointment, String> notesCol = new TableColumn<>(context.tr("col.notes"));
        notesCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNotes()));

        appointmentsTable.getColumns().setAll(idCol, doctorCol, dateCol, timeCol, statusCol, notesCol);
    }

    @SuppressWarnings("unchecked")
    private void setupOrdersColumns() {
        TableColumn<Order, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getOrderId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Order, String> pharmCol = new TableColumn<>(context.tr("col.pharmacy"));
        pharmCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolvePharmacyName(c.getValue().getPharmacyId())));

        TableColumn<Order, String> totalCol = new TableColumn<>(context.tr("col.total"));
        totalCol.setCellValueFactory(c -> new SimpleStringProperty("$" + c.getValue().getTotalAmount()));

        TableColumn<Order, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        statusCol.setCellFactory(col -> createStatusBadgeCell());

        TableColumn<Order, String> paymentCol = new TableColumn<>(context.tr("col.payment"));
        paymentCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isPaid() ? "PAID" : "UNPAID"));
        paymentCol.setCellFactory(col -> createStatusBadgeCell());

        ordersTable.getColumns().setAll(idCol, pharmCol, totalCol, statusCol, paymentCol);
    }

    private <T> TableCell<T, String> createStatusBadgeCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isBlank()) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                ThemePalette palette = context.getPalette();
                setText(null);
                setGraphic(UiComponents.statusBadge(item, UiComponents.toneForStatus(item), palette));
            }
        };
    }

    public final void refreshData() {
        latestData = controller.loadPatientDashboard();
        ThemePalette palette = context.getPalette();

        updateInsights(latestData, palette);

        reminderItemLabels.clear();
        for (Prescription rx : latestData.prescriptions()) {
            for (PrescriptionItem item : rx.getItems()) {
                reminderItemLabels.put(item.getItemId(),
                        controller.resolveMedicineName(item.getMedicineId())
                                + " (" + item.getDosage() + " • " + item.getFrequency() + ")");
            }
        }

        appointmentsTable.setItems(FXCollections.observableArrayList(latestData.appointments()));
        remindersList.setItems(FXCollections.observableArrayList(latestData.dueReminders()));
        ordersTable.setItems(FXCollections.observableArrayList(latestData.orders()));
        applyThemeAndText();
    }

    private void renderLocalizedStatsAndChart(PatientDashboardData data, ThemePalette palette) {
        Patient patient = data.patient();
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleTealButton(refreshBtn, palette);
        String subtitle = patient.getEmail() + "  |  " + patient.getPhone()
                + (patient.getAddress() != null && !patient.getAddress().isBlank()
                ? "  |  " + patient.getAddress() : "");
        heroCard.getChildren().setAll(HealthcareCards.heroBanner(
                context.tr("dash.welcomePrefix") + patient.getName(),
                subtitle,
                context.tr("hero.patient.badge"),
                ImageAssetManager.ILL_PATIENT_CARE,
                List.of(refreshBtn),
                palette
        ));
        networkContainer.getChildren().setAll(HealthcareCards.hospitalNetworkCard(
                controller.getAvailableDoctors(), null, null, context.getLanguage(), palette));

        statsRow.getChildren().setAll(
                UiComponents.statCard(context.tr("patient.stat.appointments"),
                        String.valueOf(data.appointments().size()),
                        AppIcons.IconType.CALENDAR, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("patient.stat.prescriptions"),
                        String.valueOf(data.prescriptions().size()),
                        AppIcons.IconType.PRESCRIPTION, palette.getTeal(), palette),
                UiComponents.statCard(context.tr("patient.stat.dueReminders"),
                        String.valueOf(data.dueReminders().size()),
                        AppIcons.IconType.HEART_PULSE, palette.getWarning(), palette),
                UiComponents.statCard(context.tr("patient.stat.orders"),
                        String.valueOf(data.orders().size()),
                        AppIcons.IconType.CART, palette.getSuccess(), palette)
        );

        int appts = data.appointments().size();
        int rxs = data.prescriptions().size();
        int reminders = data.dueReminders().size();
        int orders = data.orders().size();

        careChart.getData().clear();
        if (appts + rxs + reminders + orders > 0) {
            List<PieChart.Data> slices = new ArrayList<>();
            if (appts > 0) {
                slices.add(new PieChart.Data(context.tr("patient.stat.appointments") + " (" + appts + ")", appts));
            }
            if (rxs > 0) {
                slices.add(new PieChart.Data(context.tr("patient.stat.prescriptions") + " (" + rxs + ")", rxs));
            }
            if (reminders > 0) {
                slices.add(new PieChart.Data(context.tr("patient.stat.dueReminders") + " (" + reminders + ")", reminders));
            }
            if (orders > 0) {
                slices.add(new PieChart.Data(context.tr("patient.stat.orders") + " (" + orders + ")", orders));
            }
            careChart.getData().setAll(slices);
        }

        long completedOrders = data.orders().stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED).count();
        long completedAppts = data.appointments().stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
        int totalTracked = data.orders().size() + data.appointments().size();
        double ratio = totalTracked == 0 ? 0.0 : (double) (completedOrders + completedAppts) / totalTracked;
        completionProgress.setProgress(ratio);
        int pct = (int) Math.round(ratio * 100.0);
        progressLabel.setText(context.tr("doctor.stat.completed") + ": "
                + (completedOrders + completedAppts) + " / " + totalTracked + " (" + pct + "%)");
    }

    private void updateInsights(PatientDashboardData data, ThemePalette palette) {
        renderLocalizedStatsAndChart(data, palette);

        List<String> activityLines = new ArrayList<>();
        for (Appointment a : data.appointments()) {
            activityLines.add(a.getDate() + " " + a.getTime() + "  •  "
                    + controller.resolveDoctorNameForPatient(a.getDoctorId())
                    + " [" + a.getStatus().name() + "]");
        }
        for (Prescription rx : data.prescriptions()) {
            activityLines.add(rx.getPrescriptionDate() + "  •  Rx #" + rx.getPrescriptionId()
                    + " (" + controller.resolveDoctorNameForPatient(rx.getDoctorId()) + ") ["
                    + controller.resolvePrescriptionStatus(rx) + "]");
        }
        for (Order o : data.orders()) {
            activityLines.add(o.getOrderDate().toLocalDate() + "  •  "
                    + controller.resolvePharmacyName(o.getPharmacyId())
                    + " ($" + o.getTotalAmount() + ") [" + o.getStatus().name() + "]");
        }
        if (activityLines.size() > 8) {
            activityLines = activityLines.subList(0, 8);
        }
        recentActivityList.setItems(FXCollections.observableArrayList(activityLines));
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        if (shell != null) {
            shell.clearNotification();
        }
        if (latestData != null) {
            renderLocalizedStatsAndChart(latestData, palette);
        }

        UiComponents.styleCard(quickActionsCard, palette);
        quickActionsTitle.setText(context.tr("dash.quickActions"));
        quickActionsTitle.setFont(UiStyles.FONT_SUBTITLE);
        quickActionsTitle.setTextFill(palette.getTextPrimary());

        quickBookBtn.setText(context.tr("patient.dash.quickBook"));
        quickBookBtn.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 15, palette.getTextOnDark()));
        quickBookBtn.setGraphicTextGap(8);
        UiComponents.stylePrimaryButton(quickBookBtn, palette);

        quickMedBtn.setText(context.tr("patient.dash.quickMed"));
        quickMedBtn.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 15, palette.getTextOnDark()));
        quickMedBtn.setGraphicTextGap(8);
        UiComponents.styleTealButton(quickMedBtn, palette);

        quickRxBtn.setText(context.tr("patient.dash.quickRx"));
        quickRxBtn.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 15, palette.getTextPrimary()));
        quickRxBtn.setGraphicTextGap(8);
        UiComponents.styleSecondaryButton(quickRxBtn, palette);

        quickPharmBtn.setText(context.tr("patient.dash.quickPharm"));
        quickPharmBtn.setGraphic(AppIcons.icon(AppIcons.IconType.PHARMACY, 15, palette.getTextPrimary()));
        quickPharmBtn.setGraphicTextGap(8);
        UiComponents.styleSecondaryButton(quickPharmBtn, palette);

        VBox builtChart = UiComponents.chartCard(
                context.tr("patient.dash.chartSummary"),
                careChart.getData().isEmpty()
                        ? HealthcareCards.illustratedEmptyState(ImageAssetManager.ILL_MEDICAL_RECORDS,
                        context.tr("patient.dash.chartSummary"), context.tr("common.noData"), palette)
                        : careChart,
                palette);
        chartWrapper.getChildren().setAll(builtChart.getChildren());
        UiComponents.styleCard(chartWrapper, palette);

        UiComponents.styleCard(activityCard, palette);
        activityTitle.setText(context.tr("patient.dash.recentActivity"));
        activityTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CHECK_CIRCLE, 16, palette.getTeal()));
        activityTitle.setGraphicTextGap(8);
        activityTitle.setFont(UiStyles.FONT_SUBTITLE);
        activityTitle.setTextFill(palette.getTextPrimary());
        progressLabel.setFont(UiStyles.FONT_SMALL);
        progressLabel.setTextFill(palette.getTextSecondary());
        recentActivityList.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PATIENT_CARE, context.tr("patient.dash.recentActivity"),
                context.tr("patient.dash.noActivity"), palette));

        UiComponents.styleCard(appointmentsCard, palette);
        apptsTitle.setText(context.tr("patient.table.appointments"));
        apptsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getPrimary()));
        apptsTitle.setGraphicTextGap(8);
        apptsTitle.setFont(UiStyles.FONT_SUBTITLE);
        apptsTitle.setTextFill(palette.getTextPrimary());
        setupAppointmentsColumns();
        appointmentsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("patient.table.appointments"),
                context.tr("patient.dash.emptyAppointments"), palette));
        UiComponents.configureResponsiveTable(appointmentsTable, palette);

        UiComponents.styleCard(remindersCard, palette);
        rxTitle.setText(context.tr("patient.table.prescriptions"));
        rxTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getTeal()));
        rxTitle.setGraphicTextGap(8);
        rxTitle.setFont(UiStyles.FONT_SUBTITLE);
        rxTitle.setTextFill(palette.getTextPrimary());
        remindersList.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_CARDIO, context.tr("patient.stat.dueReminders"),
                context.tr("patient.dash.emptyReminders"), palette));
        remindersList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(MedicationReminder r, boolean empty) {
                super.updateItem(r, empty);
                if (empty || r == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    String itemText = reminderItemLabels.getOrDefault(
                            r.getPrescriptionItemId(), "Item #" + r.getPrescriptionItemId());
                    setText(r.getReminderTime() + "  •  " + itemText);
                    setTextFill(palette.getTextPrimary());
                }
            }
        });

        UiComponents.styleCard(ordersCard, palette);
        ordersTitle.setText(context.tr("patient.table.orders"));
        ordersTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PHARMACY, 16, palette.getPrimary()));
        ordersTitle.setGraphicTextGap(8);
        ordersTitle.setFont(UiStyles.FONT_SUBTITLE);
        ordersTitle.setTextFill(palette.getTextPrimary());
        setupOrdersColumns();
        ordersTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PHARMACY_DELIVERY, context.tr("patient.table.orders"),
                context.tr("patient.dash.emptyOrders"), palette));
        UiComponents.configureResponsiveTable(ordersTable, palette);
    }

    public FlowPane getStatsRowForTest() {
        return statsRow;
    }

    public TableView<Appointment> getAppointmentsTableForTest() {
        return appointmentsTable;
    }

    public TableView<Order> getOrdersTableForTest() {
        return ordersTable;
    }

    public ListView<MedicationReminder> getRemindersListForTest() {
        return remindersList;
    }
}
