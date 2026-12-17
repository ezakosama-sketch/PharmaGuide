package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.PasswordFieldWithToggle;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Profile editing and password change view shared across Patient, Doctor, and Admin roles.
 */
public class ProfileView extends VBox {
    private final AppContext context;
    private final DashboardController controller;
    private final MainShellView shell;

    private final VBox identityCardContainer = new VBox();
    private final VBox profileCard = new VBox(UiStyles.SPACE_SM);
    private final Label profileTitle = new Label();
    private final Label summaryLabel = new Label();
    private final Label nameLabel = new Label();
    private final TextField nameField = new TextField();
    private final Label phoneLabel = new Label();
    private final TextField phoneField = new TextField();
    private final Label addressLabel = new Label();
    private final TextField addressField = new TextField();
    private final Label specLabel = new Label();
    private final TextField specField = new TextField();
    private final Label feeLabel = new Label();
    private final TextField feeField = new TextField();
    private final Button saveProfileBtn = new Button();

    private final VBox passwordCard = new VBox(UiStyles.SPACE_SM);
    private final Label passwordTitle = new Label();
    private final Label currentPassLabel = new Label();
    private final PasswordFieldWithToggle currentPassInput;
    private final Label newPassLabel = new Label();
    private final PasswordFieldWithToggle newPassInput;
    private final Label confirmPassLabel = new Label();
    private final PasswordFieldWithToggle confirmPassInput;
    private final Button changePassBtn = new Button();

    public ProfileView(AppContext context, DashboardController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        this.currentPassInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());
        this.newPassInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());
        this.confirmPassInput = new PasswordFieldWithToggle("", context.getPalette(), context.getLanguage());

        setSpacing(UiStyles.SPACE_MD);
        buildProfileCard();
        buildPasswordCard();
        getChildren().addAll(profileCard, passwordCard);
        populateFromCurrentUser();
    }

    private void buildProfileCard() {
        summaryLabel.setWrapText(true);
        saveProfileBtn.setOnAction(e -> handleSaveProfile());
        profileCard.getChildren().addAll(
                profileTitle, summaryLabel, identityCardContainer,
                nameLabel, nameField,
                phoneLabel, phoneField,
                addressLabel, addressField,
                specLabel, specField,
                feeLabel, feeField,
                saveProfileBtn
        );
    }

    private void buildPasswordCard() {
        changePassBtn.setOnAction(e -> handleChangePassword());
        passwordCard.getChildren().addAll(
                passwordTitle,
                currentPassLabel, currentPassInput,
                newPassLabel, newPassInput,
                confirmPassLabel, confirmPassInput,
                changePassBtn
        );
    }

    private void populateFromCurrentUser() {
        User user = context.getSessionContext().getCurrentUser();
        if (user == null) {
            return;
        }
        nameField.setText(user.getName());
        phoneField.setText(user.getPhone());

        boolean isPatient = user instanceof Patient;
        boolean isDoctor = user instanceof Doctor;
        addressLabel.setVisible(isPatient);
        addressLabel.setManaged(isPatient);
        addressField.setVisible(isPatient);
        addressField.setManaged(isPatient);
        if (isPatient) {
            addressField.setText(((Patient) user).getAddress());
        }

        specLabel.setVisible(isDoctor);
        specLabel.setManaged(isDoctor);
        specField.setVisible(isDoctor);
        specField.setManaged(isDoctor);
        feeLabel.setVisible(isDoctor);
        feeLabel.setManaged(isDoctor);
        feeField.setVisible(isDoctor);
        feeField.setManaged(isDoctor);
        if (isDoctor) {
            Doctor doc = (Doctor) user;
            specField.setText(doc.getSpecialization());
            feeField.setText(doc.getConsultationFee().toPlainString());
        }
        applyThemeAndText();
    }

    private String formatLocalizedSummary(User user) {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder();
        sb.append(context.tr("col.id")).append(": ").append(user.getId()).append(nl);
        sb.append(context.tr("auth.name")).append(": ").append(user.getName()).append(nl);
        sb.append(context.tr("col.role")).append(": ")
                .append(context.tr("role." + user.getRole().name())).append(nl);
        sb.append(context.tr("auth.email")).append(": ").append(user.getEmail()).append(nl);
        sb.append(context.tr("auth.phone")).append(": ").append(user.getPhone()).append(nl);
        sb.append(context.tr("col.active")).append(": ")
                .append(context.tr(user.isActive() ? "common.yes" : "common.no"));
        if (user instanceof Patient p) {
            sb.append(nl).append(context.tr("auth.dob")).append(": ").append(p.getDateOfBirth());
            sb.append(nl).append(context.tr("auth.gender")).append(": ").append(p.getGender());
            sb.append(nl).append(context.tr("auth.address")).append(": ").append(p.getAddress());
        } else if (user instanceof Doctor d) {
            sb.append(nl).append(context.tr("profile.specialization")).append(": ").append(d.getSpecialization());
            sb.append(nl).append(context.tr("appt.experience")).append(": ")
                    .append(d.getExperienceYears()).append(" ").append(context.tr("appt.years"));
            sb.append(nl).append(context.tr("profile.fee")).append(": ").append(d.getConsultationFee());
        } else if (user instanceof Admin a) {
            sb.append(nl).append(context.tr("profile.adminLevel")).append(": ").append(a.getAdminLevel());
        }
        return sb.toString();
    }

    private void handleSaveProfile() {
        try {
            controller.updateCurrentUserProfile(
                    nameField.getText(),
                    phoneField.getText(),
                    addressField.getText(),
                    specField.getText(),
                    feeField.getText()
            );
            populateFromCurrentUser();
            shell.applyThemeAndText();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("profile.updated"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleChangePassword() {
        try {
            controller.changeCurrentUserPassword(
                    currentPassInput.getText(),
                    newPassInput.getText(),
                    confirmPassInput.getText()
            );
            currentPassInput.clear();
            newPassInput.clear();
            confirmPassInput.clear();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("profile.passwordChanged"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        User currentForCard = context.getSessionContext().getCurrentUser();
        identityCardContainer.getChildren().clear();
        if (currentForCard instanceof Patient pCard) {
            identityCardContainer.getChildren().add(HealthcareCards.patientProfileCard(
                    pCard, context.getLanguage(), palette));
        } else if (currentForCard instanceof Doctor dCard) {
            identityCardContainer.getChildren().add(HealthcareCards.doctorCard(
                    dCard, context.getLanguage(), palette, null));
        } else if (currentForCard != null) {
            identityCardContainer.getChildren().add(HealthcareCards.sectionBanner(
                    currentForCard.getName(),
                    context.tr("profile.adminCardTitle"),
                    AppIcons.IconType.PROFILE,
                    ImageAssetManager.HOSP_MEDICAL_CENTER,
                    context.tr("role." + currentForCard.getRole().name()),
                    BadgeTone.NAVY,
                    palette));
        }
        UiComponents.styleCard(profileCard, palette);
        UiComponents.styleCard(passwordCard, palette);
        profileCard.setBorder(UiStyles.accentTopBorder(palette.getPrimary(), palette.getBorder(), UiStyles.RADIUS_MD));
        passwordCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));

        profileTitle.setText(context.tr("profile.details"));
        profileTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PROFILE, 18, palette.getPrimary()));
        profileTitle.setGraphicTextGap(8);
        profileTitle.setFont(UiStyles.FONT_SUBTITLE);
        profileTitle.setTextFill(palette.getTextPrimary());
        User current = context.getSessionContext().getCurrentUser();
        if (current != null) {
            summaryLabel.setText(formatLocalizedSummary(current));
        }
        summaryLabel.setFont(UiStyles.FONT_SMALL);
        summaryLabel.setTextFill(palette.getTextSecondary());

        styleLabel(nameLabel, "auth.name", palette);
        styleLabel(phoneLabel, "auth.phone", palette);
        styleLabel(addressLabel, "auth.address", palette);
        styleLabel(specLabel, "profile.specialization", palette);
        styleLabel(feeLabel, "profile.fee", palette);

        UiComponents.styleTextInput(nameField, palette);
        UiComponents.styleTextInput(phoneField, palette);
        UiComponents.styleTextInput(addressField, palette);
        UiComponents.styleTextInput(specField, palette);
        UiComponents.styleTextInput(feeField, palette);

        saveProfileBtn.setText(context.tr("profile.updateBtn"));
        UiComponents.stylePrimaryButton(saveProfileBtn, palette);

        passwordTitle.setText(context.tr("profile.changePassword"));
        passwordTitle.setGraphic(AppIcons.icon(AppIcons.IconType.SHIELD, 18, palette.getTeal()));
        passwordTitle.setGraphicTextGap(8);
        passwordTitle.setFont(UiStyles.FONT_SUBTITLE);
        passwordTitle.setTextFill(palette.getTextPrimary());
        styleLabel(currentPassLabel, "profile.currentPassword", palette);
        styleLabel(newPassLabel, "auth.newPassword", palette);
        styleLabel(confirmPassLabel, "auth.confirmPassword", palette);
        currentPassInput.applyTheme(palette, context.getLanguage());
        newPassInput.applyTheme(palette, context.getLanguage());
        confirmPassInput.applyTheme(palette, context.getLanguage());
        changePassBtn.setText(context.tr("profile.changePasswordBtn"));
        UiComponents.styleTealButton(changePassBtn, palette);
    }

    private void styleLabel(Label label, String key, ThemePalette palette) {
        label.setText(context.tr(key));
        label.setFont(UiStyles.FONT_BODY_BOLD);
        label.setTextFill(palette.getTextPrimary());
    }
}
