package com.pharmaguide360.gui.components;

import com.pharmaguide360.gui.theme.I18n;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/**
 * Reusable notification banner supporting INFO, SUCCESS, WARNING, and ERROR severity levels.
 */
public class NotificationBar extends HBox {
    public enum Level {
        INFO, SUCCESS, WARNING, ERROR
    }

    private final Label messageLabel = new Label();
    private final Button dismissButton = new Button();
    private Level currentLevel = Level.INFO;

    public NotificationBar(ThemePalette palette, Language language) {
        setSpacing(UiStyles.SPACE_SM);
        setPadding(new Insets(10, 14, 10, 14));
        setAlignment(Pos.CENTER_LEFT);
        messageLabel.setWrapText(true);
        messageLabel.setMinWidth(0);
        messageLabel.setFont(UiStyles.FONT_BODY_BOLD);
        HBox.setHgrow(messageLabel, Priority.ALWAYS);

        dismissButton.setMinWidth(Region.USE_PREF_SIZE);
        dismissButton.setOnAction(e -> hide());
        getChildren().addAll(messageLabel, dismissButton);
        hide();
        applyTheme(palette, language);
    }

    public void show(Level level, String message, ThemePalette palette, Language language) {
        this.currentLevel = level == null ? Level.INFO : level;
        messageLabel.setText(message);
        setVisible(true);
        setManaged(true);
        applyTheme(palette, language);
    }

    public void hide() {
        setVisible(false);
        setManaged(false);
    }

    public void applyTheme(ThemePalette palette, Language language) {
        Color bg;
        Color fg;
        switch (currentLevel) {
            case SUCCESS -> {
                bg = palette.getSuccessBg();
                fg = palette.getSuccess();
            }
            case WARNING -> {
                bg = palette.getWarningBg();
                fg = palette.getWarning();
            }
            case ERROR -> {
                bg = palette.getDangerBg();
                fg = palette.getDanger();
            }
            default -> {
                bg = palette.getInfoBg();
                fg = palette.getInfo();
            }
        }
        setBackground(UiStyles.solidBg(bg, UiStyles.RADIUS_MD));
        setBorder(UiStyles.strokeBorder(fg, UiStyles.RADIUS_MD, 1.0));
        messageLabel.setTextFill(fg);
        dismissButton.setText(I18n.get(language, "common.dismiss"));
        UiComponents.styleSecondaryButton(dismissButton, palette);
    }
}
