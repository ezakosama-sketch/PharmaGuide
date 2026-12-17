package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.PasswordFieldWithToggle;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.Patient;
import java.time.LocalDate;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Patient Registration screen wired to {@link AuthController}.
 */
public class RegisterView extends BorderPane {
    private final AppContext context;
    private final NavigationManager navigator;
    private final AuthController controller;

    private final Button langButton = new Button();
    private final Button themeButton = new Button();
    private final VBox card = new VBox(UiStyles.SPACE_MD);
    private final VBox heroImageBox = new VBox();
    private final Label titleLabel = new Label();
    private final Label subtitleLabel = new Label();
    private final NotificationBar notificationBar;

    private final Label nameLabel = new Label();
    private final TextField nameField = new TextField();
    private final Label emailLabel = new Label();
    private final TextField emailField = new TextField();
    private final Label passwordLabel = new Label();
    private final PasswordFieldWithToggle passwordInput;
    private final Label phoneLabel = new Label();
    private final TextField phoneField = new TextField();
    private final Label dobLabel = new Label();
    private final DatePicker dobPicker = new DatePicker(LocalDate.of(1995, 1, 1));
    private final Label genderLabel = new Label();
    private final ComboBox<String> genderBox = new ComboBox<>();
    private final Label addressLabel = new Label();
    private final TextField addressField = new TextField();

    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Label loadingLabel = new Label();
    private final HBox loadingBox = new HBox(UiStyles.SPACE_XS);
    private final Button registerButton = new Button();
    private final Button backButton = new Button();

    public RegisterView(AppContext context, NavigationManager navigator, AuthController controller) {
        this.context = context;
        this.navigator = navigator;
        this.controller = controller;
        this.notificationBar = new NotificationBar(context.getPalette(), context.getLanguage());
        this.passwordInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());

        buildTopControls();
        buildForm();
        applyThemeAndText();
    }

    private void buildTopControls() {
        HBox top = new HBox(UiStyles.SPACE_SM);
        top.setPadding(new Insets(UiStyles.SPACE_MD, UiStyles.SPACE_LG, 0, UiStyles.SPACE_LG));
        top.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        langButton.setOnAction(e -> context.toggleLanguage());
        themeButton.setOnAction(e -> context.toggleTheme());
        top.getChildren().addAll(spacer, langButton, themeButton);
        setTop(top);
    }

    private void buildForm() {
        card.setMaxWidth(560);
        card.setPrefWidth(560);
        titleLabel.setFont(UiStyles.FONT_TITLE);
        titleLabel.setWrapText(true);
        subtitleLabel.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(UiStyles.SPACE_MD);
        grid.setVgap(UiStyles.SPACE_SM);

        VBox col1 = new VBox(UiStyles.SPACE_XS, nameLabel, nameField, emailLabel, emailField,
                passwordLabel, passwordInput);
        VBox col2 = new VBox(UiStyles.SPACE_XS, phoneLabel, phoneField, dobLabel, dobPicker,
                genderLabel, genderBox);
        HBox.setHgrow(col1, Priority.ALWAYS);
        HBox.setHgrow(col2, Priority.ALWAYS);

        grid.add(col1, 0, 0);
        grid.add(col2, 1, 0);
        GridPane.setHgrow(col1, Priority.ALWAYS);
        GridPane.setHgrow(col2, Priority.ALWAYS);

        spinner.setPrefSize(18, 18);
        loadingBox.setAlignment(Pos.CENTER_LEFT);
        loadingBox.getChildren().addAll(spinner, loadingLabel);
        loadingBox.setVisible(false);
        loadingBox.setManaged(false);

        registerButton.setDefaultButton(true);
        registerButton.setOnAction(e -> handleRegister());
        backButton.setOnAction(e -> navigator.navigateTo(ScreenId.LOGIN));

        HBox actions = new HBox(UiStyles.SPACE_SM, registerButton, backButton);
        HBox.setHgrow(registerButton, Priority.ALWAYS);

        card.getChildren().addAll(
                heroImageBox, titleLabel, subtitleLabel, notificationBar,
                grid, addressLabel, addressField,
                loadingBox, actions
        );

        VBox wrapper = new VBox(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setPadding(new Insets(UiStyles.SPACE_LG));

        ScrollPane scroll = new ScrollPane(wrapper);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setBorder(javafx.scene.layout.Border.EMPTY);
        setCenter(scroll);
    }

    private void handleRegister() {
        notificationBar.hide();
        String name = nameField.getText();
        String email = emailField.getText();
        String password = passwordInput.getText();
        String phone = phoneField.getText();
        LocalDate dob = dobPicker.getValue();
        String gender = genderBox.getValue();
        String address = addressField.getText();

        setLoading(true);
        Task<Patient> task = new Task<>() {
            @Override
            protected Patient call() {
                return controller.registerPatient(name, email, password, phone, dob, gender, address);
            }
        };
        task.setOnSucceeded(ev -> {
            setLoading(false);
            Patient created = task.getValue();
            clearForm();
            notificationBar.show(NotificationBar.Level.SUCCESS,
                    context.tr("auth.register.success") + created.getId(),
                    context.getPalette(), context.getLanguage());
        });
        task.setOnFailed(ev -> {
            setLoading(false);
            Throwable err = task.getException();
            String msg = err != null && err.getMessage() != null
                    ? err.getMessage()
                    : context.tr("auth.requiredFields");
            notificationBar.show(NotificationBar.Level.ERROR, msg,
                    context.getPalette(), context.getLanguage());
        });
        Thread t = new Thread(task, "pg360-register");
        t.setDaemon(true);
        t.start();
    }

    private void clearForm() {
        nameField.clear();
        emailField.clear();
        passwordInput.clear();
        phoneField.clear();
        addressField.clear();
    }

    private void setLoading(boolean loading) {
        registerButton.setDisable(loading);
        backButton.setDisable(loading);
        loadingBox.setVisible(loading);
        loadingBox.setManaged(loading);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        if (getCenter() instanceof ScrollPane sp) {
            sp.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
            if (sp.getContent() instanceof Region wrapperRegion) {
                wrapperRegion.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
            }
            if (sp.lookup(".viewport") instanceof Region vp) {
                vp.setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
            }
        }
        UiComponents.styleCard(card, palette);
        card.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        heroImageBox.setAlignment(Pos.CENTER);
        heroImageBox.getChildren().setAll(
                HealthcareCards.framedImage(ImageAssetManager.ILL_PATIENT_CARE, 224, 126, UiStyles.RADIUS_SM, palette));

        langButton.setText(context.tr("common.lang.toggle"));
        themeButton.setText(context.tr(context.getThemeMode() == ThemeMode.LIGHT
                ? "common.theme.dark" : "common.theme.light"));
        UiComponents.styleSecondaryButton(langButton, palette);
        UiComponents.styleSecondaryButton(themeButton, palette);

        titleLabel.setText(context.tr("auth.register.title"));
        titleLabel.setGraphic(AppIcons.icon(AppIcons.IconType.LOGO_CROSS, 22, palette.getTeal()));
        titleLabel.setGraphicTextGap(8);
        titleLabel.setTextFill(palette.getPrimary());
        subtitleLabel.setText(context.tr("auth.register.subtitle"));
        subtitleLabel.setFont(UiStyles.FONT_SMALL);
        subtitleLabel.setTextFill(palette.getTextSecondary());

        styleFieldLabel(nameLabel, "auth.name", palette);
        styleFieldLabel(emailLabel, "auth.email", palette);
        styleFieldLabel(passwordLabel, "auth.password", palette);
        styleFieldLabel(phoneLabel, "auth.phone", palette);
        styleFieldLabel(dobLabel, "auth.dob", palette);
        styleFieldLabel(genderLabel, "auth.gender", palette);
        styleFieldLabel(addressLabel, "auth.address", palette);

        UiComponents.styleTextInput(nameField, palette);
        UiComponents.styleTextInput(emailField, palette);
        UiComponents.styleTextInput(phoneField, palette);
        UiComponents.styleTextInput(addressField, palette);
        UiComponents.styleDatePicker(dobPicker, palette);
        UiComponents.styleComboBox(genderBox, palette);

        String selectedGender = genderBox.getValue();
        genderBox.getItems().setAll(
                context.tr("auth.gender.female"),
                context.tr("auth.gender.male"),
                context.tr("auth.gender.other")
        );
        if (selectedGender != null && genderBox.getItems().contains(selectedGender)) {
            genderBox.setValue(selectedGender);
        } else {
            genderBox.getSelectionModel().selectFirst();
        }

        passwordInput.getPasswordField().setPromptText(context.tr("auth.passwordRuleHint"));
        passwordInput.getVisibleField().setPromptText(context.tr("auth.passwordRuleHint"));
        passwordInput.applyTheme(palette, context.getLanguage());

        loadingLabel.setText(context.tr("common.loading"));
        loadingLabel.setFont(UiStyles.FONT_SMALL);
        loadingLabel.setTextFill(palette.getTextSecondary());

        registerButton.setText(context.tr("auth.register.btn"));
        backButton.setText(context.tr("auth.backToLogin"));
        UiComponents.stylePrimaryButton(registerButton, palette);
        UiComponents.styleSecondaryButton(backButton, palette);

        notificationBar.applyTheme(palette, context.getLanguage());
    }

    private void styleFieldLabel(Label label, String key, ThemePalette palette) {
        label.setText(context.tr(key));
        label.setFont(UiStyles.FONT_BODY_BOLD);
        label.setTextFill(palette.getTextPrimary());
    }
}
