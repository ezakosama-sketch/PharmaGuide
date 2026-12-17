package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.services.AdminAnalyticsService.PharmacySummaryRow;
import com.pharmaguide360.services.AdminAnalyticsService.TopMedicineRow;
import com.pharmaguide360.users.UserRole;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator Reports & Analytics screen presenting verified counts, date-filtered activity,
 * native JavaFX charts, pharmacy inventory/revenue summaries, and top ordered medicines.
 */
public class AdminReportsView extends VBox {
    private record BreakdownRow(String category, String metric, String value) {
    }

    private final AppContext context;
    private final AdminGovernanceController controller;

    private final VBox bannerContainer = new VBox();
    private final VBox filterCard = new VBox(UiStyles.SPACE_SM);
    private final Label titleLabel = new Label();
    private final Label fromLabel = new Label();
    private final DatePicker fromPicker = new DatePicker();
    private final Label toLabel = new Label();
    private final DatePicker toPicker = new DatePicker();
    private final Button applyBtn = new Button();
    private final Button clearBtn = new Button();
    private final Button refreshBtn = new Button();
    private final FlowPane summaryStatsRow = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);

    private final VBox breakdownCard = new VBox(UiStyles.SPACE_SM);
    private final Label breakdownTitle = new Label();
    private final Label revenueNoteLabel = new Label();
    private final TableView<BreakdownRow> breakdownTable = new TableView<>();
    private final CategoryAxis xAxis = new CategoryAxis();
    private final NumberAxis yAxis = new NumberAxis();
    private final BarChart<String, Number> activityChart = new BarChart<>(xAxis, yAxis);
    private final CategoryAxis trendXAxis = new CategoryAxis();
    private final NumberAxis trendYAxis = new NumberAxis();
    private final LineChart<String, Number> trendChart = new LineChart<>(trendXAxis, trendYAxis);
    private final HBox reportChartsRow = new HBox(UiStyles.SPACE_MD);

    private final VBox pharmacyCard = new VBox(UiStyles.SPACE_SM);
    private final Label pharmacyTitle = new Label();
    private final TableView<PharmacySummaryRow> pharmacyTable = new TableView<>();

    private final VBox topMedsCard = new VBox(UiStyles.SPACE_SM);
    private final Label topMedsTitle = new Label();
    private final TableView<TopMedicineRow> topMedsTable = new TableView<>();

    private AnalyticsSnapshot latestSnapshot;

    public AdminReportsView(AppContext context, AdminGovernanceController controller) {
        this.context = context;
        this.controller = controller;
        setSpacing(UiStyles.SPACE_MD);

        buildFilterCard();
        buildBreakdownCard();
        buildPharmacyCard();
        buildTopMedsCard();

        getChildren().addAll(bannerContainer, filterCard, summaryStatsRow, breakdownCard, pharmacyCard, topMedsCard);
        refreshReport();
    }

    private void buildFilterCard() {
        applyBtn.setOnAction(e -> refreshReport());
        clearBtn.setOnAction(e -> {
            fromPicker.setValue(null);
            toPicker.setValue(null);
            refreshReport();
        });
        refreshBtn.setOnAction(e -> refreshReport());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, titleLabel, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                fromLabel, fromPicker, toLabel, toPicker, applyBtn, clearBtn);
        controls.setAlignment(Pos.CENTER_LEFT);
        filterCard.getChildren().addAll(header, controls);
    }

    private void buildBreakdownCard() {
        revenueNoteLabel.setWrapText(true);
        activityChart.setAnimated(false);
        activityChart.setLegendVisible(false);
        activityChart.setPrefHeight(240);
        activityChart.setMinHeight(200);
        HBox.setHgrow(activityChart, Priority.ALWAYS);

        trendChart.setAnimated(false);
        trendChart.setLegendVisible(true);
        trendChart.setPrefHeight(240);
        trendChart.setMinHeight(200);
        HBox.setHgrow(trendChart, Priority.ALWAYS);

        reportChartsRow.getChildren().setAll(activityChart, trendChart);
        breakdownCard.getChildren().addAll(breakdownTitle, revenueNoteLabel, breakdownTable, reportChartsRow);
    }

    private void buildPharmacyCard() {
        pharmacyCard.getChildren().addAll(pharmacyTitle, pharmacyTable);
    }

    private void buildTopMedsCard() {
        topMedsCard.getChildren().addAll(topMedsTitle, topMedsTable);
    }

    public final void refreshReport() {
        try {
            latestSnapshot = controller.loadAnalytics(fromPicker.getValue(), toPicker.getValue());
        } catch (RuntimeException ex) {
            applyThemeAndText();
            revenueNoteLabel.setText(ex.getMessage());
            revenueNoteLabel.setTextFill(context.getPalette().getDanger());
            return;
        }
        applyThemeAndText();
    }

    private void renderSnapshot(AnalyticsSnapshot snap, ThemePalette palette) {
        summaryStatsRow.getChildren().setAll(
                UiComponents.statCard(context.tr("admin.stat.users"),
                        String.valueOf(snap.totalUsers()), AppIcons.IconType.USERS, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("admin.stat.activeUsers"),
                        String.valueOf(snap.activeUsers()), AppIcons.IconType.CHECK_CIRCLE, palette.getSuccess(), palette),
                UiComponents.statCard(context.tr("admin.stat.appointments"),
                        String.valueOf(snap.totalAppointments()), AppIcons.IconType.CALENDAR, palette.getInfo(), palette),
                UiComponents.statCard(context.tr("admin.stat.prescriptions"),
                        String.valueOf(snap.totalPrescriptions()), AppIcons.IconType.PRESCRIPTION, palette.getTeal(), palette),
                UiComponents.statCard(context.tr("admin.stat.orders"),
                        String.valueOf(snap.totalOrders()), AppIcons.IconType.ORDERS, palette.getInfo(), palette),
                UiComponents.statCard(context.tr("admin.stat.revenue"),
                        snap.paidOrdersCount() > 0 ? "$" + snap.totalPaidRevenue() : "$0.00",
                        AppIcons.IconType.CHART, palette.getSuccess(), palette)
        );

        revenueNoteLabel.setTextFill(palette.getTextSecondary());
        revenueNoteLabel.setText(snap.paidOrdersCount() > 0
                ? context.tr("admin.stat.revenue") + ": $" + snap.totalPaidRevenue()
                        + " (" + snap.paidOrdersCount() + " " + context.tr("adm.reports.paidSuffix") + ")"
                : context.tr("adm.reports.noPaidRevenue"));

        List<BreakdownRow> rows = new ArrayList<>();
        for (UserRole role : UserRole.values()) {
            rows.add(new BreakdownRow(context.tr("col.role"), context.tr("role." + role.name()),
                    String.valueOf(snap.usersByRole().getOrDefault(role, 0))));
        }
        rows.add(new BreakdownRow(context.tr("col.active"), context.tr("common.active"),
                String.valueOf(snap.activeUsers())));
        rows.add(new BreakdownRow(context.tr("col.active"), context.tr("common.inactive"),
                String.valueOf(snap.inactiveUsers())));
        for (AppointmentStatus status : AppointmentStatus.values()) {
            rows.add(new BreakdownRow(context.tr("admin.stat.appointments"), status.name(),
                    String.valueOf(snap.appointmentsByStatus().getOrDefault(status, 0))));
        }
        for (Map.Entry<LocalDate, Integer> dateEntry : snap.appointmentsByDate().entrySet()) {
            rows.add(new BreakdownRow(context.tr("adm.reports.apptSeries") + " (" + context.tr("col.date") + ")",
                    dateEntry.getKey().toString(),
                    String.valueOf(dateEntry.getValue())));
        }
        for (Map.Entry<LocalDate, Integer> dateEntry : snap.ordersByDate().entrySet()) {
            rows.add(new BreakdownRow(context.tr("adm.reports.orderSeries") + " (" + context.tr("col.date") + ")",
                    dateEntry.getKey().toString(),
                    String.valueOf(dateEntry.getValue())));
        }
        rows.add(new BreakdownRow(context.tr("admin.stat.prescriptions"), context.tr("col.items"),
                String.valueOf(snap.totalPrescriptionItems())));
        for (OrderStatus status : OrderStatus.values()) {
            rows.add(new BreakdownRow(context.tr("admin.stat.orders"), status.name(),
                    String.valueOf(snap.ordersByStatus().getOrDefault(status, 0))));
        }

        setupBreakdownColumns();
        breakdownTable.setItems(FXCollections.observableArrayList(rows));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.getData().add(new XYChart.Data<>(context.tr("adm.reports.chart.users"), snap.totalUsers()));
        series.getData().add(new XYChart.Data<>(context.tr("adm.reports.chart.doctors"),
                snap.usersByRole().getOrDefault(UserRole.DOCTOR, 0)));
        series.getData().add(new XYChart.Data<>(context.tr("adm.reports.chart.patients"),
                snap.usersByRole().getOrDefault(UserRole.PATIENT, 0)));
        series.getData().add(new XYChart.Data<>(context.tr("adm.reports.chart.appts"), snap.totalAppointments()));
        series.getData().add(new XYChart.Data<>(context.tr("adm.reports.chart.rx"), snap.totalPrescriptions()));
        series.getData().add(new XYChart.Data<>(context.tr("adm.reports.chart.orders"), snap.totalOrders()));
        activityChart.getData().setAll(List.of(series));

        Set<LocalDate> allDates = new TreeSet<>();
        allDates.addAll(snap.appointmentsByDate().keySet());
        allDates.addAll(snap.ordersByDate().keySet());

        XYChart.Series<String, Number> apptTrendSeries = new XYChart.Series<>();
        apptTrendSeries.setName(context.tr("adm.reports.apptSeries"));
        XYChart.Series<String, Number> orderTrendSeries = new XYChart.Series<>();
        orderTrendSeries.setName(context.tr("adm.reports.orderSeries"));
        for (LocalDate d : allDates) {
            String dateStr = d.toString();
            apptTrendSeries.getData().add(
                    new XYChart.Data<>(dateStr, snap.appointmentsByDate().getOrDefault(d, 0)));
            orderTrendSeries.getData().add(
                    new XYChart.Data<>(dateStr, snap.ordersByDate().getOrDefault(d, 0)));
        }
        trendChart.getData().setAll(List.of(apptTrendSeries, orderTrendSeries));
        trendChart.setTitle(context.tr("adm.reports.activityTrend"));

        setupPharmacyColumns();
        pharmacyTable.setItems(FXCollections.observableArrayList(snap.pharmacySummaries()));

        setupTopMedicineColumns();
        topMedsTable.setItems(FXCollections.observableArrayList(snap.topMedicines()));
    }

    @SuppressWarnings("unchecked")
    private void setupBreakdownColumns() {
        TableColumn<BreakdownRow, String> catCol = new TableColumn<>(context.tr("col.role"));
        catCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().category()));

        TableColumn<BreakdownRow, String> metricCol = new TableColumn<>(context.tr("col.name"));
        metricCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().metric()));

        TableColumn<BreakdownRow, String> valCol = new TableColumn<>(context.tr("col.total"));
        valCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().value()));

        breakdownTable.getColumns().setAll(catCol, metricCol, valCol);
    }

    @SuppressWarnings("unchecked")
    private void setupPharmacyColumns() {
        TableColumn<PharmacySummaryRow, String> nameCol = new TableColumn<>(context.tr("col.pharmacy"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().pharmacyName()));

        TableColumn<PharmacySummaryRow, String> activeCol = new TableColumn<>(context.tr("col.active"));
        activeCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr(c.getValue().active() ? "common.active" : "common.inactive")));

        TableColumn<PharmacySummaryRow, Integer> invCol = new TableColumn<>(context.tr("col.items"));
        invCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().inventoryLines()));

        TableColumn<PharmacySummaryRow, Integer> lowCol = new TableColumn<>(context.tr("admin.stat.lowStock"));
        lowCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().lowStockCount()));

        TableColumn<PharmacySummaryRow, Integer> ordCol = new TableColumn<>(context.tr("admin.stat.orders"));
        ordCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().orderCount()));

        TableColumn<PharmacySummaryRow, String> revCol = new TableColumn<>(context.tr("admin.stat.revenue"));
        revCol.setCellValueFactory(c -> new SimpleStringProperty("$" + c.getValue().paidRevenue()));

        pharmacyTable.getColumns().setAll(nameCol, activeCol, invCol, lowCol, ordCol, revCol);
    }

    @SuppressWarnings("unchecked")
    private void setupTopMedicineColumns() {
        TableColumn<TopMedicineRow, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().medicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<TopMedicineRow, String> nameCol = new TableColumn<>(context.tr("col.medicine"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().medicineName()));

        TableColumn<TopMedicineRow, Integer> unitsCol = new TableColumn<>(context.tr("col.quantity"));
        unitsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().totalUnitsOrdered()));

        TableColumn<TopMedicineRow, Integer> ordersCol = new TableColumn<>(context.tr("admin.stat.orders"));
        ordersCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().orderCount()));

        topMedsTable.getColumns().setAll(idCol, nameCol, unitsCol, ordersCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.reports"),
                context.tr("adm.reports.activityTrend"),
                AppIcons.IconType.CHART,
                ImageAssetManager.HOSP_MEDICAL_CENTER,
                context.tr("hero.admin.badge"),
                BadgeTone.TEAL,
                palette
        ));
        UiComponents.styleCard(filterCard, palette);
        filterCard.setBorder(UiStyles.accentTopBorder(palette.getPrimary(), palette.getBorder(), UiStyles.RADIUS_MD));
        titleLabel.setText(context.tr("adm.reports.title"));
        titleLabel.setGraphic(AppIcons.icon(AppIcons.IconType.CHART, 16, palette.getPrimary()));
        titleLabel.setGraphicTextGap(8);
        titleLabel.setFont(UiStyles.FONT_SUBTITLE);
        titleLabel.setTextFill(palette.getTextPrimary());
        fromLabel.setText(context.tr("adm.reports.fromDate"));
        toLabel.setText(context.tr("adm.reports.toDate"));
        fromLabel.setFont(UiStyles.FONT_BODY_BOLD);
        toLabel.setFont(UiStyles.FONT_BODY_BOLD);
        fromLabel.setTextFill(palette.getTextSecondary());
        toLabel.setTextFill(palette.getTextSecondary());
        UiComponents.styleDatePicker(fromPicker, palette);
        UiComponents.styleDatePicker(toPicker, palette);
        applyBtn.setText(context.tr("adm.reports.applyFilter"));
        clearBtn.setText(context.tr("adm.reports.clearFilter"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleTealButton(applyBtn, palette);
        UiComponents.styleSecondaryButton(clearBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);

        UiComponents.styleCard(breakdownCard, palette);
        breakdownTitle.setText(context.tr("adm.reports.distribution"));
        breakdownTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CHART, 16, palette.getTeal()));
        breakdownTitle.setGraphicTextGap(8);
        breakdownTitle.setFont(UiStyles.FONT_SUBTITLE);
        breakdownTitle.setTextFill(palette.getTextPrimary());
        revenueNoteLabel.setFont(UiStyles.FONT_BODY);
        revenueNoteLabel.setTextFill(palette.getTextSecondary());
        setupBreakdownColumns();
        breakdownTable.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.CHART, context.tr("adm.reports.distribution"),
                context.tr("common.noData"), palette));
        if (latestSnapshot != null) {
            renderSnapshot(latestSnapshot, palette);
        }
        UiComponents.configureResponsiveTable(breakdownTable, 3, 8, palette);

        UiComponents.styleCard(pharmacyCard, palette);
        pharmacyTitle.setText(context.tr("adm.reports.pharmacySummary"));
        pharmacyTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PHARMACY, 16, palette.getPrimary()));
        pharmacyTitle.setGraphicTextGap(8);
        pharmacyTitle.setFont(UiStyles.FONT_SUBTITLE);
        pharmacyTitle.setTextFill(palette.getTextPrimary());
        setupPharmacyColumns();
        pharmacyTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.PHARM_SHIFA, context.tr("adm.reports.pharmacySummary"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(pharmacyTable, palette);

        UiComponents.styleCard(topMedsCard, palette);
        topMedsTitle.setText(context.tr("adm.reports.topMedicines"));
        topMedsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getTeal()));
        topMedsTitle.setGraphicTextGap(8);
        topMedsTitle.setFont(UiStyles.FONT_SUBTITLE);
        topMedsTitle.setTextFill(palette.getTextPrimary());
        setupTopMedicineColumns();
        topMedsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_CARDIO, context.tr("adm.reports.topMedicines"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(topMedsTable, palette);
    }

    public BarChart<String, Number> getActivityChartForTest() {
        return activityChart;
    }

    public LineChart<String, Number> getTrendChartForTest() {
        return trendChart;
    }

    public TableView<PharmacySummaryRow> getPharmacyTableForTest() {
        return pharmacyTable;
    }

    public TableView<TopMedicineRow> getTopMedsTableForTest() {
        return topMedsTable;
    }
}
