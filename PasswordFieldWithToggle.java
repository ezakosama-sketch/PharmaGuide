package com.pharmaguide360.gui.components;

import com.pharmaguide360.gui.theme.I18n;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;

/**
 * Reusable password field with a synchronized plain-text toggle button (pure JavaFX, no CSS).
 */
public class PasswordFieldWithToggle extends HBox {
    private final PasswordField passwordField = new PasswordField();
    private final TextField visibleField = new TextField();
    private final Button toggleButton = new Button();
    private boolean revealed;

    public PasswordFieldWithToggle(String promptText, ThemePalette palette, Language language) {
        setSpacing(UiStyles.SPACE_XS);
        setAlignment(Pos.CENTER_LEFT);

        passwordField.setPromptText(promptText);
        visibleField.setPromptText(promptText);
        visibleField.setVisible(false);
        visibleField.setManaged(false);
        passwordField.textProperty().bindBidirectional(visibleField.textProperty());

        StackPane inputStack = new StackPane(passwordField, visibleField);
        HBox.setHgrow(inputStack, Priority.ALWAYS);

        toggleButton.setOnAction(e -> setRevealed(!revealed, language));
        getChildren().addAll(inputStack, toggleButton);
        applyTheme(palette, language);
    }

    public void setRevealed(boolean reveal, Language language) {
        this.revealed = reveal;
        visibleField.setVisible(reveal);
        visibleField.setManaged(reveal);
        passwordField.setVisible(!reveal);
        passwordField.setManaged(!reveal);
        toggleButton.setText(I18n.get(language, reveal ? "common.hide" : "common.show"));
    }

    public void applyTheme(ThemePalette palette, Language language) {
        UiComponents.styleTextInput(passwordField, palette);
        UiComponents.styleTextInput(visibleField, palette);
        UiComponents.styleSecondaryButton(toggleButton, palette);
        toggleButton.setMinWidth(72);
        toggleButton.setText(I18n.get(language, revealed ? "common.hide" : "common.show"));
    }

    public String getText() {
        return passwordField.getText();
    }

    public void clear() {
        passwordField.clear();
    }

    public PasswordField getPasswordField() {
        return passwordField;
    }

    public TextField getVisibleField() {
        return visibleField;
    }

    public Button getToggleButton() {
        return toggleButton;
    }

    public boolean isRevealed() {
        return revealed;
    }
}
