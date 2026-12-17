package com.pharmaguide360.gui.theme;

import javafx.scene.paint.Color;

/**
 * Healthcare visual identity color palette for Light and Dark modes using pure JavaFX {@link Color}
 * constants: Deep Navy Blue primary, Clinical Teal action accent, soft off-white canvas,
 * pure white cards, dark charcoal typography, and semantic status colors.
 */
public final class ThemePalette {
    private static final ThemePalette LIGHT = new ThemePalette(
            ThemeMode.LIGHT,
            Color.web("#F4F7FA"), // appBg (soft off-white)
            Color.web("#FFFFFF"), // surfaceBg (white cards)
            Color.web("#0A1E36"), // sidebarBg (deep navy blue)
            Color.web("#143559"), // sidebarHoverBg
            Color.web("#0F2D4E"), // primary (deep navy blue)
            Color.web("#091E36"), // primaryHover
            Color.web("#0D9488"), // teal (clinical teal accent)
            Color.web("#0F766E"), // tealHover
            Color.web("#CCFBF1"), // tealBg
            Color.web("#E6ECF2"), // secondaryBg
            Color.web("#D4DEE9"), // secondaryHoverBg
            Color.web("#1E293B"), // textPrimary (dark charcoal)
            Color.web("#64748B"), // textSecondary (muted gray)
            Color.web("#F8FAFC"), // textOnDark
            Color.web("#DCE4EE"), // border
            Color.web("#FFFFFF"), // inputBg
            Color.web("#1E293B"), // inputText
            Color.web("#15803D"), // success (green)
            Color.web("#DCFCE7"), // successBg
            Color.web("#B45309"), // warning (amber)
            Color.web("#FEF3C7"), // warningBg
            Color.web("#B91C1C"), // danger (red)
            Color.web("#FEE2E2"), // dangerBg
            Color.web("#0D9488"), // info (teal)
            Color.web("#E6FFFA"), // infoBg
            Color.web("#F8FAFC")  // tableAltRow
    );

    private static final ThemePalette DARK = new ThemePalette(
            ThemeMode.DARK,
            Color.web("#081320"), // appBg
            Color.web("#102236"), // surfaceBg
            Color.web("#050D17"), // sidebarBg
            Color.web("#16314E"), // sidebarHoverBg
            Color.web("#1E4E79"), // primary (navy)
            Color.web("#2B6CB0"), // primaryHover
            Color.web("#14B8A6"), // teal
            Color.web("#0D9488"), // tealHover
            Color.web("#134E4A"), // tealBg
            Color.web("#1B334E"), // secondaryBg
            Color.web("#264669"), // secondaryHoverBg
            Color.web("#F1F5F9"), // textPrimary
            Color.web("#94A3B8"), // textSecondary
            Color.web("#F8FAFC"), // textOnDark
            Color.web("#233B57"), // border
            Color.web("#E2E8F0"), // inputBg (high contrast for native JavaFX TextInputControl)
            Color.web("#0F172A"), // inputText
            Color.web("#22C55E"), // success
            Color.web("#14532D"), // successBg
            Color.web("#F59E0B"), // warning
            Color.web("#451A03"), // warningBg
            Color.web("#EF4444"), // danger
            Color.web("#450A0A"), // dangerBg
            Color.web("#2DD4BF"), // info (bright teal)
            Color.web("#113A47"), // infoBg
            Color.web("#152B44")  // tableAltRow
    );

    private final ThemeMode mode;
    private final Color appBg;
    private final Color surfaceBg;
    private final Color sidebarBg;
    private final Color sidebarHoverBg;
    private final Color primary;
    private final Color primaryHover;
    private final Color teal;
    private final Color tealHover;
    private final Color tealBg;
    private final Color secondaryBg;
    private final Color secondaryHoverBg;
    private final Color textPrimary;
    private final Color textSecondary;
    private final Color textOnDark;
    private final Color border;
    private final Color inputBg;
    private final Color inputText;
    private final Color success;
    private final Color successBg;
    private final Color warning;
    private final Color warningBg;
    private final Color danger;
    private final Color dangerBg;
    private final Color info;
    private final Color infoBg;
    private final Color tableAltRow;

    private ThemePalette(ThemeMode mode, Color appBg, Color surfaceBg, Color sidebarBg, Color sidebarHoverBg,
                         Color primary, Color primaryHover, Color teal, Color tealHover, Color tealBg,
                         Color secondaryBg, Color secondaryHoverBg,
                         Color textPrimary, Color textSecondary, Color textOnDark, Color border,
                         Color inputBg, Color inputText, Color success, Color successBg,
                         Color warning, Color warningBg, Color danger, Color dangerBg,
                         Color info, Color infoBg, Color tableAltRow) {
        this.mode = mode;
        this.appBg = appBg;
        this.surfaceBg = surfaceBg;
        this.sidebarBg = sidebarBg;
        this.sidebarHoverBg = sidebarHoverBg;
        this.primary = primary;
        this.primaryHover = primaryHover;
        this.teal = teal;
        this.tealHover = tealHover;
        this.tealBg = tealBg;
        this.secondaryBg = secondaryBg;
        this.secondaryHoverBg = secondaryHoverBg;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textOnDark = textOnDark;
        this.border = border;
        this.inputBg = inputBg;
        this.inputText = inputText;
        this.success = success;
        this.successBg = successBg;
        this.warning = warning;
        this.warningBg = warningBg;
        this.danger = danger;
        this.dangerBg = dangerBg;
        this.info = info;
        this.infoBg = infoBg;
        this.tableAltRow = tableAltRow;
    }

    public static ThemePalette of(ThemeMode mode) {
        return mode == ThemeMode.DARK ? DARK : LIGHT;
    }

    public ThemeMode getMode() { return mode; }
    public Color getAppBg() { return appBg; }
    public Color getSurfaceBg() { return surfaceBg; }
    public Color getSidebarBg() { return sidebarBg; }
    public Color getSidebarHoverBg() { return sidebarHoverBg; }
    public Color getPrimary() { return primary; }
    public Color getPrimaryHover() { return primaryHover; }
    public Color getTeal() { return teal; }
    public Color getTealHover() { return tealHover; }
    public Color getTealBg() { return tealBg; }
    public Color getSecondaryBg() { return secondaryBg; }
    public Color getSecondaryHoverBg() { return secondaryHoverBg; }
    public Color getTextPrimary() { return textPrimary; }
    public Color getTextSecondary() { return textSecondary; }
    public Color getTextOnDark() { return textOnDark; }
    public Color getBorder() { return border; }
    public Color getInputBg() { return inputBg; }
    public Color getInputText() { return inputText; }
    public Color getSuccess() { return success; }
    public Color getSuccessBg() { return successBg; }
    public Color getWarning() { return warning; }
    public Color getWarningBg() { return warningBg; }
    public Color getDanger() { return danger; }
    public Color getDangerBg() { return dangerBg; }
    public Color getInfo() { return info; }
    public Color getInfoBg() { return infoBg; }
    public Color getTableAltRow() { return tableAltRow; }
}
