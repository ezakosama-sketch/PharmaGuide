package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminDoctorsController;
import com.pharmaguide360.gui.controllers.AdminDoctorsController.DoctorRow;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator Doctor Management screen displaying doctors, schedules, appointment statistics,
 * professional details updates, and account activation controls.
 */
public class AdminDoctorsView extends VBox {
    private final AppContext context;
    private final AdminDoctorsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox listCard = new VBox(UiStyles.SPACE_SM);
    private final Label listTitle = new Label();
    private final TextField searchField = new TextField();
    private final Button searchBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<DoctorRow> doctorsTable = new TableView<>();

    private final VBox detailsCard = new VBox(UiStyles.SPACE_SM);
    private final VBox selectedDoctorCard = new VBox();
    private final Label detailsTitle = new Label();
    private final Label detailsLabel = new Label();
    private final TextField nameField = new TextField();
    private final TextField phoneField = new TextField();
    private final TextField specField = new TextField();
    private final TextField feeField = new TextField();
    private final Button updateBtn = new Button();
    private final Button toggleActiveBtn = new Button();

    public AdminDoctorsView(AppContext context, AdminDoctorsController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildListCard();
        buildDetailsCard();

        getChildren().addAll(bannerContainer, listCard, detailsCard);
        refreshTable();
    }

    private void buildListCard() {
        searchField.setPrefWidth(280);
        searchField.setOnAction(e -> refreshTable());
        searchBtn.setOnAction(e -> refreshTable());
        refreshBtn.setOnAction(e -> refreshTable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, listTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox filterBar = new HBox(UiStyles.SPACE_SM, searchField, searchBtn);
        doctorsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> updateDetails(sel));

        listCard.getChildren().addAll(header, filterBar, doctorsTable);
    }

    private void buildDetailsCard() {
        detailsLabel.setWrapText(true);
        nameField.setPrefWidth(180);
        phoneField.setPrefWidth(150);
        specField.setPrefWidth(180);
        feeField.setPrefWidth(110);

        updateBtn.setOnAction(e -> handleUpdate());
        toggleActiveBtn.setOnAction(e -> handleToggleActive());

        FlowPane form = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                nameField, phoneField, specField, feeField, updateBtn, toggleActiveBtn);
        detailsCard.getChildren().addAll(detailsTitle, selectedDoctorCard, detailsLabel, form);
    }

    private void handleUpdate() {
        DoctorRow row = doctorsTable.getSelectionModel().getSelectedItem();
        if (row == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        try {
            BigDecimal fee = InputValidator.parseMoney(context.tr("profile.fee"), feeField.getText());
            Doctor updated = controller.updateDoctorDetails(
                    row.doctor().getId(), nameField.getText(), phoneField.getText(),
                    specField.getText(), fee);
            refreshTable();
            selectDoctorById(updated.getId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.doctors.updated") + updated.getId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleToggleActive() {
        DoctorRow row = doctorsTable.getSelectionModel().getSelectedItem();
        if (row == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        boolean targetActive = !row.doctor().isActive();
        if (!targetActive && !UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.users.confirmDeactivate"),
                context.getPalette())) {
            return;
        }
        try {
            controller.setDoctorActive(row.doctor().getId(), targetActive);
            refreshTable();
            selectDoctorById(row.doctor().getId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.users.statusChanged") + row.doctor().getId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectDoctorById(int doctorId) {
        for (DoctorRow row : doctorsTable.getItems()) {
            if (row.doctor().getId() == doctorId) {
                doctorsTable.getSelectionModel().select(row);
                updateDetails(row);
                return;
            }
        }
    }

    private void updateDetails(DoctorRow row) {
        if (row == null) {
            selectedDoctorCard.getChildren().clear();
            detailsLabel.setText(context.tr("adm.doctors.selectPrompt"));
            nameField.clear();
            phoneField.clear();
            specField.clear();
            feeField.clear();
            updateBtn.setDisable(true);
            toggleActiveBtn.setDisable(true);
            return;
        }
        Doctor d = row.doctor();
        selectedDoctorCard.getChildren().setAll(HealthcareCards.doctorCard(
                d, context.getLanguage(), context.getPalette(), null));
        detailsLabel.setText("#" + d.getId() + " | " + d.getName() + " | " + d.getEmail()
                + " | " + d.getSpecialization() + " | " + d.getExperienceYears() + " yrs | Fee: "
                + d.getConsultationFee()
                + System.lineSeparator() + context.tr("doctor.schedule") + ": " + d.getSchedule().describe()
                + System.lineSeparator() + context.tr("doctor.stat.appointments") + ": " + row.totalAppointments()
                + " | " + context.tr("doctor.stat.pending") + ": " + row.pendingAppointments()
                + " | " + context.tr("doctor.stat.completed") + ": " + row.completedAppointments());

        nameField.setText(d.getName());
        phoneField.setText(d.getPhone());
        specField.setText(d.getSpecialization());
        feeField.setText(d.getConsultationFee().toPlainString());
        updateBtn.setDisable(false);
        toggleActiveBtn.setDisable(false);
    }

    public final void refreshTable() {
        List<DoctorRow> rows = controller.searchDoctors(searchField.getText());
        setupColumns();
        doctorsTable.setItems(FXCollections.observableArrayList(rows));
        updateDetails(doctorsTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<DoctorRow, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().doctor().getId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<DoctorRow, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().doctor().getName()));

        TableColumn<DoctorRow, String> specCol = new TableColumn<>(context.tr("profile.specialization"));
        specCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().doctor().getSpecialization()));

        TableColumn<DoctorRow, Integer> expCol = new TableColumn<>(context.tr("adm.users.expYears"));
        expCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().doctor().getExperienceYears()));

        TableColumn<DoctorRow, String> feeCol = new TableColumn<>(context.tr("profile.fee"));
        feeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().doctor().getConsultationFee().toPlainString()));

        TableColumn<DoctorRow, Integer> apptsCol = new TableColumn<>(context.tr("admin.stat.appointments"));
        apptsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().totalAppointments()));

        TableColumn<DoctorRow, String> statusCol = new TableColumn<>(context.tr("col.active"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr(c.getValue().doctor().isActive() ? "common.active" : "common.inactive")));

        doctorsTable.getColumns().setAll(idCol, nameCol, specCol, expCol, feeCol, apptsCol, statusCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.doctors"),
                context.tr("adm.doctors.searchPrompt"),
                AppIcons.IconType.DOCTOR,
                ImageAssetManager.HOSP_HEART_PAVILION,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));
        UiComponents.styleCard(listCard, palette);
        listTitle.setText(context.tr("adm.doctors.title"));
        listTitle.setGraphic(AppIcons.icon(AppIcons.IconType.DOCTOR, 16, palette.getPrimary()));
        listTitle.setGraphicTextGap(8);
        listTitle.setFont(UiStyles.FONT_SUBTITLE);
        listTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("adm.doctors.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        searchBtn.setText(context.tr("common.search"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        doctorsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.DOC_CARDIOLOGY_MALE, context.tr("adm.doctors.title"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(doctorsTable, palette);
        DoctorRow selectedRow = doctorsTable.getSelectionModel().getSelectedItem();
        if (selectedRow != null) {
            selectedDoctorCard.getChildren().setAll(HealthcareCards.doctorCard(
                    selectedRow.doctor(), context.getLanguage(), palette, null));
        } else {
            selectedDoctorCard.getChildren().clear();
        }

        UiComponents.styleCard(detailsCard, palette);
        detailsCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        detailsTitle.setText(context.tr("adm.doctors.detailsTitle"));
        detailsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PROFILE, 16, palette.getTeal()));
        detailsTitle.setGraphicTextGap(8);
        detailsTitle.setFont(UiStyles.FONT_SUBTITLE);
        detailsTitle.setTextFill(palette.getTextPrimary());
        detailsLabel.setFont(UiStyles.FONT_BODY);
        detailsLabel.setTextFill(palette.getTextSecondary());
        nameField.setPromptText(context.tr("auth.name"));
        phoneField.setPromptText(context.tr("auth.phone"));
        specField.setPromptText(context.tr("profile.specialization"));
        feeField.setPromptText(context.tr("profile.fee"));
        UiComponents.styleTextInput(nameField, palette);
        UiComponents.styleTextInput(phoneField, palette);
        UiComponents.styleTextInput(specField, palette);
        UiComponents.styleTextInput(feeField, palette);
        updateBtn.setText(context.tr("adm.doctors.updateBtn"));
        toggleActiveBtn.setText(context.tr("adm.users.toggleStatusBtn"));
        UiComponents.stylePrimaryButton(updateBtn, palette);
        UiComponents.styleDangerButton(toggleActiveBtn, palette);
    }

    public TextField getSearchFieldForTest() {
        return searchField;
    }

    public TableView<DoctorRow> getDoctorsTableForTest() {
        return doctorsTable;
    }

    public TextField getSpecFieldForTest() {
        return specField;
    }

    public Button getUpdateBtnForTest() {
        return updateBtn;
    }
}
