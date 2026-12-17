package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DashboardController.AdminDashboardData;
import com.pharmaguide360.gui.controllers.DashboardController.LowStockRow;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.util.ArrayList;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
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
 * Administrator Dashboard displaying live system statistics across all domains,
 * interactive charts, quick navigation cards, searchable user directory, low-stock
 * alerts, and recent administrative audit activity.
 */
public class AdminDashboardView extends VBox {
    private final AppContext context;
    private final DashboardController controller;
    private final MainShellView shell;
    private final NavigationManager navigator;

    private final VBox heroCard = new VBox();
    private final Button refreshBtn = new Button();

    private final FlowPane statsRow = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);

    private final VBox quickNavCard = new VBox(UiStyles.SPACE_SM);
    private final Label quickNavTitle = new Label();
    private final Button navUsersBtn = new Button();
    private final Button navDoctorsBtn = new Button();
    private final Button navPharmaciesBtn = new Button();
    private final Button navMedicinesBtn = new Button();
    private final Button navInventoryBtn = new Button();
    private final Button navOrdersBtn = new Button();
    private final Button navRulesBtn = new Button();
    private final Button navReportsBtn = new Button();
    private final Button navAuditBtn = new Button();
    private final Button navSystemBtn = new Button();

    private final HBox chartsRow = new HBox(UiStyles.SPACE_MD);
    private final VBox usersChartCard = new VBox(UiStyles.SPACE_SM);
    private final PieChart usersPieChart = new PieChart();
    private final VBox ordersChartCard = new VBox(UiStyles.SPACE_SM);
    private final PieChart ordersPieChart = new PieChart();

    private final VBox usersCard = new VBox(UiStyles.SPACE_SM);
    private final Label usersTitle = new Label();
    private final TextField userSearchField = new TextField();
    private final Button searchBtn = new Button();
    private final TableView<User> usersTable = new TableView<>();

    private final VBox lowStockCard = new VBox(UiStyles.SPACE_SM);
    private final Label lowStockTitle = new Label();
    private final TableView<LowStockRow> lowStockTable = new TableView<>();

    private final VBox auditCard = new VBox(UiStyles.SPACE_SM);
    private final Label auditTitle = new Label();
    private final TableView<AuditEntry> auditTable = new TableView<>();

    private AnalyticsSnapshot latestStats;
    private int latestLowStockCount;

    public AdminDashboardView(AppContext context, DashboardController controller, MainShellView shell) {
        this(context, controller, shell, null);
    }

    public AdminDashboardView(AppContext context, DashboardController controller,
                              MainShellView shell, NavigationManager navigator) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        this.navigator = navigator;
        setSpacing(UiStyles.SPACE_MD);

        buildHeroCard();
        buildQuickNavCard();
        buildChartsRow();
        buildUsersCard();
        buildLowStockCard();
        buildAuditCard();

        getChildren().addAll(heroCard, statsRow, quickNavCard, chartsRow, usersCard, lowStockCard, auditCard);
        refreshData();
    }

    private void buildHeroCard() {
        refreshBtn.setOnAction(e -> refreshData());
    }

    private void buildQuickNavCard() {
        navUsersBtn.setOnAction(e -> navigate(ScreenId.ADMIN_USERS));
        navDoctorsBtn.setOnAction(e -> navigate(ScreenId.ADMIN_DOCTORS));
        navPharmaciesBtn.setOnAction(e -> navigate(ScreenId.ADMIN_PHARMACIES));
        navMedicinesBtn.setOnAction(e -> navigate(ScreenId.ADMIN_MEDICINES));
        navInventoryBtn.setOnAction(e -> navigate(ScreenId.ADMIN_INVENTORY));
        navOrdersBtn.setOnAction(e -> navigate(ScreenId.ADMIN_ORDERS));
        navRulesBtn.setOnAction(e -> navigate(ScreenId.ADMIN_RULES));
        navReportsBtn.setOnAction(e -> navigate(ScreenId.ADMIN_REPORTS));
        navAuditBtn.setOnAction(e -> navigate(ScreenId.ADMIN_AUDIT));
        navSystemBtn.setOnAction(e -> navigate(ScreenId.ADMIN_SYSTEM));

        boolean hasNav = navigator != null;
        quickNavCard.setVisible(hasNav);
        quickNavCard.setManaged(hasNav);

        FlowPane flow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                navUsersBtn, navDoctorsBtn, navPharmaciesBtn, navMedicinesBtn, navInventoryBtn,
                navOrdersBtn, navRulesBtn, navReportsBtn, navAuditBtn, navSystemBtn);
        quickNavCard.getChildren().addAll(quickNavTitle, flow);
    }

    private void navigate(ScreenId screenId) {
        if (navigator != null) {
            navigator.navigateTo(screenId);
        }
    }

    private void buildChartsRow() {
        usersPieChart.setPrefHeight(220);
        ordersPieChart.setPrefHeight(220);
        HBox.setHgrow(usersChartCard, Priority.ALWAYS);
        HBox.setHgrow(ordersChartCard, Priority.ALWAYS);
        chartsRow.getChildren().addAll(usersChartCard, ordersChartCard);
    }

    private void buildUsersCard() {
        searchBtn.setOnAction(e -> refreshData());
        userSearchField.setOnAction(e -> refreshData());
        HBox.setHgrow(userSearchField, Priority.ALWAYS);

        HBox filterBar = new HBox(UiStyles.SPACE_SM, userSearchField, searchBtn);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        usersCard.getChildren().addAll(usersTitle, filterBar, usersTable);
    }

    private void buildLowStockCard() {
        lowStockCard.getChildren().addAll(lowStockTitle, lowStockTable);
    }

    private void buildAuditCard() {
        auditCard.getChildren().addAll(auditTitle, auditTable);
    }

    public final void refreshData() {
        AdminDashboardData data = controller.loadAdminDashboard(userSearchField.getText());
        latestStats = controller.loadAdminExtendedStats();
        latestLowStockCount = data.lowStockRows().size();
        List<AuditEntry> recentAudit = controller.loadRecentAuditEntries(8);
        ThemePalette palette = context.getPalette();

        renderLocalizedStatsAndCharts(latestStats, latestLowStockCount, palette);

        setupUserColumns();
        usersTable.setItems(FXCollections.observableArrayList(data.users()));

        setupLowStockColumns();
        lowStockTable.setItems(FXCollections.observableArrayList(data.lowStockRows()));

        setupAuditColumns();
        auditTable.setItems(FXCollections.observableArrayList(recentAudit));

        applyThemeAndText();
    }

    private void renderLocalizedStatsAndCharts(AnalyticsSnapshot stats, int lowStockCount, ThemePalette palette) {
        User current = context.getSessionContext().getCurrentUser();
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleTealButton(refreshBtn, palette);
        String subtitle = (current != null ? current.getEmail() + "  |  " : "")
                + context.tr("admin.stat.users") + ": " + stats.totalUsers()
                + "  |  " + context.tr("admin.stat.orders") + ": " + stats.totalOrders()
                + "  |  " + context.tr("admin.stat.lowStock") + ": " + lowStockCount;
        heroCard.getChildren().setAll(HealthcareCards.heroBanner(
                context.tr("dash.welcomePrefix") + (current != null ? current.getName() : context.tr("role.ADMIN")),
                subtitle,
                context.tr("hero.admin.badge"),
                ImageAssetManager.HOSP_MEDICAL_CENTER,
                List.of(refreshBtn),
                palette
        ));

        statsRow.getChildren().setAll(
                UiComponents.statCard(context.tr("admin.stat.users"),
                        String.valueOf(stats.totalUsers()),
                        AppIcons.IconType.USERS, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("admin.stat.activeUsers"),
                        String.valueOf(stats.activeUsers()),
                        AppIcons.IconType.CHECK_CIRCLE, palette.getSuccess(), palette),
                UiComponents.statCard(context.tr("admin.stat.inactiveUsers"),
                        String.valueOf(stats.inactiveUsers()),
                        AppIcons.IconType.USERS, palette.getWarning(), palette),
                UiComponents.statCard(context.tr("admin.stat.patients"),
                        String.valueOf(stats.usersByRole().getOrDefault(UserRole.PATIENT, 0)),
                        AppIcons.IconType.HEART_PULSE, palette.getTeal(), palette),
                UiComponents.statCard(context.tr("admin.stat.doctors"),
                        String.valueOf(stats.usersByRole().getOrDefault(UserRole.DOCTOR, 0)),
                        AppIcons.IconType.DOCTOR, palette.getInfo(), palette),
                UiComponents.statCard(context.tr("admin.stat.pharmacies"),
                        String.valueOf(stats.totalPharmacies()),
                        AppIcons.IconType.PHARMACY, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("admin.stat.medicines"),
                        String.valueOf(stats.totalMedicines()),
                        AppIcons.IconType.MEDICINE, palette.getTeal(), palette),
                UiComponents.statCard(context.tr("admin.stat.appointments"),
                        String.valueOf(stats.totalAppointments()),
                        AppIcons.IconType.CALENDAR, palette.getInfo(), palette),
                UiComponents.statCard(context.tr("admin.stat.pendingAppts"),
                        String.valueOf(stats.appointmentsByStatus().getOrDefault(AppointmentStatus.PENDING, 0)),
                        AppIcons.IconType.CALENDAR, palette.getWarning(), palette),
                UiComponents.statCard(context.tr("admin.stat.prescriptions"),
                        String.valueOf(stats.totalPrescriptions()),
                        AppIcons.IconType.PRESCRIPTION, palette.getPrimary(), palette),
                UiComponents.statCard(context.tr("admin.stat.orders"),
                        String.valueOf(stats.totalOrders()),
                        AppIcons.IconType.ORDERS, palette.getInfo(), palette),
                UiComponents.statCard(context.tr("admin.stat.pendingOrders"),
                        String.valueOf(stats.ordersByStatus().getOrDefault(OrderStatus.PENDING, 0)),
                        AppIcons.IconType.ORDERS, palette.getWarning(), palette),
                UiComponents.statCard(context.tr("admin.stat.lowStock"),
                        String.valueOf(lowStockCount),
                        AppIcons.IconType.INVENTORY, palette.getDanger(), palette)
        );
        if (stats.paidOrdersCount() > 0) {
            statsRow.getChildren().add(UiComponents.statCard(
                    context.tr("admin.stat.revenue"),
                    "$" + stats.totalPaidRevenue() + " (" + stats.paidOrdersCount() + ")",
                    AppIcons.IconType.CHART, palette.getSuccess(), palette));
        }

        List<PieChart.Data> roleSlices = new ArrayList<>();
        for (UserRole role : UserRole.values()) {
            int count = stats.usersByRole().getOrDefault(role, 0);
            if (count > 0) {
                roleSlices.add(new PieChart.Data(context.tr("role." + role.name()) + " (" + count + ")", count));
            }
        }
        usersPieChart.getData().setAll(roleSlices);

        List<PieChart.Data> orderSlices = new ArrayList<>();
        for (OrderStatus st : OrderStatus.values()) {
            int count = stats.ordersByStatus().getOrDefault(st, 0);
            if (count > 0) {
                orderSlices.add(new PieChart.Data(st.name() + " (" + count + ")", count));
            }
        }
        ordersPieChart.getData().setAll(orderSlices);
    }

    @SuppressWarnings("unchecked")
    private void setupUserColumns() {
        TableColumn<User, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<User, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));

        TableColumn<User, String> emailCol = new TableColumn<>(context.tr("col.email"));
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));

        TableColumn<User, String> roleCol = new TableColumn<>(context.tr("col.role"));
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr("role." + c.getValue().getRole().name())));

        TableColumn<User, String> activeCol = new TableColumn<>(context.tr("col.active"));
        activeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isActive() ? "ACTIVE" : "INACTIVE"));
        activeCol.setCellFactory(col -> new TableCell<>() {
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
                            active ? UiComponents.BadgeTone.SUCCESS : UiComponents.BadgeTone.DANGER,
                            context.getPalette()));
                }
            }
        });

        usersTable.getColumns().setAll(idCol, nameCol, emailCol, roleCol, activeCol);
    }

    @SuppressWarnings("unchecked")
    private void setupLowStockColumns() {
        TableColumn<LowStockRow, String> pharmCol = new TableColumn<>(context.tr("col.pharmacy"));
        pharmCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().pharmacyName()));

        TableColumn<LowStockRow, String> medCol = new TableColumn<>(context.tr("col.medicine"));
        medCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().medicineName()));

        TableColumn<LowStockRow, Integer> qtyCol = new TableColumn<>(context.tr("col.quantity"));
        qtyCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().quantity()));

        TableColumn<LowStockRow, Integer> minCol = new TableColumn<>(context.tr("col.minStock"));
        minCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().minimumStock()));

        lowStockTable.getColumns().setAll(pharmCol, medCol, qtyCol, minCol);
    }

    @SuppressWarnings("unchecked")
    private void setupAuditColumns() {
        TableColumn<AuditEntry, String> actorCol = new TableColumn<>(context.tr("adm.audit.col.actor"));
        actorCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getActorEmail()));

        TableColumn<AuditEntry, String> actionCol = new TableColumn<>(context.tr("adm.audit.col.action"));
        actionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAction()));

        TableColumn<AuditEntry, String> entityCol = new TableColumn<>(context.tr("adm.audit.col.entity"));
        entityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEntityType()));

        TableColumn<AuditEntry, String> outcomeCol = new TableColumn<>(context.tr("adm.audit.col.outcome"));
        outcomeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isSuccess() ? "OK" : "DENIED"));
        outcomeCol.setCellFactory(col -> new TableCell<>() {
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

        TableColumn<AuditEntry, String> detailsCol = new TableColumn<>(context.tr("adm.audit.col.details"));
        detailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetails()));

        auditTable.getColumns().setAll(actorCol, actionCol, entityCol, outcomeCol, detailsCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        if (shell != null) {
            shell.clearNotification();
        }
        if (latestStats != null) {
            renderLocalizedStatsAndCharts(latestStats, latestLowStockCount, palette);
        }

        UiComponents.styleCard(quickNavCard, palette);
        quickNavTitle.setText(context.tr("admin.quickNav"));
        quickNavTitle.setFont(UiStyles.FONT_SUBTITLE);
        quickNavTitle.setTextFill(palette.getTextPrimary());
        navUsersBtn.setText(context.tr("nav.adm.users"));
        navDoctorsBtn.setText(context.tr("nav.adm.doctors"));
        navPharmaciesBtn.setText(context.tr("nav.adm.pharmacies"));
        navMedicinesBtn.setText(context.tr("nav.adm.medicines"));
        navInventoryBtn.setText(context.tr("nav.adm.inventory"));
        navOrdersBtn.setText(context.tr("nav.adm.orders"));
        navRulesBtn.setText(context.tr("nav.adm.rules"));
        navReportsBtn.setText(context.tr("nav.adm.reports"));
        navAuditBtn.setText(context.tr("nav.adm.audit"));
        navSystemBtn.setText(context.tr("nav.adm.system"));
        for (Button btn : new Button[] {
                navUsersBtn, navDoctorsBtn, navPharmaciesBtn, navMedicinesBtn, navInventoryBtn,
                navOrdersBtn, navRulesBtn, navReportsBtn, navAuditBtn, navSystemBtn}) {
            UiComponents.styleSecondaryButton(btn, palette);
        }

        VBox builtUsersChart = UiComponents.chartCard(
                context.tr("adm.dash.chartUsersByRole"),
                usersPieChart.getData().isEmpty()
                        ? HealthcareCards.illustratedEmptyState(ImageAssetManager.ILL_PATIENT_CARE,
                        context.tr("adm.dash.chartUsersByRole"), context.tr("common.noData"), palette)
                        : usersPieChart,
                palette);
        usersChartCard.getChildren().setAll(builtUsersChart.getChildren());
        UiComponents.styleCard(usersChartCard, palette);

        VBox builtOrdersChart = UiComponents.chartCard(
                context.tr("adm.dash.chartOrdersByStatus"),
                ordersPieChart.getData().isEmpty()
                        ? HealthcareCards.illustratedEmptyState(ImageAssetManager.ILL_PHARMACY_DELIVERY,
                        context.tr("adm.dash.chartOrdersByStatus"), context.tr("common.noData"), palette)
                        : ordersPieChart,
                palette);
        ordersChartCard.getChildren().setAll(builtOrdersChart.getChildren());
        UiComponents.styleCard(ordersChartCard, palette);

        UiComponents.styleCard(usersCard, palette);
        usersTitle.setText(context.tr("admin.table.users"));
        usersTitle.setGraphic(AppIcons.icon(AppIcons.IconType.USERS, 16, palette.getPrimary()));
        usersTitle.setGraphicTextGap(8);
        usersTitle.setFont(UiStyles.FONT_SUBTITLE);
        usersTitle.setTextFill(palette.getTextPrimary());
        userSearchField.setPromptText(context.tr("admin.searchUsers"));
        UiComponents.styleTextInput(userSearchField, palette);
        searchBtn.setText(context.tr("common.search"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        setupUserColumns();
        usersTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PATIENT_CARE, context.tr("admin.table.users"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(usersTable, palette);

        UiComponents.styleCard(lowStockCard, palette);
        lowStockTitle.setText(context.tr("admin.table.lowStock"));
        lowStockTitle.setGraphic(AppIcons.icon(AppIcons.IconType.INVENTORY, 16, palette.getWarning()));
        lowStockTitle.setGraphicTextGap(8);
        lowStockTitle.setFont(UiStyles.FONT_SUBTITLE);
        lowStockTitle.setTextFill(palette.getTextPrimary());
        setupLowStockColumns();
        lowStockTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.PHARM_MEDHUB, context.tr("admin.table.lowStock"),
                context.tr("adm.dash.emptyLowStock"), palette));
        UiComponents.configureResponsiveTable(lowStockTable, palette);

        UiComponents.styleCard(auditCard, palette);
        auditTitle.setText(context.tr("adm.dash.recentAudit"));
        auditTitle.setGraphic(AppIcons.icon(AppIcons.IconType.AUDIT, 16, palette.getTeal()));
        auditTitle.setGraphicTextGap(8);
        auditTitle.setFont(UiStyles.FONT_SUBTITLE);
        auditTitle.setTextFill(palette.getTextPrimary());
        setupAuditColumns();
        auditTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("adm.dash.recentAudit"),
                context.tr("adm.dash.emptyAudit"), palette));
        UiComponents.configureResponsiveTable(auditTable, palette);
    }

    public FlowPane getStatsRowForTest() {
        return statsRow;
    }

    public TableView<AuditEntry> getAuditTableForTest() {
        return auditTable;
    }
}
