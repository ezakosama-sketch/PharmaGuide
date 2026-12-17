package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Authenticated desktop shell providing sidebar navigation, top bar with theme/language
 * controls and user profile menu, notification banner, and scrollable content area.
 */
public class MainShellView extends BorderPane {
    private final AppContext context;
    private final NavigationManager navigator;

    private final VBox sidebar = new VBox(UiStyles.SPACE_SM);
    private final Label brandLabel = new Label();
    private final Label roleBadge = new Label();
    private final Button dashboardNavBtn = new Button();
    private final Button appointmentsNavBtn = new Button();
    private final Button medicinesNavBtn = new Button();
    private final Button historyNavBtn = new Button();
    private final Button prescriptionsNavBtn = new Button();
    private final Button pharmacyNavBtn = new Button();
    private final Button doctorScheduleNavBtn = new Button();
    private final Button doctorAppointmentsNavBtn = new Button();
    private final Button doctorPatientsNavBtn = new Button();
    private final Button doctorPrescriptionsNavBtn = new Button();
    private final Button adminUsersNavBtn = new Button();
    private final Button adminDoctorsNavBtn = new Button();
    private final Button adminPharmaciesNavBtn = new Button();
    private final Button adminMedicinesNavBtn = new Button();
    private final Button adminInventoryNavBtn = new Button();
    private final Button adminOrdersNavBtn = new Button();
    private final Button adminRulesNavBtn = new Button();
    private final Button adminReportsNavBtn = new Button();
    private final Button adminAuditNavBtn = new Button();
    private final Button adminSystemNavBtn = new Button();
    private final VBox navItemsBox = new VBox(UiStyles.SPACE_XS);
    private final ScrollPane navScroll = new ScrollPane();
    private final Button profileNavBtn = new Button();
    private final Button logoutNavBtn = new Button();
    private final Label disclaimerLabel = new Label();

    private final HBox topBar = new HBox(UiStyles.SPACE_SM);
    private final Label pageTitleLabel = new Label();
    private final Label testModeBadge = new Label();
    private final Button langButton = new Button();
    private final Button themeButton = new Button();
    private final MenuButton profileMenu = new MenuButton();
    private final MenuItem menuDashboard = new MenuItem();
    private final MenuItem menuProfile = new MenuItem();
    private final MenuItem menuLogout = new MenuItem();

    private final NotificationBar notificationBar;
    private final VBox centerWrapper = new VBox(UiStyles.SPACE_MD);
    private final VBox contentHost = new VBox();
    private final ScrollPane contentScroll = new ScrollPane();
    private ScreenId activeScreen;

    public MainShellView(AppContext context, NavigationManager navigator) {
        this.context = context;
        this.navigator = navigator;
        this.notificationBar = new NotificationBar(context.getPalette(), context.getLanguage());

        buildSidebar();
        buildTopBar();
        buildCenterArea();

        setLeft(sidebar);
        setTop(topBar);
        setCenter(centerWrapper);
        applyThemeAndText();
    }

    private void buildSidebar() {
        sidebar.setMinWidth(262);
        sidebar.setPrefWidth(262);
        sidebar.setMaxWidth(262);
        sidebar.setPadding(new Insets(UiStyles.SPACE_LG, UiStyles.SPACE_MD, UiStyles.SPACE_MD, UiStyles.SPACE_MD));

        brandLabel.setFont(UiStyles.FONT_SUBTITLE);
        brandLabel.setWrapText(true);
        roleBadge.setFont(UiStyles.FONT_SMALL);
        roleBadge.setPadding(new Insets(4, 10, 4, 10));

        dashboardNavBtn.setOnAction(e -> navigator.navigateToDashboardForCurrentUser());
        appointmentsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.PATIENT_APPOINTMENTS));
        medicinesNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.PATIENT_MEDICINES));
        historyNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.PATIENT_MEDICAL_HISTORY));
        prescriptionsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.PATIENT_PRESCRIPTIONS));
        pharmacyNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.PATIENT_PHARMACY));
        doctorScheduleNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.DOCTOR_SCHEDULE));
        doctorAppointmentsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.DOCTOR_APPOINTMENTS));
        doctorPatientsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.DOCTOR_PATIENTS));
        doctorPrescriptionsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.DOCTOR_PRESCRIPTIONS));
        adminUsersNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_USERS));
        adminDoctorsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_DOCTORS));
        adminPharmaciesNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_PHARMACIES));
        adminMedicinesNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_MEDICINES));
        adminInventoryNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_INVENTORY));
        adminOrdersNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_ORDERS));
        adminRulesNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_RULES));
        adminReportsNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_REPORTS));
        adminAuditNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_AUDIT));
        adminSystemNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.ADMIN_SYSTEM));
        profileNavBtn.setOnAction(e -> navigator.navigateTo(ScreenId.PROFILE));
        logoutNavBtn.setOnAction(e -> navigator.logout());

        navItemsBox.getChildren().addAll(
                dashboardNavBtn, appointmentsNavBtn, medicinesNavBtn,
                historyNavBtn, prescriptionsNavBtn, pharmacyNavBtn,
                doctorScheduleNavBtn, doctorAppointmentsNavBtn, doctorPatientsNavBtn, doctorPrescriptionsNavBtn,
                adminUsersNavBtn, adminDoctorsNavBtn, adminPharmaciesNavBtn, adminMedicinesNavBtn,
                adminInventoryNavBtn, adminOrdersNavBtn, adminRulesNavBtn, adminReportsNavBtn,
                adminAuditNavBtn, adminSystemNavBtn,
                profileNavBtn
        );
        navScroll.setContent(navItemsBox);
        navScroll.setFitToWidth(true);
        navScroll.setFitToHeight(true);
        navScroll.setBorder(Border.EMPTY);
        navScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        navScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        VBox.setVgrow(navScroll, Priority.ALWAYS);

        disclaimerLabel.setFont(UiStyles.FONT_SMALL);
        disclaimerLabel.setWrapText(true);

        sidebar.getChildren().addAll(
                brandLabel, roleBadge, new Region(),
                navScroll,
                disclaimerLabel, logoutNavBtn
        );
    }

    private void buildTopBar() {
        topBar.setPadding(new Insets(UiStyles.SPACE_SM, UiStyles.SPACE_LG, UiStyles.SPACE_SM, UiStyles.SPACE_LG));
        topBar.setAlignment(Pos.CENTER_LEFT);
        pageTitleLabel.setFont(UiStyles.FONT_TITLE);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        langButton.setOnAction(e -> context.toggleLanguage());
        themeButton.setOnAction(e -> context.toggleTheme());

        menuDashboard.setOnAction(e -> navigator.navigateToDashboardForCurrentUser());
        menuProfile.setOnAction(e -> navigator.navigateTo(ScreenId.PROFILE));
        menuLogout.setOnAction(e -> navigator.logout());
        profileMenu.getItems().setAll(menuDashboard, menuProfile, menuLogout);

        topBar.getChildren().addAll(pageTitleLabel, testModeBadge, spacer, langButton, themeButton, profileMenu);
    }

    private void buildCenterArea() {
        centerWrapper.setPadding(new Insets(UiStyles.SPACE_MD, UiStyles.SPACE_LG, UiStyles.SPACE_LG, UiStyles.SPACE_LG));
        contentHost.setPadding(new Insets(4, 16, 14, 14));
        contentHost.setMinWidth(0);
        contentScroll.setContent(contentHost);
        contentScroll.setFitToWidth(true);
        contentScroll.setFitToHeight(false);
        contentScroll.setBorder(Border.EMPTY);
        contentScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        contentScroll.setPannable(true);
        contentScroll.skinProperty().addListener((obs, o, n) -> applyScrollViewportColor(context.getPalette()));
        VBox.setVgrow(contentScroll, Priority.ALWAYS);
        centerWrapper.getChildren().addAll(notificationBar, contentScroll);
    }

    public void setContent(ScreenId screenId, Node content) {
        this.activeScreen = screenId;
        if (content instanceof Region r) {
            r.setMinWidth(0);
            r.setMaxWidth(Double.MAX_VALUE);
        }
        contentHost.getChildren().setAll(content);
        contentScroll.setVvalue(0);
        pageTitleLabel.setText(context.tr(screenId.getTitleKey()));
        applyThemeAndText();
    }

    public void showNotification(NotificationBar.Level level, String message) {
        notificationBar.show(level, message, context.getPalette(), context.getLanguage());
    }

    public void clearNotification() {
        notificationBar.hide();
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        ScreenId current = activeScreen != null ? activeScreen : navigator.getCurrentScreen();
        User user = context.getSessionContext().getCurrentUser();

        setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        sidebar.setBackground(UiStyles.solidBg(palette.getSidebarBg(), 0));
        navItemsBox.setBackground(UiStyles.solidBg(palette.getSidebarBg(), 0));
        navScroll.setBackground(UiStyles.solidBg(palette.getSidebarBg(), 0));
        brandLabel.setText(context.tr("app.title"));
        brandLabel.setGraphic(AppIcons.icon(AppIcons.IconType.LOGO_CROSS, 22, palette.getTeal()));
        brandLabel.setGraphicTextGap(8);
        brandLabel.setTextFill(palette.getTextOnDark());

        if (user != null) {
            roleBadge.setText(context.tr("role." + user.getRole().name()));
            profileMenu.setText(user.getName() + " (" + context.tr("role." + user.getRole().name()) + ")");
        }
        roleBadge.setFont(UiStyles.FONT_BADGE);
        roleBadge.setTextFill(palette.getTextOnDark());
        roleBadge.setBackground(UiStyles.solidBg(palette.getTeal(), UiStyles.RADIUS_PILL));

        boolean isTest = context.isTestEnvironment();
        testModeBadge.setVisible(isTest);
        testModeBadge.setManaged(isTest);
        if (isTest) {
            testModeBadge.setText(context.tr("app.testModeBadge"));
            testModeBadge.setFont(UiStyles.FONT_BADGE);
            testModeBadge.setTextFill(palette.getTeal());
            testModeBadge.setBackground(UiStyles.solidBg(palette.getTealBg(), UiStyles.RADIUS_PILL));
            testModeBadge.setPadding(new Insets(4, 10, 4, 10));
        }

        boolean isPatient = user != null && user.getRole() == UserRole.PATIENT;
        appointmentsNavBtn.setVisible(isPatient);
        appointmentsNavBtn.setManaged(isPatient);
        medicinesNavBtn.setVisible(isPatient);
        medicinesNavBtn.setManaged(isPatient);
        historyNavBtn.setVisible(isPatient);
        historyNavBtn.setManaged(isPatient);
        prescriptionsNavBtn.setVisible(isPatient);
        prescriptionsNavBtn.setManaged(isPatient);
        pharmacyNavBtn.setVisible(isPatient);
        pharmacyNavBtn.setManaged(isPatient);

        boolean isDoctor = user != null && user.getRole() == UserRole.DOCTOR;
        doctorScheduleNavBtn.setVisible(isDoctor);
        doctorScheduleNavBtn.setManaged(isDoctor);
        doctorAppointmentsNavBtn.setVisible(isDoctor);
        doctorAppointmentsNavBtn.setManaged(isDoctor);
        doctorPatientsNavBtn.setVisible(isDoctor);
        doctorPatientsNavBtn.setManaged(isDoctor);
        doctorPrescriptionsNavBtn.setVisible(isDoctor);
        doctorPrescriptionsNavBtn.setManaged(isDoctor);

        boolean isAdmin = user != null && user.getRole() == UserRole.ADMIN;
        Button[] adminBtns = {
                adminUsersNavBtn, adminDoctorsNavBtn, adminPharmaciesNavBtn, adminMedicinesNavBtn,
                adminInventoryNavBtn, adminOrdersNavBtn, adminRulesNavBtn, adminReportsNavBtn,
                adminAuditNavBtn, adminSystemNavBtn
        };
        for (Button btn : adminBtns) {
            btn.setVisible(isAdmin);
            btn.setManaged(isAdmin);
        }

        dashboardNavBtn.setText(context.tr("nav.dashboard"));
        appointmentsNavBtn.setText(context.tr("nav.appointments"));
        medicinesNavBtn.setText(context.tr("nav.medicines"));
        historyNavBtn.setText(context.tr("nav.medicalHistory"));
        prescriptionsNavBtn.setText(context.tr("nav.prescriptions"));
        pharmacyNavBtn.setText(context.tr("nav.pharmacy"));
        doctorScheduleNavBtn.setText(context.tr("nav.doc.schedule"));
        doctorAppointmentsNavBtn.setText(context.tr("nav.doc.appointments"));
        doctorPatientsNavBtn.setText(context.tr("nav.doc.patients"));
        doctorPrescriptionsNavBtn.setText(context.tr("nav.doc.prescriptions"));
        adminUsersNavBtn.setText(context.tr("nav.adm.users"));
        adminDoctorsNavBtn.setText(context.tr("nav.adm.doctors"));
        adminPharmaciesNavBtn.setText(context.tr("nav.adm.pharmacies"));
        adminMedicinesNavBtn.setText(context.tr("nav.adm.medicines"));
        adminInventoryNavBtn.setText(context.tr("nav.adm.inventory"));
        adminOrdersNavBtn.setText(context.tr("nav.adm.orders"));
        adminRulesNavBtn.setText(context.tr("nav.adm.rules"));
        adminReportsNavBtn.setText(context.tr("nav.adm.reports"));
        adminAuditNavBtn.setText(context.tr("nav.adm.audit"));
        adminSystemNavBtn.setText(context.tr("nav.adm.system"));
        profileNavBtn.setText(context.tr("nav.profile"));
        logoutNavBtn.setText(context.tr("nav.logout"));
        disclaimerLabel.setText(context.tr("app.disclaimer"));
        disclaimerLabel.setTextFill(palette.getTextSecondary());

        boolean onDashboard = current == ScreenId.PATIENT_DASHBOARD
                || current == ScreenId.DOCTOR_DASHBOARD
                || current == ScreenId.ADMIN_DASHBOARD;
        UiComponents.styleSidebarButton(dashboardNavBtn, AppIcons.IconType.DASHBOARD, onDashboard, palette);
        UiComponents.styleSidebarButton(appointmentsNavBtn, AppIcons.IconType.CALENDAR, current == ScreenId.PATIENT_APPOINTMENTS, palette);
        UiComponents.styleSidebarButton(medicinesNavBtn, AppIcons.IconType.MEDICINE, current == ScreenId.PATIENT_MEDICINES, palette);
        UiComponents.styleSidebarButton(historyNavBtn, AppIcons.IconType.HISTORY, current == ScreenId.PATIENT_MEDICAL_HISTORY, palette);
        UiComponents.styleSidebarButton(prescriptionsNavBtn, AppIcons.IconType.PRESCRIPTION, current == ScreenId.PATIENT_PRESCRIPTIONS, palette);
        UiComponents.styleSidebarButton(pharmacyNavBtn, AppIcons.IconType.PHARMACY, current == ScreenId.PATIENT_PHARMACY, palette);
        UiComponents.styleSidebarButton(doctorScheduleNavBtn, AppIcons.IconType.CALENDAR, current == ScreenId.DOCTOR_SCHEDULE, palette);
        UiComponents.styleSidebarButton(doctorAppointmentsNavBtn, AppIcons.IconType.CHECK_CIRCLE, current == ScreenId.DOCTOR_APPOINTMENTS, palette);
        UiComponents.styleSidebarButton(doctorPatientsNavBtn, AppIcons.IconType.USERS, current == ScreenId.DOCTOR_PATIENTS, palette);
        UiComponents.styleSidebarButton(doctorPrescriptionsNavBtn, AppIcons.IconType.PRESCRIPTION, current == ScreenId.DOCTOR_PRESCRIPTIONS, palette);
        UiComponents.styleSidebarButton(adminUsersNavBtn, AppIcons.IconType.USERS, current == ScreenId.ADMIN_USERS, palette);
        UiComponents.styleSidebarButton(adminDoctorsNavBtn, AppIcons.IconType.DOCTOR, current == ScreenId.ADMIN_DOCTORS, palette);
        UiComponents.styleSidebarButton(adminPharmaciesNavBtn, AppIcons.IconType.PHARMACY, current == ScreenId.ADMIN_PHARMACIES, palette);
        UiComponents.styleSidebarButton(adminMedicinesNavBtn, AppIcons.IconType.MEDICINE, current == ScreenId.ADMIN_MEDICINES, palette);
        UiComponents.styleSidebarButton(adminInventoryNavBtn, AppIcons.IconType.INVENTORY, current == ScreenId.ADMIN_INVENTORY, palette);
        UiComponents.styleSidebarButton(adminOrdersNavBtn, AppIcons.IconType.ORDERS, current == ScreenId.ADMIN_ORDERS, palette);
        UiComponents.styleSidebarButton(adminRulesNavBtn, AppIcons.IconType.SHIELD, current == ScreenId.ADMIN_RULES, palette);
        UiComponents.styleSidebarButton(adminReportsNavBtn, AppIcons.IconType.CHART, current == ScreenId.ADMIN_REPORTS, palette);
        UiComponents.styleSidebarButton(adminAuditNavBtn, AppIcons.IconType.AUDIT, current == ScreenId.ADMIN_AUDIT, palette);
        UiComponents.styleSidebarButton(adminSystemNavBtn, AppIcons.IconType.BACKUP, current == ScreenId.ADMIN_SYSTEM, palette);
        UiComponents.styleSidebarButton(profileNavBtn, AppIcons.IconType.PROFILE, current == ScreenId.PROFILE, palette);
        UiComponents.styleDangerButton(logoutNavBtn, palette);
        logoutNavBtn.setGraphic(AppIcons.icon(AppIcons.IconType.LOGOUT, 15, palette.getTextOnDark()));
        logoutNavBtn.setGraphicTextGap(8);
        logoutNavBtn.setMaxWidth(Double.MAX_VALUE);

        topBar.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), 0));
        topBar.setBorder(UiStyles.strokeBorder(palette.getBorder(), 0, 1));
        pageTitleLabel.setText(context.tr(current.getTitleKey()));
        pageTitleLabel.setTextFill(palette.getTextPrimary());

        langButton.setText(context.tr("common.lang.toggle"));
        themeButton.setText(context.tr(context.getThemeMode() == ThemeMode.LIGHT
                ? "common.theme.dark" : "common.theme.light"));
        UiComponents.styleSecondaryButton(langButton, palette);
        UiComponents.styleSecondaryButton(themeButton, palette);

        menuDashboard.setText(context.tr("nav.dashboard"));
        menuProfile.setText(context.tr("nav.profile"));
        menuLogout.setText(context.tr("nav.logout"));
        profileMenu.setFont(UiStyles.FONT_BODY_BOLD);
        profileMenu.setTextFill(palette.getTextPrimary());
        profileMenu.setBackground(UiStyles.solidBg(palette.getSecondaryBg(), UiStyles.RADIUS_SM));
        profileMenu.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_SM, 1));

        centerWrapper.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        contentHost.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        contentScroll.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        applyScrollViewportColor(palette);
        notificationBar.applyTheme(palette, context.getLanguage());
    }

    private void applyScrollViewportColor(ThemePalette palette) {
        Runnable paint = () -> {
            Node viewport = contentScroll.lookup(".viewport");
            if (viewport instanceof Region region) {
                region.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
            }
            Node navViewport = navScroll.lookup(".viewport");
            if (navViewport instanceof Region navRegion) {
                navRegion.setBackground(UiStyles.solidBg(palette.getSidebarBg(), 0));
            }
        };
        paint.run();
        javafx.application.Platform.runLater(paint);
    }
}
