package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminUsersController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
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
 * Administrator User Management screen: search/filter users, view details without exposing
 * password credentials, update profile fields, activate/deactivate accounts safely, and
 * register new patients or doctors.
 */
public class AdminUsersView extends VBox {
    private static final String ALL_TOKEN = "ALL";
    private static final String ACTIVE_TOKEN = "ACTIVE";
    private static final String INACTIVE_TOKEN = "INACTIVE";

    private final AppContext context;
    private final AdminUsersController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox listCard = new VBox(UiStyles.SPACE_SM);
    private final Label listTitle = new Label();
    private final TextField searchField = new TextField();
    private final ComboBox<String> roleCombo = new ComboBox<>();
    private final ComboBox<String> statusCombo = new ComboBox<>();
    private final Button searchBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<User> usersTable = new TableView<>();

    private final VBox detailsCard = new VBox(UiStyles.SPACE_SM);
    private final Label detailsTitle = new Label();
    private final Label detailsLabel = new Label();
    private final TextField editNameField = new TextField();
    private final TextField editPhoneField = new TextField();
    private final Button updateProfileBtn = new Button();
    private final Button toggleStatusBtn = new Button();

    private final VBox createPatientCard = new VBox(UiStyles.SPACE_SM);
    private final Label createPatientTitle = new Label();
    private final TextField patNameField = new TextField();
    private final TextField patEmailField = new TextField();
    private final PasswordField patPasswordField = new PasswordField();
    private final TextField patPhoneField = new TextField();
    private final DatePicker patDobPicker = new DatePicker(LocalDate.of(1995, 1, 1));
    private final ComboBox<String> patGenderCombo = new ComboBox<>();
    private final TextField patAddressField = new TextField();
    private final Button createPatientBtn = new Button();

    private final VBox createDoctorCard = new VBox(UiStyles.SPACE_SM);
    private final Label createDoctorTitle = new Label();
    private final TextField docNameField = new TextField();
    private final TextField docEmailField = new TextField();
    private final PasswordField docPasswordField = new PasswordField();
    private final TextField docPhoneField = new TextField();
    private final TextField docSpecField = new TextField();
    private final TextField docExpField = new TextField();
    private final TextField docFeeField = new TextField();
    private final Button createDoctorBtn = new Button();

    public AdminUsersView(AppContext context, AdminUsersController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildListCard();
        buildDetailsCard();
        buildCreatePatientCard();
        buildCreateDoctorCard();

        getChildren().addAll(bannerContainer, listCard, detailsCard, createPatientCard, createDoctorCard);
        refreshTable();
    }

    private void buildListCard() {
        roleCombo.getItems().setAll(ALL_TOKEN, UserRole.PATIENT.name(), UserRole.DOCTOR.name(), UserRole.ADMIN.name());
        roleCombo.setValue(ALL_TOKEN);
        statusCombo.getItems().setAll(ALL_TOKEN, ACTIVE_TOKEN, INACTIVE_TOKEN);
        statusCombo.setValue(ALL_TOKEN);

        searchField.setPrefWidth(250);
        searchField.setOnAction(e -> refreshTable());
        searchBtn.setOnAction(e -> refreshTable());
        refreshBtn.setOnAction(e -> refreshTable());
        roleCombo.setOnAction(e -> refreshTable());
        statusCombo.setOnAction(e -> refreshTable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, listTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        FlowPane filterRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                searchField, roleCombo, statusCombo, searchBtn);
        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> updateDetails(sel));

        listCard.getChildren().addAll(header, filterRow, usersTable);
    }

    private void buildDetailsCard() {
        detailsLabel.setWrapText(true);
        editNameField.setPrefWidth(210);
        editPhoneField.setPrefWidth(170);
        updateProfileBtn.setOnAction(e -> handleUpdateSelectedProfile());
        toggleStatusBtn.setOnAction(e -> handleToggleSelectedStatus());

        FlowPane editRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                editNameField, editPhoneField, updateProfileBtn, toggleStatusBtn);
        detailsCard.getChildren().addAll(detailsTitle, detailsLabel, editRow);
    }

    private void buildCreatePatientCard() {
        patGenderCombo.getItems().setAll("Female", "Male", "Other");
        patGenderCombo.setValue("Female");
        patNameField.setPrefWidth(170);
        patEmailField.setPrefWidth(190);
        patPasswordField.setPrefWidth(150);
        patPhoneField.setPrefWidth(140);
        patAddressField.setPrefWidth(220);

        createPatientBtn.setOnAction(e -> handleCreatePatient());
        FlowPane form = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                patNameField, patEmailField, patPasswordField, patPhoneField,
                patDobPicker, patGenderCombo, patAddressField, createPatientBtn);
        createPatientCard.getChildren().addAll(createPatientTitle, form);
    }

    private void buildCreateDoctorCard() {
        docNameField.setPrefWidth(170);
        docEmailField.setPrefWidth(190);
        docPasswordField.setPrefWidth(150);
        docPhoneField.setPrefWidth(140);
        docSpecField.setPrefWidth(170);
        docExpField.setPrefWidth(110);
        docFeeField.setPrefWidth(110);

        createDoctorBtn.setOnAction(e -> handleCreateDoctor());
        FlowPane form = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                docNameField, docEmailField, docPasswordField, docPhoneField,
                docSpecField, docExpField, docFeeField, createDoctorBtn);
        createDoctorCard.getChildren().addAll(createDoctorTitle, form);
    }

    private void handleUpdateSelectedProfile() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        try {
            User updated = controller.updateUserProfile(
                    selected.getId(), editNameField.getText(), editPhoneField.getText());
            refreshTable();
            selectUserById(updated.getId());
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("profile.updated"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleToggleSelectedStatus() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        boolean targetActive = !selected.isActive();
        if (!targetActive && !UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.users.confirmDeactivate"),
                context.getPalette())) {
            return;
        }
        try {
            controller.setUserActive(selected.getId(), targetActive);
            refreshTable();
            selectUserById(selected.getId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.users.statusChanged") + selected.getId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleCreatePatient() {
        try {
            Patient created = controller.registerPatient(
                    patNameField.getText(), patEmailField.getText(), patPasswordField.getText(),
                    patPhoneField.getText(), patDobPicker.getValue(),
                    patGenderCombo.getValue(), patAddressField.getText());
            patNameField.clear();
            patEmailField.clear();
            patPasswordField.clear();
            patPhoneField.clear();
            patAddressField.clear();
            refreshTable();
            selectUserById(created.getId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.users.patientCreated") + created.getId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleCreateDoctor() {
        try {
            int exp = InputValidator.parseInt(context.tr("adm.users.expYears"), docExpField.getText());
            BigDecimal fee = InputValidator.parseMoney(context.tr("profile.fee"), docFeeField.getText());
            Doctor created = controller.registerDoctor(
                    docNameField.getText(), docEmailField.getText(), docPasswordField.getText(),
                    docPhoneField.getText(), docSpecField.getText(), exp, fee);
            docNameField.clear();
            docEmailField.clear();
            docPasswordField.clear();
            docPhoneField.clear();
            docSpecField.clear();
            docExpField.clear();
            docFeeField.clear();
            refreshTable();
            selectUserById(created.getId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.users.doctorCreated") + created.getId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectUserById(int userId) {
        for (User u : usersTable.getItems()) {
            if (u.getId() == userId) {
                usersTable.getSelectionModel().select(u);
                updateDetails(u);
                return;
            }
        }
    }

    private void updateDetails(User selected) {
        if (selected == null) {
            detailsLabel.setText(context.tr("adm.users.selectPrompt"));
            editNameField.clear();
            editPhoneField.clear();
            updateProfileBtn.setDisable(true);
            toggleStatusBtn.setDisable(true);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("#").append(selected.getId())
                .append(" | ").append(selected.getName())
                .append(" | ").append(selected.getEmail())
                .append(" | ").append(selected.getPhone())
                .append(" | ").append(context.tr("role." + selected.getRole().name()))
                .append(" | ").append(context.tr(selected.isActive() ? "common.active" : "common.inactive"));
        if (selected instanceof Patient p) {
            sb.append(System.lineSeparator()).append("DOB: ").append(p.getDateOfBirth())
                    .append(" | Gender: ").append(p.getGender())
                    .append(p.getAddress().isEmpty() ? "" : " | " + p.getAddress());
        } else if (selected instanceof Doctor d) {
            sb.append(System.lineSeparator()).append(d.getSpecialization())
                    .append(" | Exp: ").append(d.getExperienceYears()).append(" yrs")
                    .append(" | Fee: ").append(d.getConsultationFee());
        } else if (selected instanceof Admin a) {
            sb.append(System.lineSeparator()).append("Admin Level: ").append(a.getAdminLevel());
        }
        detailsLabel.setText(sb.toString());
        editNameField.setText(selected.getName());
        editPhoneField.setText(selected.getPhone());
        updateProfileBtn.setDisable(false);
        toggleStatusBtn.setDisable(false);
    }

    public final void refreshTable() {
        UserRole roleFilter = ALL_TOKEN.equals(roleCombo.getValue()) || roleCombo.getValue() == null
                ? null : UserRole.valueOf(roleCombo.getValue());
        Boolean activeFilter = switch (statusCombo.getValue() == null ? ALL_TOKEN : statusCombo.getValue()) {
            case ACTIVE_TOKEN -> Boolean.TRUE;
            case INACTIVE_TOKEN -> Boolean.FALSE;
            default -> null;
        };
        List<User> rows = controller.searchUsers(searchField.getText(), roleFilter, activeFilter);
        setupColumns();
        usersTable.setItems(FXCollections.observableArrayList(rows));
        updateDetails(usersTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<User, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<User, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));

        TableColumn<User, String> emailCol = new TableColumn<>(context.tr("col.email"));
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));

        TableColumn<User, String> phoneCol = new TableColumn<>(context.tr("auth.phone"));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));

        TableColumn<User, String> roleCol = new TableColumn<>(context.tr("col.role"));
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr("role." + c.getValue().getRole().name())));

        TableColumn<User, String> statusCol = new TableColumn<>(context.tr("col.active"));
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
                            active ? UiComponents.BadgeTone.SUCCESS : UiComponents.BadgeTone.DANGER,
                            context.getPalette()));
                }
            }
        });

        usersTable.getColumns().setAll(idCol, nameCol, emailCol, phoneCol, roleCol, statusCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.users"),
                context.tr("adm.users.searchPrompt"),
                AppIcons.IconType.USERS,
                ImageAssetManager.ILL_PATIENT_CARE,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));

        UiComponents.styleCard(listCard, palette);
        listTitle.setText(context.tr("admin.table.users"));
        listTitle.setGraphic(AppIcons.icon(AppIcons.IconType.USERS, 16, palette.getPrimary()));
        listTitle.setGraphicTextGap(8);
        listTitle.setFont(UiStyles.FONT_SUBTITLE);
        listTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("adm.users.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        UiComponents.styleComboBox(roleCombo, palette);
        UiComponents.styleComboBox(statusCombo, palette);
        searchBtn.setText(context.tr("common.search"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        usersTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PATIENT_CARE, context.tr("admin.table.users"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(usersTable, palette);

        UiComponents.styleCard(detailsCard, palette);
        detailsCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        detailsTitle.setText(context.tr("adm.users.detailsTitle"));
        detailsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PROFILE, 16, palette.getTeal()));
        detailsTitle.setGraphicTextGap(8);
        detailsTitle.setFont(UiStyles.FONT_SUBTITLE);
        detailsTitle.setTextFill(palette.getTextPrimary());
        detailsLabel.setFont(UiStyles.FONT_BODY);
        detailsLabel.setTextFill(palette.getTextSecondary());
        editNameField.setPromptText(context.tr("auth.name"));
        editPhoneField.setPromptText(context.tr("auth.phone"));
        UiComponents.styleTextInput(editNameField, palette);
        UiComponents.styleTextInput(editPhoneField, palette);
        updateProfileBtn.setText(context.tr("adm.users.updateProfileBtn"));
        toggleStatusBtn.setText(context.tr("adm.users.toggleStatusBtn"));
        UiComponents.stylePrimaryButton(updateProfileBtn, palette);
        UiComponents.styleDangerButton(toggleStatusBtn, palette);

        UiComponents.styleCard(createPatientCard, palette);
        createPatientTitle.setText(context.tr("adm.users.createPatientTitle"));
        createPatientTitle.setFont(UiStyles.FONT_SUBTITLE);
        createPatientTitle.setTextFill(palette.getTextPrimary());
        patNameField.setPromptText(context.tr("auth.name"));
        patEmailField.setPromptText(context.tr("auth.email"));
        patPasswordField.setPromptText(context.tr("auth.password"));
        patPhoneField.setPromptText(context.tr("auth.phone"));
        patAddressField.setPromptText(context.tr("auth.address"));
        UiComponents.styleTextInput(patNameField, palette);
        UiComponents.styleTextInput(patEmailField, palette);
        UiComponents.styleTextInput(patPasswordField, palette);
        UiComponents.styleTextInput(patPhoneField, palette);
        UiComponents.styleDatePicker(patDobPicker, palette);
        UiComponents.styleComboBox(patGenderCombo, palette);
        UiComponents.styleTextInput(patAddressField, palette);
        createPatientBtn.setText(context.tr("adm.users.createPatientBtn"));
        UiComponents.styleTealButton(createPatientBtn, palette);

        UiComponents.styleCard(createDoctorCard, palette);
        createDoctorTitle.setText(context.tr("adm.users.createDoctorTitle"));
        createDoctorTitle.setFont(UiStyles.FONT_SUBTITLE);
        createDoctorTitle.setTextFill(palette.getTextPrimary());
        docNameField.setPromptText(context.tr("auth.name"));
        docEmailField.setPromptText(context.tr("auth.email"));
        docPasswordField.setPromptText(context.tr("auth.password"));
        docPhoneField.setPromptText(context.tr("auth.phone"));
        docSpecField.setPromptText(context.tr("profile.specialization"));
        docExpField.setPromptText(context.tr("adm.users.expYears"));
        docFeeField.setPromptText(context.tr("profile.fee"));
        UiComponents.styleTextInput(docNameField, palette);
        UiComponents.styleTextInput(docEmailField, palette);
        UiComponents.styleTextInput(docPasswordField, palette);
        UiComponents.styleTextInput(docPhoneField, palette);
        UiComponents.styleTextInput(docSpecField, palette);
        UiComponents.styleTextInput(docExpField, palette);
        UiComponents.styleTextInput(docFeeField, palette);
        createDoctorBtn.setText(context.tr("adm.users.createDoctorBtn"));
        UiComponents.styleTealButton(createDoctorBtn, palette);
    }

    public TextField getSearchFieldForTest() {
        return searchField;
    }

    public TableView<User> getUsersTableForTest() {
        return usersTable;
    }

    public Button getToggleStatusBtnForTest() {
        return toggleStatusBtn;
    }

    public TextField getEditNameFieldForTest() {
        return editNameField;
    }

    public Button getUpdateProfileBtnForTest() {
        return updateProfileBtn;
    }
}
