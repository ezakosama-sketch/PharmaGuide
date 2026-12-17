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
import com.pharmaguide360.users.User;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Login screen with validation feedback, loading indicator, password visibility toggle,
 * theme/language switchers, and navigation to registration & password reset.
 */
public class LoginView extends BorderPane {
    private final AppContext context;
    private final NavigationManager navigator;
    private final AuthController controller;

    private final Button langButton = new Button();
    private final Button themeButton = new Button();
    private final Label testModeBadge = new Label();
    private final VBox card = new VBox(UiStyles.SPACE_MD);
    private final VBox heroImageBox = new VBox();
    private final HBox brandHeader = new HBox(UiStyles.SPACE_SM);
    private final Label titleLabel = new Label();
    private final Label subtitleLabel = new Label();
    private final NotificationBar notificationBar;

    private final Label emailLabel = new Label();
    private final TextField emailField = new TextField();
    private final Label passwordLabel = new Label();
    private final PasswordFieldWithToggle passwordInput;
    private final CheckBox rememberEmailCheck = new CheckBox();

    private final Button signInButton = new Button();
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Label loadingLabel = new Label();
    private final HBox loadingBox = new HBox(UiStyles.SPACE_XS);

    private final Button registerLinkBtn = new Button();
    private final Button forgotLinkBtn = new Button();
    private final Label disclaimerLabel = new Label();

    public LoginView(AppContext context, NavigationManager navigator, AuthController controller) {
        this.context = context;
        this.navigator = navigator;
        this.controller = controller;
        this.notificationBar = new NotificationBar(context.getPalette(), context.getLanguage());
        this.passwordInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());

        buildTopControls();
        buildCenterCard();
        applyThemeAndText();
    }

    private void buildTopControls() {
        HBox top = new HBox(UiStyles.SPACE_SM);
        top.setPadding(new Insets(UiStyles.SPACE_MD, UiStyles.SPACE_LG, 0, UiStyles.SPACE_LG));
        top.setAlignment(Pos.CENTER_RIGHT);

        Label brand = new Label();
        brand.textProperty().bind(titleLabel.textProperty());
        brand.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        langButton.setOnAction(e -> context.toggleLanguage());
        themeButton.setOnAction(e -> context.toggleTheme());

        top.getChildren().addAll(testModeBadge, spacer, langButton, themeButton);
        setTop(top);
    }

    private void buildCenterCard() {
        card.setMaxWidth(450);
        card.setPrefWidth(450);

        brandHeader.setAlignment(Pos.CENTER_LEFT);
        titleLabel.setFont(UiStyles.FONT_HERO);
        titleLabel.setWrapText(true);
        subtitleLabel.setWrapText(true);

        spinner.setPrefSize(18, 18);
        loadingBox.setAlignment(Pos.CENTER_LEFT);
        loadingBox.getChildren().addAll(spinner, loadingLabel);
        loadingBox.setVisible(false);
        loadingBox.setManaged(false);

        signInButton.setMaxWidth(Double.MAX_VALUE);
        signInButton.setDefaultButton(true);
        signInButton.setOnAction(e -> handleLogin());

        registerLinkBtn.setMaxWidth(Double.MAX_VALUE);
        registerLinkBtn.setOnAction(e -> navigator.navigateTo(ScreenId.REGISTER));

        forgotLinkBtn.setMaxWidth(Double.MAX_VALUE);
        forgotLinkBtn.setOnAction(e -> navigator.navigateTo(ScreenId.FORGOT_PASSWORD));

        HBox secondaryActions = new HBox(UiStyles.SPACE_SM, registerLinkBtn, forgotLinkBtn);
        HBox.setHgrow(registerLinkBtn, Priority.ALWAYS);
        HBox.setHgrow(forgotLinkBtn, Priority.ALWAYS);

        disclaimerLabel.setWrapText(true);

        rememberEmailCheck.setSelected(false);

        card.getChildren().addAll(
                heroImageBox,
                brandHeader,
                subtitleLabel,
                notificationBar,
                emailLabel, emailField,
                passwordLabel, passwordInput,
                rememberEmailCheck,
                loadingBox,
                signInButton,
                secondaryActions,
                disclaimerLabel
        );

        VBox wrapper = new VBox(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setPadding(new Insets(UiStyles.SPACE_LG));
        setCenter(wrapper);
    }

    private void handleLogin() {
        notificationBar.hide();
        String email = emailField.getText();
        String password = passwordInput.getText();
        setLoading(true);

        Task<User> task = new Task<>() {
            @Override
            protected User call() {
                return controller.login(email, password);
            }
        };
        task.setOnSucceeded(ev -> {
            setLoading(false);
            clearCredentials(true);
            navigator.navigateToDashboardForCurrentUser();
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
        Thread t = new Thread(task, "pg360-login");
        t.setDaemon(true);
        t.start();
    }

    public void showBanner(NotificationBar.Level level, String message) {
        notificationBar.show(level, message, context.getPalette(), context.getLanguage());
    }

    /** Clears sensitive credentials on logout or login screen entry (respecting optional Remember Email). */
    public void resetOnNavigate() {
        notificationBar.hide();
        clearCredentials(true);
    }

    private void clearCredentials(boolean respectRememberEmail) {
        passwordInput.clear();
        if (!respectRememberEmail || !rememberEmailCheck.isSelected()) {
            emailField.clear();
        }
    }

    private void setLoading(boolean loading) {
        signInButton.setDisable(loading);
        registerLinkBtn.setDisable(loading);
        forgotLinkBtn.setDisable(loading);
        loadingBox.setVisible(loading);
        loadingBox.setManaged(loading);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        UiComponents.styleCard(card, palette);
        card.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));

        boolean isTest = context.isTestEnvironment();
        testModeBadge.setVisible(isTest);
        testModeBadge.setManaged(isTest);
        if (isTest) {
            testModeBadge.setText(context.tr("app.testModeBadge"));
            testModeBadge.setFont(UiStyles.FONT_BADGE);
            testModeBadge.setTextFill(palette.getTeal());
            testModeBadge.setBackground(UiStyles.solidBg(palette.getTealBg(), UiStyles.RADIUS_PILL));
            testModeBadge.setPadding(new Insets(4, 12, 4, 12));
        }

        langButton.setText(context.tr("common.lang.toggle"));
        themeButton.setText(context.tr(context.getThemeMode() == ThemeMode.LIGHT
                ? "common.theme.dark" : "common.theme.light"));
        UiComponents.styleSecondaryButton(langButton, palette);
        UiComponents.styleSecondaryButton(themeButton, palette);

        titleLabel.setText(context.tr("auth.login.title"));
        titleLabel.setTextFill(palette.getPrimary());
        heroImageBox.setAlignment(Pos.CENTER);
        heroImageBox.getChildren().setAll(
                HealthcareCards.framedImage(ImageAssetManager.HOSP_MEDICAL_CENTER, 240, 135, UiStyles.RADIUS_SM, palette));
        brandHeader.getChildren().setAll(
                AppIcons.icon(AppIcons.IconType.LOGO_CROSS, 28, palette.getTeal()),
                titleLabel);
        subtitleLabel.setText(context.tr("auth.login.subtitle"));
        subtitleLabel.setFont(UiStyles.FONT_SMALL);
        subtitleLabel.setTextFill(palette.getTextSecondary());

        emailLabel.setText(context.tr("auth.email"));
        emailLabel.setFont(UiStyles.FONT_BODY_BOLD);
        emailLabel.setTextFill(palette.getTextPrimary());
        emailField.setPromptText(context.tr("auth.emailPlaceholder"));
        UiComponents.styleTextInput(emailField, palette);

        passwordLabel.setText(context.tr("auth.password"));
        passwordLabel.setFont(UiStyles.FONT_BODY_BOLD);
        passwordLabel.setTextFill(palette.getTextPrimary());
        passwordInput.getPasswordField().setPromptText(context.tr("auth.password"));
        passwordInput.getVisibleField().setPromptText(context.tr("auth.password"));
        passwordInput.applyTheme(palette, context.getLanguage());

        rememberEmailCheck.setText(context.tr("auth.rememberEmail"));
        UiComponents.styleCheckBox(rememberEmailCheck, palette);

        loadingLabel.setText(context.tr("common.loading"));
        loadingLabel.setFont(UiStyles.FONT_SMALL);
        loadingLabel.setTextFill(palette.getTextSecondary());

        signInButton.setText(context.tr("auth.login.btn"));
        UiComponents.stylePrimaryButton(signInButton, palette);

        registerLinkBtn.setText(context.tr("auth.register.link"));
        forgotLinkBtn.setText(context.tr("auth.forgot.link"));
        UiComponents.styleSecondaryButton(registerLinkBtn, palette);
        UiComponents.styleSecondaryButton(forgotLinkBtn, palette);

        disclaimerLabel.setText(context.tr("app.disclaimer"));
        disclaimerLabel.setFont(UiStyles.FONT_SMALL);
        disclaimerLabel.setTextFill(palette.getTextSecondary());

        notificationBar.applyTheme(palette, context.getLanguage());
    }

    public TextField getEmailField() {
        return emailField;
    }

    public PasswordFieldWithToggle getPasswordInput() {
        return passwordInput;
    }

    public Button getSignInButton() {
        return signInButton;
    }

    public CheckBox getRememberEmailCheck() {
        return rememberEmailCheck;
    }
}
