package com.pharmaguide360.gui.views;

import com.pharmaguide360.appointments.DoctorSchedule.WorkingPeriod;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.DoctorScheduleController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Doctor schedule management screen displaying configured working periods and allowing the logged-in
 * doctor to add, edit, or remove non-overlapping periods safely.
 */
public class DoctorScheduleView extends VBox {
    private static final class PeriodRow {
        private final int index;
        private final WorkingPeriod period;

        private PeriodRow(int index, WorkingPeriod period) {
            this.index = index;
            this.period = period;
        }
    }

    private final AppContext context;
    private final DoctorScheduleController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox summaryCard = new VBox(UiStyles.SPACE_XS);
    private final Label summaryTitle = new Label();
    private final Label summaryLabel = new Label();
    private final Button refreshBtn = new Button();

    private final VBox periodsCard = new VBox(UiStyles.SPACE_SM);
    private final Label periodsTitle = new Label();
    private final TableView<PeriodRow> periodsTable = new TableView<>();

    private final VBox formCard = new VBox(UiStyles.SPACE_SM);
    private final Label formTitle = new Label();
    private final Label daysLabel = new Label();
    private final FlowPane daysPane = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_XS);
    private final Map<DayOfWeek, CheckBox> dayCheckBoxes = new EnumMap<>(DayOfWeek.class);
    private final Label startLabel = new Label();
    private final TextField startField = new TextField("09:00");
    private final Label endLabel = new Label();
    private final TextField endField = new TextField("17:00");
    private final Label slotLabel = new Label();
    private final TextField slotField = new TextField("30");
    private final Button addBtn = new Button();
    private final Button updateBtn = new Button();
    private final Button removeBtn = new Button();
    private final Button clearBtn = new Button();
    private final Label formStatusLabel = new Label();

    public DoctorScheduleView(AppContext context, DoctorScheduleController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildSummaryCard();
        buildPeriodsCard();
        buildFormCard();

        getChildren().addAll(bannerContainer, summaryCard, periodsCard, formCard);
        refreshData();
    }

    private void buildSummaryCard() {
        refreshBtn.setOnAction(e -> refreshData());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, summaryTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        summaryLabel.setWrapText(true);
        summaryCard.getChildren().addAll(header, summaryLabel);
    }

    private void buildPeriodsCard() {
        periodsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, row) -> {
            if (row != null) {
                populateForm(row.period);
            }
        });
        periodsCard.getChildren().addAll(periodsTitle, periodsTable);
    }

    private void buildFormCard() {
        for (DayOfWeek day : DayOfWeek.values()) {
            CheckBox cb = new CheckBox();
            dayCheckBoxes.put(day, cb);
            daysPane.getChildren().add(cb);
        }

        GridPane grid = new GridPane();
        grid.setHgap(UiStyles.SPACE_MD);
        grid.setVgap(UiStyles.SPACE_SM);
        startField.setPrefWidth(130);
        endField.setPrefWidth(130);
        slotField.setPrefWidth(130);

        grid.add(startLabel, 0, 0);
        grid.add(startField, 0, 1);
        grid.add(endLabel, 1, 0);
        grid.add(endField, 1, 1);
        grid.add(slotLabel, 2, 0);
        grid.add(slotField, 2, 1);

        addBtn.setOnAction(e -> handleAdd());
        updateBtn.setOnAction(e -> handleUpdate());
        removeBtn.setOnAction(e -> handleRemove());
        clearBtn.setOnAction(e -> clearForm());

        FlowPane actions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                addBtn, updateBtn, removeBtn, clearBtn);
        formStatusLabel.setWrapText(true);

        formCard.getChildren().addAll(formTitle, daysLabel, daysPane, grid, actions, formStatusLabel);
    }

    private void populateForm(WorkingPeriod period) {
        for (Map.Entry<DayOfWeek, CheckBox> entry : dayCheckBoxes.entrySet()) {
            entry.getValue().setSelected(period.coversDay(entry.getKey()));
        }
        startField.setText(period.getStartTime().toString());
        endField.setText(period.getEndTime().toString());
        slotField.setText(String.valueOf(period.getSlotDurationMinutes()));
        formStatusLabel.setText("");
    }

    private void clearForm() {
        periodsTable.getSelectionModel().clearSelection();
        for (CheckBox cb : dayCheckBoxes.values()) {
            cb.setSelected(false);
        }
        startField.setText("09:00");
        endField.setText("17:00");
        slotField.setText("30");
        formStatusLabel.setText("");
    }

    private Set<DayOfWeek> selectedDays() {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (Map.Entry<DayOfWeek, CheckBox> entry : dayCheckBoxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                days.add(entry.getKey());
            }
        }
        return days;
    }

    private LocalTime parseTime(TextField field) {
        String text = field.getText() == null ? "" : field.getText().trim();
        return LocalTime.parse(text);
    }

    private void handleAdd() {
        formStatusLabel.setText("");
        try {
            LocalTime start = parseTime(startField);
            LocalTime end = parseTime(endField);
            int slotMinutes = Integer.parseInt(slotField.getText().trim());
            controller.addWorkingPeriod(selectedDays(), start, end, slotMinutes);
            refreshData();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.sched.added"));
        } catch (DateTimeParseException | NumberFormatException ex) {
            showFormError(context.tr("doc.sched.invalidFormat"));
        } catch (RuntimeException ex) {
            showFormError(ex.getMessage());
        }
    }

    private void handleUpdate() {
        formStatusLabel.setText("");
        PeriodRow selected = periodsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showFormError(context.tr("doc.sched.selectPeriod"));
            return;
        }
        try {
            LocalTime start = parseTime(startField);
            LocalTime end = parseTime(endField);
            int slotMinutes = Integer.parseInt(slotField.getText().trim());
            controller.updateWorkingPeriod(selected.index, selectedDays(), start, end, slotMinutes);
            refreshData();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.sched.updated"));
        } catch (DateTimeParseException | NumberFormatException ex) {
            showFormError(context.tr("doc.sched.invalidFormat"));
        } catch (RuntimeException ex) {
            showFormError(ex.getMessage());
        }
    }

    private void handleRemove() {
        formStatusLabel.setText("");
        PeriodRow selected = periodsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showFormError(context.tr("doc.sched.selectPeriod"));
            return;
        }
        try {
            controller.removeWorkingPeriod(selected.index);
            clearForm();
            refreshData();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("doc.sched.removed"));
        } catch (RuntimeException ex) {
            showFormError(ex.getMessage());
        }
    }

    private void showFormError(String message) {
        formStatusLabel.setTextFill(context.getPalette().getDanger());
        formStatusLabel.setText(message);
        shell.showNotification(NotificationBar.Level.ERROR, message);
    }

    public final void refreshData() {
        List<WorkingPeriod> periods = controller.loadWorkingPeriods();
        summaryLabel.setText(controller.getScheduleDescription());

        List<PeriodRow> rows = new java.util.ArrayList<>();
        for (int i = 0; i < periods.size(); i++) {
            rows.add(new PeriodRow(i, periods.get(i)));
        }
        setupPeriodColumns();
        periodsTable.setItems(FXCollections.observableArrayList(rows));
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupPeriodColumns() {
        TableColumn<PeriodRow, Integer> numCol = new TableColumn<>(context.tr("col.id"));
        numCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().index + 1));
        numCol.setMinWidth(55);
        numCol.setMaxWidth(75);

        TableColumn<PeriodRow, String> daysCol = new TableColumn<>(context.tr("doc.sched.col.days"));
        daysCol.setCellValueFactory(c -> new SimpleStringProperty(formatDays(c.getValue().period.getWorkingDays())));

        TableColumn<PeriodRow, String> hoursCol = new TableColumn<>(context.tr("doc.sched.col.hours"));
        hoursCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().period.getStartTime() + " - " + c.getValue().period.getEndTime()));

        TableColumn<PeriodRow, Integer> slotCol = new TableColumn<>(context.tr("doc.sched.col.slot"));
        slotCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().period.getSlotDurationMinutes()));

        periodsTable.getColumns().setAll(numCol, daysCol, hoursCol, slotCol);
    }

    private String formatDays(Set<DayOfWeek> days) {
        Locale locale = localeForLanguage();
        return days.stream()
                .sorted()
                .map(d -> d.getDisplayName(TextStyle.SHORT, locale))
                .collect(Collectors.joining(", "));
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        Locale locale = localeForLanguage();

        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.doc.schedule"),
                context.tr("doc.sched.summary"),
                AppIcons.IconType.CALENDAR,
                ImageAssetManager.HOSP_RECEPTION,
                context.tr("hero.doctor.badge"),
                BadgeTone.TEAL,
                palette
        ));
        UiComponents.styleCard(summaryCard, palette);
        summaryTitle.setText(context.tr("doc.sched.summary"));
        summaryTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CALENDAR, 16, palette.getPrimary()));
        summaryTitle.setGraphicTextGap(8);
        summaryTitle.setFont(UiStyles.FONT_SUBTITLE);
        summaryTitle.setTextFill(palette.getTextPrimary());
        summaryLabel.setFont(UiStyles.FONT_BODY);
        summaryLabel.setTextFill(palette.getTextSecondary());
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);

        UiComponents.styleCard(periodsCard, palette);
        periodsTitle.setText(context.tr("doc.sched.periods"));
        periodsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CHECK_CIRCLE, 16, palette.getTeal()));
        periodsTitle.setGraphicTextGap(8);
        periodsTitle.setFont(UiStyles.FONT_SUBTITLE);
        periodsTitle.setTextFill(palette.getTextPrimary());
        setupPeriodColumns();
        periodsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_APPOINTMENTS, context.tr("doc.sched.periods"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(periodsTable, palette);

        UiComponents.styleCard(formCard, palette);
        formCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        formTitle.setText(context.tr("doc.sched.formTitle"));
        formTitle.setGraphic(AppIcons.icon(AppIcons.IconType.DOCTOR, 16, palette.getTeal()));
        formTitle.setGraphicTextGap(8);
        formTitle.setFont(UiStyles.FONT_SUBTITLE);
        formTitle.setTextFill(palette.getTextPrimary());

        daysLabel.setText(context.tr("doc.sched.days"));
        daysLabel.setFont(UiStyles.FONT_BODY_BOLD);
        daysLabel.setTextFill(palette.getTextPrimary());

        for (Map.Entry<DayOfWeek, CheckBox> entry : dayCheckBoxes.entrySet()) {
            entry.getValue().setText(entry.getKey().getDisplayName(TextStyle.SHORT, locale));
            UiComponents.styleCheckBox(entry.getValue(), palette);
        }

        startLabel.setText(context.tr("doc.sched.startTime"));
        endLabel.setText(context.tr("doc.sched.endTime"));
        slotLabel.setText(context.tr("doc.sched.slotMinutes"));
        startLabel.setFont(UiStyles.FONT_BODY_BOLD);
        endLabel.setFont(UiStyles.FONT_BODY_BOLD);
        slotLabel.setFont(UiStyles.FONT_BODY_BOLD);
        startLabel.setTextFill(palette.getTextSecondary());
        endLabel.setTextFill(palette.getTextSecondary());
        slotLabel.setTextFill(palette.getTextSecondary());
        UiComponents.styleTextInput(startField, palette);
        UiComponents.styleTextInput(endField, palette);
        UiComponents.styleTextInput(slotField, palette);

        addBtn.setText(context.tr("doc.sched.addBtn"));
        updateBtn.setText(context.tr("doc.sched.updateBtn"));
        removeBtn.setText(context.tr("doc.sched.removeBtn"));
        clearBtn.setText(context.tr("doc.sched.newBtn"));
        UiComponents.styleTealButton(addBtn, palette);
        UiComponents.styleSecondaryButton(updateBtn, palette);
        UiComponents.styleDangerButton(removeBtn, palette);
        UiComponents.styleSecondaryButton(clearBtn, palette);
        formStatusLabel.setFont(UiStyles.FONT_BODY);
    }

    private Locale localeForLanguage() {
        return context.getLanguage() == com.pharmaguide360.gui.theme.Language.AR
                ? Locale.forLanguageTag("ar")
                : Locale.ENGLISH;
    }

    public TableView<PeriodRow> getPeriodsTableForTest() {
        return periodsTable;
    }

    public TextField getStartFieldForTest() {
        return startField;
    }

    public TextField getEndFieldForTest() {
        return endField;
    }

    public TextField getSlotFieldForTest() {
        return slotField;
    }

    public Map<DayOfWeek, CheckBox> getDayCheckBoxesForTest() {
        return dayCheckBoxes;
    }

    public Button getAddBtnForTest() {
        return addBtn;
    }

    public Button getUpdateBtnForTest() {
        return updateBtn;
    }

    public Button getRemoveBtnForTest() {
        return removeBtn;
    }
}
