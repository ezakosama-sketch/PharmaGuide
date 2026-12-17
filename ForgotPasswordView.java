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
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Forgot Password screen connected to {@link AuthController#resetForgottenPassword}.
 */
public class ForgotPasswordView extends BorderPane {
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

    private final Label emailLabel = new Label();
    private final TextField emailField = new TextField();
    private final Label phoneLabel = new Label();
    private final TextField phoneField = new TextField();
    private final Label newPassLabel = new Label();
    private final PasswordFieldWithToggle newPasswordInput;
    private final Label confirmPassLabel = new Label();
    private final PasswordFieldWithToggle confirmPasswordInput;

    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Label loadingLabel = new Label();
    private final HBox loadingBox = new HBox(UiStyles.SPACE_XS);
    private final Button resetButton = new Button();
    private final Button backButton = new Button();

    public ForgotPasswordView(AppContext context, NavigationManager navigator, AuthController controller) {
        this.context = context;
        this.navigator = navigator;
        this.controller = controller;
        this.notificationBar = new NotificationBar(context.getPalette(), context.getLanguage());
        this.newPasswordInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());
        this.confirmPasswordInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());

        buildTopControls();
        buildCenterCard();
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

    private void buildCenterCard() {
        card.setMaxWidth(460);
        card.setPrefWidth(460);

        titleLabel.setFont(UiStyles.FONT_TITLE);
        titleLabel.setWrapText(true);
        subtitleLabel.setWrapText(true);

        spinner.setPrefSize(18, 18);
        loadingBox.setAlignment(Pos.CENTER_LEFT);
        loadingBox.getChildren().addAll(spinner, loadingLabel);
        loadingBox.setVisible(false);
        loadingBox.setManaged(false);

        resetButton.setDefaultButton(true);
        resetButton.setOnAction(e -> handleReset());
        backButton.setOnAction(e -> navigator.navigateTo(ScreenId.LOGIN));

        HBox actions = new HBox(UiStyles.SPACE_SM, resetButton, backButton);
        HBox.setHgrow(resetButton, Priority.ALWAYS);

        card.getChildren().addAll(
                heroImageBox, titleLabel, subtitleLabel, notificationBar,
                emailLabel, emailField,
                phoneLabel, phoneField,
                newPassLabel, newPasswordInput,
                confirmPassLabel, confirmPasswordInput,
                loadingBox, actions
        );

        VBox wrapper = new VBox(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setPadding(new Insets(UiStyles.SPACE_LG));
        setCenter(wrapper);
    }

    private void handleReset() {
        notificationBar.hide();
        String email = emailField.getText();
        String phone = phoneField.getText();
        String newPass = newPasswordInput.getText();
        String confirmPass = confirmPasswordInput.getText();

        setLoading(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                controller.resetForgottenPassword(email, phone, newPass, confirmPass);
                return null;
            }
        };
        task.setOnSucceeded(ev -> {
            setLoading(false);
            newPasswordInput.clear();
            confirmPasswordInput.clear();
            notificationBar.show(NotificationBar.Level.SUCCESS, context.tr("auth.forgot.success"),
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
        Thread t = new Thread(task, "pg360-forgot-password");
        t.setDaemon(true);
        t.start();
    }

    private void setLoading(boolean loading) {
        resetButton.setDisable(loading);
        backButton.setDisable(loading);
        loadingBox.setVisible(loading);
        loadingBox.setManaged(loading);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        setBackground(UiStyles.solidBg(palette.getAppBg(), 0));
        UiComponents.styleCard(card, palette);
        card.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        heroImageBox.setAlignment(Pos.CENTER);
        heroImageBox.getChildren().setAll(
                HealthcareCards.framedImage(ImageAssetManager.ILL_MEDICAL_RECORDS, 224, 126, UiStyles.RADIUS_SM, palette));

        langButton.setText(context.tr("common.lang.toggle"));
        themeButton.setText(context.tr(context.getThemeMode() == ThemeMode.LIGHT
                ? "common.theme.dark" : "common.theme.light"));
        UiComponents.styleSecondaryButton(langButton, palette);
        UiComponents.styleSecondaryButton(themeButton, palette);

        titleLabel.setText(context.tr("auth.forgot.title"));
        titleLabel.setGraphic(AppIcons.icon(AppIcons.IconType.SHIELD, 22, palette.getTeal()));
        titleLabel.setGraphicTextGap(8);
        titleLabel.setTextFill(palette.getPrimary());
        subtitleLabel.setText(context.tr("auth.forgot.subtitle"));
        subtitleLabel.setFont(UiStyles.FONT_SMALL);
        subtitleLabel.setTextFill(palette.getTextSecondary());

        styleFieldLabel(emailLabel, "auth.email", palette);
        styleFieldLabel(phoneLabel, "auth.phone", palette);
        styleFieldLabel(newPassLabel, "auth.newPassword", palette);
        styleFieldLabel(confirmPassLabel, "auth.confirmPassword", palette);

        UiComponents.styleTextInput(emailField, palette);
        UiComponents.styleTextInput(phoneField, palette);
        newPasswordInput.applyTheme(palette, context.getLanguage());
        confirmPasswordInput.applyTheme(palette, context.getLanguage());

        loadingLabel.setText(context.tr("common.loading"));
        loadingLabel.setFont(UiStyles.FONT_SMALL);
        loadingLabel.setTextFill(palette.getTextSecondary());

        resetButton.setText(context.tr("auth.forgot.btn"));
        backButton.setText(context.tr("auth.backToLogin"));
        UiComponents.stylePrimaryButton(resetButton, palette);
        UiComponents.styleSecondaryButton(backButton, palette);

        notificationBar.applyTheme(palette, context.getLanguage());
    }

    private void styleFieldLabel(Label label, String key, ThemePalette palette) {
        label.setText(context.tr(key));
        label.setFont(UiStyles.FONT_BODY_BOLD);
        label.setTextFill(palette.getTextPrimary());
    }
}
