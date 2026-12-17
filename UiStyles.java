package com.pharmaguide360.gui.theme;

import javafx.geometry.Insets;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Pure programmatic JavaFX styling constants and builders (zero CSS files, zero inline CSS strings).
 */
public final class UiStyles {
    public static final double RADIUS_SM = 7.0;
    public static final double RADIUS_MD = 12.0;
    public static final double RADIUS_LG = 16.0;
    public static final double RADIUS_PILL = 999.0;

    public static final double SPACE_XS = 6.0;
    public static final double SPACE_SM = 10.0;
    public static final double SPACE_MD = 16.0;
    public static final double SPACE_LG = 24.0;

    public static final Font FONT_HERO = Font.font("System", FontWeight.BOLD, 24);
    public static final Font FONT_TITLE = Font.font("System", FontWeight.BOLD, 20);
    public static final Font FONT_SUBTITLE = Font.font("System", FontWeight.SEMI_BOLD, 15.5);
    public static final Font FONT_CARD_VALUE = Font.font("System", FontWeight.BOLD, 25);
    public static final Font FONT_BODY = Font.font("System", FontWeight.NORMAL, 13.5);
    public static final Font FONT_BODY_BOLD = Font.font("System", FontWeight.BOLD, 13.5);
    public static final Font FONT_SMALL = Font.font("System", FontWeight.NORMAL, 12);
    public static final Font FONT_BADGE = Font.font("System", FontWeight.BOLD, 11);

    private UiStyles() {
    }

    public static Background solidBg(Color color, double radius) {
        return new Background(new BackgroundFill(color, new CornerRadii(radius), Insets.EMPTY));
    }

    public static Border strokeBorder(Color color, double radius, double width) {
        return new Border(new BorderStroke(color, BorderStrokeStyle.SOLID,
                new CornerRadii(radius), new BorderWidths(width)));
    }

    public static Border accentTopBorder(Color accent, Color outerBorder, double radius) {
        return new Border(new BorderStroke(
                accent, outerBorder, outerBorder, outerBorder,
                BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID, BorderStrokeStyle.SOLID,
                new CornerRadii(radius), new BorderWidths(3.5, 1, 1, 1), Insets.EMPTY));
    }

    public static DropShadow cardShadow(ThemePalette palette) {
        DropShadow shadow = new DropShadow();
        shadow.setRadius(12);
        shadow.setOffsetY(2.5);
        shadow.setColor(palette.getMode() == ThemeMode.DARK
                ? Color.rgb(0, 0, 0, 0.42)
                : Color.rgb(15, 45, 78, 0.07));
        return shadow;
    }
}
