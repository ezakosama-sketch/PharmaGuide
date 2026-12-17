package com.pharmaguide360.gui.components;

import com.pharmaguide360.gui.components.AppIcons.IconType;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.chart.Chart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Reusable pure-JavaFX design system components, badges, cards, charts, empty states,
 * confirmation dialogs, and responsive table/list sizing (zero FXML, zero CSS).
 */
public final class UiComponents {
    public enum BadgeTone {
        NAVY, TEAL, SUCCESS, WARNING, DANGER, NEUTRAL
    }

    public static final double TABLE_HEADER_HEIGHT = 36.0;
    public static final double TABLE_ROW_HEIGHT = 34.0;
    public static final double TABLE_BORDER_PADDING = 6.0;
    public static final int DEFAULT_MIN_TABLE_ROWS = 2;
    public static final int DEFAULT_MAX_TABLE_ROWS = 8;
    private static final String TABLE_SIZER_INSTALLED_KEY = "pg360.tableSizerInstalled";
    private static final String LIST_SIZER_INSTALLED_KEY = "pg360.listSizerInstalled";

    private UiComponents() {
    }

    public static Button primaryButton(String text, ThemePalette palette) {
        Button button = new Button(text);
        stylePrimaryButton(button, palette);
        return button;
    }

    public static void stylePrimaryButton(Button button, ThemePalette palette) {
        button.setFont(UiStyles.FONT_BODY_BOLD);
        button.setTextFill(Color.WHITE);
        button.setPadding(new Insets(9, 18, 9, 18));
        button.setCursor(Cursor.HAND);
        button.setBackground(UiStyles.solidBg(palette.getPrimary(), UiStyles.RADIUS_SM));
        button.setBorder(UiStyles.strokeBorder(palette.getPrimary(), UiStyles.RADIUS_SM, 1));
        button.setOnMouseEntered(e -> button.setBackground(
                UiStyles.solidBg(palette.getPrimaryHover(), UiStyles.RADIUS_SM)));
        button.setOnMouseExited(e -> button.setBackground(
                UiStyles.solidBg(palette.getPrimary(), UiStyles.RADIUS_SM)));
    }

    public static void styleTealButton(Button button, ThemePalette palette) {
        button.setFont(UiStyles.FONT_BODY_BOLD);
        button.setTextFill(Color.WHITE);
        button.setPadding(new Insets(9, 18, 9, 18));
        button.setCursor(Cursor.HAND);
        button.setBackground(UiStyles.solidBg(palette.getTeal(), UiStyles.RADIUS_SM));
        button.setBorder(UiStyles.strokeBorder(palette.getTeal(), UiStyles.RADIUS_SM, 1));
        button.setOnMouseEntered(e -> button.setBackground(
                UiStyles.solidBg(palette.getTealHover(), UiStyles.RADIUS_SM)));
        button.setOnMouseExited(e -> button.setBackground(
                UiStyles.solidBg(palette.getTeal(), UiStyles.RADIUS_SM)));
    }

    public static Button secondaryButton(String text, ThemePalette palette) {
        Button button = new Button(text);
        styleSecondaryButton(button, palette);
        return button;
    }

    public static void styleSecondaryButton(Button button, ThemePalette palette) {
        button.setFont(UiStyles.FONT_BODY_BOLD);
        button.setTextFill(palette.getTextPrimary());
        button.setPadding(new Insets(8, 14, 8, 14));
        button.setCursor(Cursor.HAND);
        button.setBackground(UiStyles.solidBg(palette.getSecondaryBg(), UiStyles.RADIUS_SM));
        button.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_SM, 1));
        button.setOnMouseEntered(e -> button.setBackground(
                UiStyles.solidBg(palette.getSecondaryHoverBg(), UiStyles.RADIUS_SM)));
        button.setOnMouseExited(e -> button.setBackground(
                UiStyles.solidBg(palette.getSecondaryBg(), UiStyles.RADIUS_SM)));
    }

    public static void styleDangerButton(Button button, ThemePalette palette) {
        button.setFont(UiStyles.FONT_BODY_BOLD);
        button.setTextFill(Color.WHITE);
        button.setPadding(new Insets(8, 14, 8, 14));
        button.setCursor(Cursor.HAND);
        button.setBackground(UiStyles.solidBg(palette.getDanger(), UiStyles.RADIUS_SM));
        button.setBorder(UiStyles.strokeBorder(palette.getDanger(), UiStyles.RADIUS_SM, 1));
    }

    public static void styleSidebarButton(Button button, boolean active, ThemePalette palette) {
        styleSidebarButton(button, null, active, palette);
    }

    public static void styleSidebarButton(Button button, IconType iconType, boolean active, ThemePalette palette) {
        button.setFont(UiStyles.FONT_BODY_BOLD);
        button.setTextFill(palette.getTextOnDark());
        button.setAlignment(Pos.CENTER_LEFT);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setWrapText(true);
        button.setMinHeight(Region.USE_PREF_SIZE);
        button.setGraphicTextGap(10);
        button.setPadding(new Insets(9, 13, 9, 13));
        button.setCursor(Cursor.HAND);
        if (iconType != null) {
            button.setGraphic(AppIcons.icon(iconType, 15,
                    active ? Color.WHITE : palette.getTeal()));
        }
        Color base = active ? palette.getTeal() : palette.getSidebarBg();
        button.setBackground(UiStyles.solidBg(base, UiStyles.RADIUS_SM));
        button.setBorder(active
                ? UiStyles.strokeBorder(palette.getTeal(), UiStyles.RADIUS_SM, 1)
                : UiStyles.strokeBorder(Color.TRANSPARENT, UiStyles.RADIUS_SM, 1));
        button.setOnMouseEntered(e -> {
            if (!active) {
                button.setBackground(UiStyles.solidBg(palette.getSidebarHoverBg(), UiStyles.RADIUS_SM));
            }
        });
        button.setOnMouseExited(e -> button.setBackground(UiStyles.solidBg(base, UiStyles.RADIUS_SM)));
    }

    public static void styleTextInput(TextInputControl input, ThemePalette palette) {
        input.setFont(UiStyles.FONT_BODY);
        input.setPadding(new Insets(8, 11, 8, 11));
        input.setBackground(UiStyles.solidBg(palette.getInputBg(), UiStyles.RADIUS_SM));
        input.setBorder(UiStyles.strokeBorder(
                input.isFocused() ? palette.getTeal() : palette.getBorder(), UiStyles.RADIUS_SM, 1.2));
        input.focusedProperty().addListener((obs, oldVal, focused) ->
                input.setBorder(UiStyles.strokeBorder(
                        focused ? palette.getTeal() : palette.getBorder(), UiStyles.RADIUS_SM,
                        focused ? 1.8 : 1.2)));
    }

    public static <T> void styleComboBox(ComboBox<T> comboBox, ThemePalette palette) {
        comboBox.setBackground(UiStyles.solidBg(palette.getInputBg(), UiStyles.RADIUS_SM));
        comboBox.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_SM, 1.2));
    }

    public static void styleCheckBox(CheckBox checkBox, ThemePalette palette) {
        checkBox.setFont(UiStyles.FONT_SMALL);
        checkBox.setTextFill(palette.getTextSecondary());
    }

    public static void styleDatePicker(DatePicker picker, ThemePalette palette) {
        picker.setMaxWidth(Double.MAX_VALUE);
        picker.setBackground(UiStyles.solidBg(palette.getInputBg(), UiStyles.RADIUS_SM));
        picker.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_SM, 1.2));
    }

    public static VBox card(ThemePalette palette) {
        VBox box = new VBox(UiStyles.SPACE_SM);
        styleCard(box, palette);
        return box;
    }

    public static void styleCard(VBox box, ThemePalette palette) {
        box.setPadding(new Insets(UiStyles.SPACE_MD));
        box.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_MD));
        box.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_MD, 1));
        box.setEffect(UiStyles.cardShadow(palette));
    }

    public static void styleHeroCard(VBox box, ThemePalette palette) {
        box.setPadding(new Insets(UiStyles.SPACE_LG));
        box.setBackground(UiStyles.solidBg(palette.getPrimary(), UiStyles.RADIUS_MD));
        box.setBorder(UiStyles.strokeBorder(palette.getTeal(), UiStyles.RADIUS_MD, 1.2));
        box.setEffect(UiStyles.cardShadow(palette));
    }

    public static VBox statCard(String title, String value, Color accent, ThemePalette palette) {
        return statCard(title, value, null, accent, palette);
    }

    public static VBox statCard(String title, String value, IconType iconType, Color accent, ThemePalette palette) {
        VBox card = new VBox(UiStyles.SPACE_XS);
        card.setPadding(new Insets(14, 16, 14, 16));
        card.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_MD));
        card.setBorder(UiStyles.accentTopBorder(accent, palette.getBorder(), UiStyles.RADIUS_MD));
        card.setEffect(UiStyles.cardShadow(palette));
        card.setMinWidth(168);
        card.setPrefWidth(196);

        HBox topRow = new HBox(UiStyles.SPACE_XS);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label titleLabel = new Label(title);
        titleLabel.setFont(UiStyles.FONT_SMALL);
        titleLabel.setTextFill(palette.getTextSecondary());
        titleLabel.setWrapText(true);
        HBox.setHgrow(titleLabel, Priority.ALWAYS);

        if (iconType != null) {
            StackPane iconBadge = new StackPane(AppIcons.icon(iconType, 16, accent));
            iconBadge.setPadding(new Insets(5));
            iconBadge.setBackground(UiStyles.solidBg(palette.getInfoBg(), UiStyles.RADIUS_SM));
            topRow.getChildren().addAll(titleLabel, iconBadge);
        } else {
            topRow.getChildren().add(titleLabel);
        }

        Label valueLabel = new Label(value);
        valueLabel.setFont(UiStyles.FONT_CARD_VALUE);
        valueLabel.setTextFill(accent);

        card.getChildren().addAll(topRow, valueLabel);
        return card;
    }

    public static Label statusBadge(String text, BadgeTone tone, ThemePalette palette) {
        Label badge = new Label(text);
        badge.setFont(UiStyles.FONT_BADGE);
        badge.setPadding(new Insets(3, 10, 3, 10));
        Color fg;
        Color bg;
        switch (tone) {
            case NAVY -> {
                fg = Color.WHITE;
                bg = palette.getPrimary();
            }
            case TEAL -> {
                fg = palette.getTeal();
                bg = palette.getTealBg();
            }
            case SUCCESS -> {
                fg = palette.getSuccess();
                bg = palette.getSuccessBg();
            }
            case WARNING -> {
                fg = palette.getWarning();
                bg = palette.getWarningBg();
            }
            case DANGER -> {
                fg = palette.getDanger();
                bg = palette.getDangerBg();
            }
            default -> {
                fg = palette.getTextSecondary();
                bg = palette.getSecondaryBg();
            }
        }
        badge.setTextFill(fg);
        badge.setBackground(UiStyles.solidBg(bg, UiStyles.RADIUS_PILL));
        badge.setBorder(UiStyles.strokeBorder(fg, UiStyles.RADIUS_PILL, 0.7));
        return badge;
    }

    public static BadgeTone toneForStatus(String status) {
        if (status == null) {
            return BadgeTone.NEUTRAL;
        }
        return switch (status.trim().toUpperCase()) {
            case "ACTIVE", "CONFIRMED", "COMPLETED", "SUCCESS", "PAID", "AVAILABLE" -> BadgeTone.SUCCESS;
            case "PENDING", "PROCESSING", "MODERATE", "LOW_STOCK" -> BadgeTone.WARNING;
            case "CANCELLED", "INACTIVE", "DISABLED", "EXPIRED", "HIGH", "SEVERE", "FAILED", "OUT_OF_STOCK" -> BadgeTone.DANGER;
            case "LOW", "INFO" -> BadgeTone.TEAL;
            default -> BadgeTone.NAVY;
        };
    }

    public static VBox emptyStatePane(String title, String subtitle, ThemePalette palette) {
        return emptyStatePane(IconType.EMPTY, title, subtitle, palette);
    }

    public static VBox emptyStatePane(IconType iconType, String title, String subtitle, ThemePalette palette) {
        VBox box = new VBox(UiStyles.SPACE_XS);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(18));

        StackPane iconWrap = new StackPane(AppIcons.icon(iconType, 26, palette.getTeal()));
        iconWrap.setPadding(new Insets(10));
        iconWrap.setBackground(UiStyles.solidBg(palette.getTealBg(), UiStyles.RADIUS_PILL));

        Label titleLbl = new Label(title);
        titleLbl.setFont(UiStyles.FONT_BODY_BOLD);
        titleLbl.setTextFill(palette.getTextPrimary());
        titleLbl.setWrapText(true);

        box.getChildren().addAll(iconWrap, titleLbl);
        if (subtitle != null && !subtitle.isBlank()) {
            Label subLbl = new Label(subtitle);
            subLbl.setFont(UiStyles.FONT_SMALL);
            subLbl.setTextFill(palette.getTextSecondary());
            subLbl.setWrapText(true);
            box.getChildren().add(subLbl);
        }
        return box;
    }

    public static VBox chartCard(String title, Node chart, ThemePalette palette) {
        VBox card = card(palette);
        Label heading = sectionTitle(title, palette);
        if (chart instanceof Chart fxChart) {
            fxChart.setAnimated(false);
        }
        card.getChildren().addAll(heading, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        return card;
    }

    public static VBox medicineCatalogCard(String name, String description, String dosageInfo,
                                           List<String> ingredientBadges, String availabilityText,
                                           String warningsText, ThemePalette palette) {
        VBox card = new VBox(UiStyles.SPACE_XS);
        card.setPadding(new Insets(14));
        card.setBackground(UiStyles.solidBg(palette.getAppBg(), UiStyles.RADIUS_MD));
        card.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_MD, 1));

        HBox topRow = new HBox(UiStyles.SPACE_SM);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Node pillIcon = AppIcons.icon(IconType.MEDICINE, 18, palette.getTeal());
        Label titleLbl = new Label(name);
        titleLbl.setFont(UiStyles.FONT_SUBTITLE);
        titleLbl.setTextFill(palette.getPrimary());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        topRow.getChildren().addAll(pillIcon, titleLbl, spacer);
        if (availabilityText != null && !availabilityText.isBlank()) {
            topRow.getChildren().add(statusBadge(availabilityText, BadgeTone.TEAL, palette));
        }

        FlowPane chips = new FlowPane(UiStyles.SPACE_XS, UiStyles.SPACE_XS);
        if (ingredientBadges != null) {
            for (String ing : ingredientBadges) {
                chips.getChildren().add(statusBadge(ing, BadgeTone.NAVY, palette));
            }
        }

        Label descLbl = new Label(description + System.lineSeparator() + dosageInfo);
        descLbl.setFont(UiStyles.FONT_BODY);
        descLbl.setTextFill(palette.getTextPrimary());
        descLbl.setWrapText(true);

        card.getChildren().addAll(topRow, chips, descLbl);
        if (warningsText != null && !warningsText.isBlank()) {
            Label warnLbl = new Label(warningsText);
            warnLbl.setFont(UiStyles.FONT_SMALL);
            warnLbl.setTextFill(palette.getWarning());
            warnLbl.setWrapText(true);
            card.getChildren().add(warnLbl);
        }
        return card;
    }

    /**
     * Calculates responsive preferred table height bounded between {@code minVisibleRows}
     * and {@code maxVisibleRows} so small tables stay compact and large tables scroll internally.
     */
    public static double calculateTablePrefHeight(int itemCount, int minVisibleRows, int maxVisibleRows) {
        int clampedMin = Math.max(1, minVisibleRows);
        int clampedMax = Math.max(clampedMin, maxVisibleRows);
        int visibleRows = itemCount <= 0
                ? clampedMin
                : Math.min(Math.max(itemCount, clampedMin), clampedMax);
        return TABLE_HEADER_HEIGHT + (visibleRows * TABLE_ROW_HEIGHT) + TABLE_BORDER_PADDING;
    }

    public static <T> void configureResponsiveTable(TableView<T> table, ThemePalette palette) {
        configureResponsiveTable(table, DEFAULT_MIN_TABLE_ROWS, DEFAULT_MAX_TABLE_ROWS, palette);
    }

    public static <T> void configureResponsiveTable(TableView<T> table, int minVisibleRows,
                                                    int maxVisibleRows, ThemePalette palette) {
        table.setFixedCellSize(TABLE_ROW_HEIGHT);
        table.setMinWidth(0);
        table.setMaxWidth(Double.MAX_VALUE);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        installTableAutoSizing(table, minVisibleRows, maxVisibleRows);
        updateTableHeight(table, minVisibleRows, maxVisibleRows);
        styleTable(table, palette);
    }

    private static <T> void installTableAutoSizing(TableView<T> table, int minRows, int maxRows) {
        if (Boolean.TRUE.equals(table.getProperties().get(TABLE_SIZER_INSTALLED_KEY))) {
            return;
        }
        table.getProperties().put(TABLE_SIZER_INSTALLED_KEY, Boolean.TRUE);
        ListChangeListener<T> listListener = change -> updateTableHeight(table, minRows, maxRows);
        if (table.getItems() != null) {
            table.getItems().addListener(listListener);
        }
        table.itemsProperty().addListener((obs, oldItems, newItems) -> {
            if (oldItems != null) {
                oldItems.removeListener(listListener);
            }
            if (newItems != null) {
                newItems.addListener(listListener);
            }
            updateTableHeight(table, minRows, maxRows);
        });
    }

    public static <T> void updateTableHeight(TableView<T> table, int minRows, int maxRows) {
        ObservableList<T> items = table.getItems();
        int count = items == null ? 0 : items.size();
        double height = calculateTablePrefHeight(count, minRows, maxRows);
        if (count == 0 && table.getPlaceholder() != null) {
            double ph = table.getPlaceholder().prefHeight(-1);
            if (ph > 0) {
                height = Math.max(height, Math.min(200.0, ph + TABLE_HEADER_HEIGHT + 24.0));
            }
        }
        table.setMinHeight(height);
        table.setPrefHeight(height);
        table.setMaxHeight(height);
    }

    public static <T> void styleTable(TableView<T> table, ThemePalette palette) {
        table.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_SM));
        table.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_SM, 1));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setRowFactory(tv -> {
            TableRow<T> row = new TableRow<>() {
                @Override
                protected void updateItem(T item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setBackground(UiStyles.solidBg(palette.getSurfaceBg(), 0));
                    } else if (isSelected()) {
                        setBackground(UiStyles.solidBg(palette.getInfoBg(), 0));
                    } else {
                        Color rowColor = getIndex() % 2 == 0
                                ? palette.getSurfaceBg()
                                : palette.getTableAltRow();
                        setBackground(UiStyles.solidBg(rowColor, 0));
                    }
                }
            };
            row.selectedProperty().addListener((obs, was, now) -> {
                if (!row.isEmpty()) {
                    row.setBackground(UiStyles.solidBg(
                            now ? palette.getInfoBg()
                                : (row.getIndex() % 2 == 0 ? palette.getSurfaceBg() : palette.getTableAltRow()),
                            0));
                }
            });
            return row;
        });

        for (TableColumn<T, ?> col : table.getColumns()) {
            applyColumnTextCellFactory(col, palette);
        }
    }

    private static <T, S> void applyColumnTextCellFactory(TableColumn<T, S> col, ThemePalette palette) {
        col.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(S item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    String text = item.toString();
                    setText(text);
                    setFont(UiStyles.FONT_BODY);
                    setTextFill(palette.getTextPrimary());
                    setTooltip(text.length() > 28 ? new Tooltip(text) : null);
                }
            }
        });
    }

    public static <T> void configureResponsiveList(ListView<T> listView, int minRows, int maxRows,
                                                   ThemePalette palette) {
        double rowHeight = 30.0;
        listView.setFixedCellSize(rowHeight);
        listView.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_SM));
        listView.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_SM, 1));
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                    setBackground(UiStyles.solidBg(palette.getSurfaceBg(), 0));
                } else {
                    String text = item.toString();
                    setText(text);
                    setFont(UiStyles.FONT_BODY);
                    setTextFill(palette.getTextPrimary());
                    setTooltip(text.length() > 40 ? new Tooltip(text) : null);
                    if (isSelected()) {
                        setBackground(UiStyles.solidBg(palette.getInfoBg(), 0));
                    } else {
                        setBackground(UiStyles.solidBg(
                                getIndex() % 2 == 0 ? palette.getSurfaceBg() : palette.getTableAltRow(), 0));
                    }
                }
            }
        });

        Runnable updateHeight = () -> {
            int count = listView.getItems() == null ? 0 : listView.getItems().size();
            int visible = count <= 0 ? Math.max(2, minRows) : Math.min(Math.max(count, minRows), maxRows);
            double h = (visible * rowHeight) + 12.0;
            if (count == 0 && listView.getPlaceholder() != null) {
                double ph = listView.getPlaceholder().prefHeight(-1);
                if (ph > 0) {
                    h = Math.max(h, Math.min(185.0, ph + 24.0));
                }
            }
            listView.setMinHeight(h);
            listView.setPrefHeight(h);
            listView.setMaxHeight(h);
        };
        if (!Boolean.TRUE.equals(listView.getProperties().get(LIST_SIZER_INSTALLED_KEY))) {
            listView.getProperties().put(LIST_SIZER_INSTALLED_KEY, Boolean.TRUE);
            ListChangeListener<T> listener = c -> updateHeight.run();
            if (listView.getItems() != null) {
                listView.getItems().addListener(listener);
            }
            listView.itemsProperty().addListener((obs, o, n) -> {
                if (o != null) {
                    o.removeListener(listener);
                }
                if (n != null) {
                    n.addListener(listener);
                }
                updateHeight.run();
            });
        }
        updateHeight.run();
    }

    public static Label sectionTitle(String text, ThemePalette palette) {
        Label label = new Label(text);
        label.setFont(UiStyles.FONT_SUBTITLE);
        label.setTextFill(palette.getTextPrimary());
        return label;
    }

    public static Label fieldLabel(String text, ThemePalette palette) {
        Label label = new Label(text);
        label.setFont(UiStyles.FONT_BODY_BOLD);
        label.setTextFill(palette.getTextPrimary());
        return label;
    }

    public static Label mutedLabel(String text, ThemePalette palette) {
        Label label = new Label(text);
        label.setFont(UiStyles.FONT_SMALL);
        label.setTextFill(palette.getTextSecondary());
        label.setWrapText(true);
        return label;
    }

    public static void showAlert(Alert.AlertType type, String title, String message, ThemePalette palette) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        DialogPane pane = alert.getDialogPane();
        pane.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), 0));
        alert.showAndWait();
    }

    private static volatile BiPredicate<String, String> confirmHandlerOverride;

    /** Allows automated FX tests to simulate Confirm / Cancel on modal confirmation dialogs. */
    public static void setConfirmHandlerForTest(BiPredicate<String, String> handler) {
        confirmHandlerOverride = handler;
    }

    public static boolean confirmAction(String title, String message, ThemePalette palette) {
        BiPredicate<String, String> override = confirmHandlerOverride;
        if (override != null) {
            return override.test(title, message);
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        DialogPane pane = alert.getDialogPane();
        pane.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), 0));
        Optional<javafx.scene.control.ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == javafx.scene.control.ButtonType.OK;
    }
}
